import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 用户系统客户端：调用六爻排盘后端（server/LiuYaoServer.java）。
 * 服务器地址保存在 settings.properties 的 serverUrl，默认 http://127.0.0.1:8787。
 */
public final class LiuYaoAuth {
    private LiuYaoAuth() {
    }

    public static String serverUrl() {
        String u = LiuYaoApp.loadSettings().getProperty("serverUrl", "").trim();
        if (u.isEmpty()) {
            u = "http://127.0.0.1:8787";
        }
        while (u.endsWith("/")) {
            u = u.substring(0, u.length() - 1);
        }
        return u;
    }

    public static void setServerUrl(String url) {
        java.util.Properties p = LiuYaoApp.loadSettings();
        p.setProperty("serverUrl", url == null ? "" : url.trim());
        LiuYaoApp.storeSettings(p);
    }

    // ------------------------------------------------------------ 接口
    public static Map<String, String> sendCode(String account) {
        Map<String, String> b = new LinkedHashMap<>();
        b.put("account", account);
        return post("/api/send-code", b);
    }

    public static Map<String, String> register(String account, String password, String code) {
        Map<String, String> b = new LinkedHashMap<>();
        b.put("account", account);
        b.put("password", password);
        b.put("code", code);
        return post("/api/register", b);
    }

    public static Map<String, String> login(String account, String password) {
        Map<String, String> b = new LinkedHashMap<>();
        b.put("account", account);
        b.put("password", password);
        return post("/api/login", b);
    }

    public static Map<String, String> me(String token) {
        Map<String, String> b = new LinkedHashMap<>();
        b.put("token", token);
        return post("/api/me", b);
    }

    public static Map<String, String> logout(String token) {
        Map<String, String> b = new LinkedHashMap<>();
        b.put("token", token);
        return post("/api/logout", b);
    }

    public static Map<String, String> bind(String token, String type, String target, String code) {
        Map<String, String> b = new LinkedHashMap<>();
        b.put("token", token);
        b.put("type", type);
        b.put("target", target);
        b.put("code", code);
        return post("/api/bind", b);
    }

    public static Map<String, String> changePassword(String token, String oldPassword, String newPassword) {
        Map<String, String> b = new LinkedHashMap<>();
        b.put("token", token);
        b.put("oldPassword", oldPassword);
        b.put("newPassword", newPassword);
        return post("/api/change-password", b);
    }

    public static Map<String, String> setAvatar(String token, String avatarBase64) {
        Map<String, String> b = new LinkedHashMap<>();
        b.put("token", token);
        b.put("avatar", avatarBase64 == null ? "" : avatarBase64);
        return post("/api/set-avatar", b);
    }

    public static Map<String, String> feedback(String token, String content, String contact) {
        Map<String, String> b = new LinkedHashMap<>();
        b.put("token", token == null ? "" : token);
        b.put("content", content);
        b.put("contact", contact == null ? "" : contact);
        return post("/api/feedback", b);
    }

    public static Map<String, String> post(String path, Map<String, String> body) {
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, String> e : body.entrySet()) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            sb.append('"').append(esc(e.getKey())).append("\":\"").append(esc(e.getValue())).append('"');
        }
        sb.append('}');
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(serverUrl() + path).openConnection();
            c.setConnectTimeout(6000);
            c.setReadTimeout(12000);
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            c.setRequestProperty("User-Agent", "liuyao-client/" + LiuYaoApp.VERSION);
            byte[] data = sb.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = c.getOutputStream()) {
                os.write(data);
            }
            int code = c.getResponseCode();
            InputStream in = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
            String text = in == null ? "" : new String(in.readAllBytes(), StandardCharsets.UTF_8);
            c.disconnect();
            if (code < 200 || code >= 300) {
                Map<String, String> err = new LinkedHashMap<>();
                err.put("ok", "false");
                err.put("error", "服务器返回 HTTP " + code);
                return err;
            }
            return parseFlat(text);
        } catch (Exception ex) {
            Map<String, String> err = new LinkedHashMap<>();
            err.put("ok", "false");
            err.put("error", "无法连接用户服务器（" + serverUrl() + "）：" + ex.getMessage());
            return err;
        }
    }

    // ------------------------------------------------------------ 小工具
    private static String esc(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\') {
                sb.append("\\\\");
            } else if (c == '"') {
                sb.append("\\\"");
            } else if (c == '\n') {
                sb.append("\\n");
            } else if (c == '\r') {
                /* skip */
            } else if (c == '\t') {
                sb.append("\\t");
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /** 极简 JSON：解析一层对象（字符串值；ok/testCode 等）。 */
    public static Map<String, String> parseFlat(String s) {
        Map<String, String> out = new LinkedHashMap<>();
        if (s == null) {
            return out;
        }
        int i = 0;
        int n = s.length();
        while (i < n) {
            int kq = s.indexOf('"', i);
            if (kq < 0) {
                break;
            }
            int kq2 = closing(s, kq + 1);
            if (kq2 < 0) {
                break;
            }
            String key = unesc(s.substring(kq + 1, kq2));
            int colon = s.indexOf(':', kq2 + 1);
            if (colon < 0) {
                break;
            }
            i = colon + 1;
            while (i < n && Character.isWhitespace(s.charAt(i))) {
                i++;
            }
            if (i >= n) {
                break;
            }
            char c = s.charAt(i);
            String val;
            if (c == '"') {
                int end = closing(s, i + 1);
                if (end < 0) {
                    break;
                }
                val = unesc(s.substring(i + 1, end));
                i = end + 1;
            } else {
                int st = i;
                while (i < n && s.charAt(i) != ',' && s.charAt(i) != '}' && !Character.isWhitespace(s.charAt(i))) {
                    i++;
                }
                val = s.substring(st, i);
                if ("null".equals(val)) {
                    val = "";
                }
            }
            out.put(key, val);
        }
        return out;
    }

    private static int closing(String s, int from) {
        for (int i = from; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\') {
                i++;
            } else if (c == '"') {
                return i;
            }
        }
        return -1;
    }

    private static String unesc(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char d = s.charAt(++i);
                if (d == 'n') {
                    sb.append('\n');
                } else if (d == 't') {
                    sb.append('\t');
                } else if (d == '"') {
                    sb.append('"');
                } else if (d == '\\') {
                    sb.append('\\');
                } else {
                    sb.append(d);
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
