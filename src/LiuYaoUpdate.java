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
        public java.util.List<Asset> assets = new java.util.ArrayList<Asset>();

        /** Release 里的一个附件。 */
        public static final class Asset {
            public String name = "";
            public String url = "";
            public long size = 0;
            public String digest = "";
        }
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
        // 解析 assets 数组：每个附件对象含 name / size / browser_download_url
        int assetsAt = body.indexOf("\"assets\":");
        if (assetsAt >= 0) {
            int start = body.indexOf('[', assetsAt);
            int end = start >= 0 ? matchBracket(body, start) : -1;
            if (start >= 0 && end > start) {
                String arr = body.substring(start + 1, end);
                for (String chunk : arr.split("\\},\\s*\\{")) {
                    String nm = first(chunk, "\"name\"\\s*:\\s*\"([^\"]*)\"");
                    String u = first(chunk, "\"browser_download_url\"\\s*:\\s*\"([^\"]*)\"");
                    if (nm.isEmpty() || u.isEmpty()) {
                        continue;
                    }
                    Release.Asset asset = new Release.Asset();
                    asset.name = nm;
                    asset.url = u;
                    String dg = first(chunk, "\"digest\"\\s*:\\s*\"([^\"]*)\"");
                    asset.digest = dg;
                    String sz = first(chunk, "\"size\"\\s*:\\s*(\\d+)");
                    try {
                        asset.size = sz.isEmpty() ? 0 : Long.parseLong(sz);
                    } catch (NumberFormatException ignored) {
                        asset.size = 0;
                    }
                    r.assets.add(asset);
                }
            }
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

    private static int matchBracket(String s, int openIdx) {
        int depth = 0;
        boolean inStr = false;
        for (int i = openIdx; i < s.length(); i++) {
            char c = s.charAt(i);
            if (inStr) {
                if (c == '\\') {
                    i++;
                } else if (c == '"') {
                    inStr = false;
                }
                continue;
            }
            if (c == '"') {
                inStr = true;
            } else if (c == '[' || c == '{') {
                depth++;
            } else if (c == ']' || c == '}') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return -1;
    }

    /** 下载进度回调。 */
    public interface Progress {
        void onProgress(long got, long total);
    }

    /**
     * 下载附件到 dir 下（文件名用 URL 末段解码）；返回文件。
     * 注意：GitHub 的附件名只能含 ASCII，所以发布时用 LiuYao-<版本>-installer.exe 这类名字。
     */
    /** 下载并可选校验 SHA-256（expectedDigest 形如 "sha256:xxxx"；为空则跳过校验）。 */
    public static java.io.File download(String url, java.io.File dir, String fallbackName, Progress progress,
                                        String expectedDigest) throws IOException {
        java.io.File out = download(url, dir, fallbackName, progress);
        if (expectedDigest != null && !expectedDigest.trim().isEmpty()) {
            String want = expectedDigest.trim().toLowerCase(java.util.Locale.ROOT);
            if (want.startsWith("sha256:")) {
                want = want.substring(7);
            }
            String got;
            try {
                java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
                try (java.io.InputStream in = java.nio.file.Files.newInputStream(out.toPath())) {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        md.update(buf, 0, n);
                    }
                }
                StringBuilder hex = new StringBuilder();
                for (byte b : md.digest()) {
                    hex.append(String.format("%02x", b));
                }
                got = hex.toString();
            } catch (Exception ex) {
                throw new IOException("校验安装包失败：" + ex.getMessage());
            }
            if (!got.equalsIgnoreCase(want)) {
                out.delete();
                throw new IOException("安装包校验失败（SHA-256 不匹配），已删除下载文件");
            }
        }
        return out;
    }

    public static java.io.File download(String url, java.io.File dir, String fallbackName, Progress progress) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(60000);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("User-Agent", "liuyao-updater/" + LiuYaoApp.VERSION);
        int code = conn.getResponseCode();
        if (code != 200) {
            throw new IOException("下载失败：HTTP " + code);
        }
        String name = fallbackName;
        String link = conn.getHeaderField("Content-Disposition");
        if (link != null) {
            int at = link.indexOf("filename=");
            if (at >= 0) {
                String n = link.substring(at + 9).replace("\"", "").trim();
                if (!n.isEmpty()) {
                    name = n;
                }
            }
        }
        if (name == null || name.isEmpty()) {
            name = "liuyao-setup.exe";
        }
        long total = conn.getContentLengthLong();
        dir.mkdirs();
        java.io.File out = new java.io.File(dir, name);
        byte[] buf = new byte[64 * 1024];
        long got = 0;
        try (java.io.InputStream in = conn.getInputStream();
             java.io.OutputStream os = java.nio.file.Files.newOutputStream(out.toPath())) {
            int n;
            while ((n = in.read(buf)) > 0) {
                os.write(buf, 0, n);
                got += n;
                if (progress != null) {
                    progress.onProgress(got, total);
                }
            }
        } finally {
            conn.disconnect();
        }
        return out;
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
