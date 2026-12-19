import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 自动检查更新：读取 GitHub Releases 最新版本并与当前版本比较。
 * 仓库地址可用系统属性 liuyao.repo 覆盖（默认 whc666x/liuyao）。
 */
public final class LiuYaoUpdate {
    /** GitHub 仓库 owner/name。 */
    public static String repo() {
        String s = System.getProperty("liuyao.repo");
        return (s == null || s.trim().isEmpty()) ? "whc666x/liuyao" : s.trim();
    }

    /** 最新 Release 信息。 */
    public static final class Release {
        public String tag = "";
        public String name = "";
        public String url = "";
        public String notes = "";
        public String published = "";
    }

    private LiuYaoUpdate() {
    }

    /** 取最新 Release；没有 release 或网络失败抛异常。 */
    public static Release latest() throws IOException {
        String base = "https://api.github.com/repos/" + repo() + "/releases/latest";
        HttpURLConnection conn = (HttpURLConnection) new URL(base).openConnection();
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(10000);
        conn.setRequestProperty("User-Agent", "liuyao-update-checker/" + LiuYaoApp.VERSION);
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        int code = conn.getResponseCode();
        InputStream in = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
        String body = readAll(in);
        conn.disconnect();
        if (code == 404) {
            throw new IOException("仓库还没有发布 Release（404），尚无版本可比较");
        }
        if (code < 200 || code >= 300) {
            throw new IOException("GitHub 返回 HTTP " + code);
        }
        Release r = new Release();
        r.tag = first(body, "\"tag_name\"\\s*:\\s*\"([^\"]*)\"");
        r.name = first(body, "\"name\"\\s*:\\s*\"([^\"]*)\"");
        r.url = first(body, "\"html_url\"\\s*:\\s*\"([^\"]*)\"");
        r.published = first(body, "\"published_at\"\\s*:\\s*\"([^\"]*)\"");
        r.notes = first(body, "\"body\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
        r.notes = unescape(r.notes);
        if (r.tag.isEmpty()) {
            throw new IOException("Release 信息里没有 tag_name");
        }
        // 优先下载页：仓库自己的 release 页面
        if (r.url.isEmpty()) {
            r.url = "https://github.com/" + repo() + "/releases";
        }
        return r;
    }

    private static String readAll(InputStream in) throws IOException {
        if (in == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            char[] buf = new char[4096];
            int n;
            while ((n = br.read(buf)) > 0) {
                sb.append(buf, 0, n);
            }
        }
        return sb.toString();
    }

    private static String first(String text, String regex) {
        Matcher m = Pattern.compile(regex, Pattern.DOTALL).matcher(text);
        return m.find() ? m.group(1) : "";
    }

    private static String unescape(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\n", "\n").replace("\\r", "").replace("\\\"", "\"").replace("\\\\", "\\")
                .replace("\\u003c", "<").replace("\\u003e", ">").replace("\\u0026", "&");
    }

    /** 把 "v0.0.21" 之类的版本拆成数字。 */
    static int[] parts(String v) {
        if (v == null) {
            return new int[]{0, 0, 0};
        }
        String s = v.trim();
        while (s.startsWith("v") || s.startsWith("V")) {
            s = s.substring(1);
        }
        int cut = s.length();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!(Character.isDigit(c) || c == '.')) {
                cut = i;
                break;
            }
        }
        s = s.substring(0, cut);
        int[] out = new int[3];
        String[] p = s.split("\\.");
        for (int i = 0; i < 3 && i < p.length; i++) {
            try {
                out[i] = Integer.parseInt(p[i]);
            } catch (NumberFormatException ignored) {
                out[i] = 0;
            }
        }
        return out;
    }

    /** remote 是否比 local 新。 */
    public static boolean isNewer(String remote, String local) {
        int[] a = parts(remote);
        int[] b = parts(local);
        for (int i = 0; i < 3; i++) {
            if (a[i] != b[i]) {
                return a[i] > b[i];
            }
        }
        return false;
    }

    /** 用系统浏览器打开链接。 */
    public static boolean openUrl(String url) {
        try {
            java.awt.Desktop desktop = java.awt.Desktop.getDesktop();
            if (desktop != null && desktop.isSupported(java.awt.Desktop.Action.BROWSE)) {
                desktop.browse(new URI(url));
                return true;
            }
        } catch (Exception ignored) { }
        try {
            if (System.getProperty("os.name", "").toLowerCase().contains("win")) {
                new ProcessBuilder("cmd", "/c", "start", "", url).inheritIO().start();
                return true;
            }
        } catch (Exception ignored) { }
        return false;
    }
}
