import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;

/**
 * 六爻排盘 用户系统后端（单文件、零第三方依赖，JDK 17 运行）。
 *
 * 功能：
 *  - 注册（邮箱或手机号 + 密码 + 验证码）、登录、退出、当前用户（token）
 *  - 发送验证码：邮箱走 SMTP（QQ 邮箱等）；手机号暂用测试模式（返回验证码）
 *  - 绑定：登录后可再绑定另一种账号（邮箱/手机号）
 *  - 反馈：Bug & 建议存后台并入邮件通知管理员
 *  - 管理后台：GET /admin?key=管理员密钥（查看用户数量、用户列表、反馈）
 *
 * 配置：同目录 liuyao-server.properties
 *   port=8787
 *   adminKey=请改成你的管理密钥
 *   smtpHost=smtp.qq.com
 *   smtpPort=465
 *   smtpUser=3226960965@qq.com
 *   smtpAuthCode=QQ邮箱授权码（为空则验证码走测试模式：直接返回在接口里）
 *   mailTo=whc666x@gmail.com
 */
public class LiuYaoServer {
    static final SecureRandom RANDOM = new SecureRandom();
    static final long TOKEN_TTL = 30L * 24 * 3600 * 1000;
    static final long CODE_TTL = 10L * 60 * 1000;

    static int port = 8787;
    static String adminKey = "liuyao-admin";
    static String smtpHost = "smtp.qq.com";
    static int smtpPort = 465;
    static String smtpUser = "3226960965@qq.com";
    static String smtpAuthCode = "";
    static String mailTo = "whc666x@gmail.com";

    static Path dataDir = Paths.get("liuyao-server-data");
    static final List<String[]> users = new ArrayList<>();
    static final List<String[]> tokens = new ArrayList<>();
    static final List<String[]> codes = new ArrayList<>();
    static final List<String[]> feedback = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        loadConfig();
        dataDir = Paths.get("liuyao-server-data");
        if (!Files.isDirectory(dataDir)) {
            Files.createDirectories(dataDir);
        }
        loadAll();
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", LiuYaoServer::handle);
        server.setExecutor(java.util.concurrent.Executors.newFixedThreadPool(8));
        server.start();
        System.out.println("LiuYao user server started on http://127.0.0.1:" + port);
        System.out.println("Admin page: http://127.0.0.1:" + port + "/admin?key=" + adminKey);
        if (smtpAuthCode == null || smtpAuthCode.isEmpty()) {
            System.out.println("[提示] 未配置 smtpAuthCode：验证码为测试模式（接口直接返回 testCode，不会发邮件）");
        }
    }

    // ------------------------------------------------------------ 配置/存储
    static void loadConfig() {
        Path p = Paths.get("liuyao-server.properties");
        if (!Files.isRegularFile(p)) {
            String tpl = "# 六爻排盘 用户系统后端配置\nport=8787\nadminKey=liuyao-admin\nsmtpHost=smtp.qq.com\nsmtpPort=465\n"
                    + "smtpUser=3226960965@qq.com\nsmtpAuthCode=\nmailTo=whc666x@gmail.com\n";
            try {
                Files.write(p, tpl.getBytes(StandardCharsets.UTF_8));
                System.out.println("已生成配置文件 " + p.toAbsolutePath() + "（请修改 adminKey / smtpAuthCode）");
            } catch (IOException ignored) { }
        }
        try (FileInputStream in = new FileInputStream(p.toFile())) {
            Properties pr = new Properties();
            pr.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            port = Integer.parseInt(pr.getProperty("port", "8787").trim());
            adminKey = pr.getProperty("adminKey", adminKey).trim();
            smtpHost = pr.getProperty("smtpHost", smtpHost).trim();
            smtpPort = Integer.parseInt(pr.getProperty("smtpPort", "465").trim());
            smtpUser = pr.getProperty("smtpUser", smtpUser).trim();
            smtpAuthCode = pr.getProperty("smtpAuthCode", "").trim();
            mailTo = pr.getProperty("mailTo", mailTo).trim();
        } catch (Exception ex) {
            System.out.println("读取配置失败（用默认值）: " + ex.getMessage());
        }
    }

    static synchronized void loadAll() {
        users.clear();
        tokens.clear();
        codes.clear();
        feedback.clear();
        readTsv("users.tsv", users);
        readTsv("tokens.tsv", tokens);
        readTsv("codes.tsv", codes);
        readTsv("feedback.tsv", feedback);
    }

    static void readTsv(String name, List<String[]> out) {
        try {
            Path f = dataDir.resolve(name);
            if (!Files.isRegularFile(f)) {
                return;
            }
            for (String line : Files.readAllLines(f, StandardCharsets.UTF_8)) {
                if (line.isEmpty()) {
                    continue;
                }
                out.add(line.split("\t", -1));
            }
        } catch (Exception ignored) { }
    }

    static void writeTsv(String name, List<String[]> rows) {
        StringBuilder sb = new StringBuilder();
        for (String[] r : rows) {
            for (int i = 0; i < r.length; i++) {
                if (i > 0) {
                    sb.append('\t');
                }
                sb.append(r[i] == null ? "" : r[i].replace('\t', ' ').replace('\n', ' ').replace('\r', ' '));
            }
            sb.append('\n');
        }
        try {
            Files.write(dataDir.resolve(name), sb.toString().getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) { }
    }

    // ------------------------------------------------------------ HTTP 入口
    static void handle(HttpExchange ex) {
        String path = ex.getRequestURI().getPath();
        try {
            if ("/admin".equals(path)) {
                adminPage(ex);
                return;
            }
            if ("/".equals(path) || "/index.html".equals(path) || "/app.js".equals(path) || "/style.css".equals(path)) {
                LiuYaoWeb.staticFile(ex, path);
                return;
            }
            String method = ex.getRequestMethod();
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            if (LiuYaoWeb.isApi(path)) {
                LiuYaoWeb.handleApi(ex, path, method, body);
                return;
            }
            Map<String, String> req = parseFlatJson(body);
            Map<String, String> res;
            if ("/api/send-code".equals(path)) {
                res = sendCode(req);
            } else if ("/api/register".equals(path)) {
                res = register(req);
            } else if ("/api/login".equals(path)) {
                res = login(req);
            } else if ("/api/me".equals(path)) {
                res = me(req);
            } else if ("/api/logout".equals(path)) {
                res = logout(req);
            } else if ("/api/bind".equals(path)) {
                res = bind(req);
            } else if ("/api/change-password".equals(path)) {
                res = changePassword(req);
            } else if ("/api/set-avatar".equals(path)) {
                res = setAvatar(req);
            } else if ("/api/feedback".equals(path)) {
                res = feedback(req);
            } else if ("/api/admin/stats".equals(path)) {
                res = adminStats(ex);
            } else if ("/api/admin/delete-user".equals(path)) {
                res = adminDeleteUser(req);
            } else if ("/api/admin/delete-feedback".equals(path)) {
                res = adminDeleteFeedback(req);
            } else {
                res = new LinkedHashMap<>();
                res.put("ok", "false");
                res.put("error", "未知接口: " + method + " " + path);
            }
            out(ex, 200, "application/json; charset=UTF-8", toJson(res));
        } catch (Exception e) {
            Map<String, String> res = new LinkedHashMap<>();
            res.put("ok", "false");
            res.put("error", "服务器错误: " + e.getMessage());
            out(ex, 200, "application/json; charset=UTF-8", toJson(res));
        }
    }

    static void out(HttpExchange ex, int code, String type, String text) {
        try {
            byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().set("Content-Type", type);
            ex.sendResponseHeaders(code, bytes.length);
            ex.getResponseBody().write(bytes);
        } catch (IOException ignored) { } finally {
            ex.close();
        }
    }

    // ------------------------------------------------------------ 业务
    static synchronized Map<String, String> sendCode(Map<String, String> req) {
        Map<String, String> res = new LinkedHashMap<>();
        String account = trim(req.get("account"));
        if (account.isEmpty()) {
            return err(res, "请输入邮箱或手机号");
        }
        boolean isEmail = account.contains("@");
        String code = String.format("%06d", RANDOM.nextInt(1000000));
        long exp = System.currentTimeMillis() + CODE_TTL;
        codes.removeIf(c -> c.length > 0 && c[0].equals(account));
        codes.add(new String[]{account, code, String.valueOf(exp)});
        writeTsv("codes.tsv", codes);
        boolean testMode = false;
        String message;
        if (isEmail) {
            if (smtpAuthCode == null || smtpAuthCode.isEmpty()) {
                testMode = true;
                message = "未配置邮箱服务（测试模式），验证码：" + code;
            } else {
                try {
                    sendMail(account, "六爻排盘 注册验证码", "你的验证码是：" + code + "，10 分钟内有效。如非本人操作请忽略。");
                    message = "验证码已发送到邮箱";
                } catch (Exception ex) {
                    res.put("ok", "false");
                    res.put("error", "验证码邮件发送失败：" + ex.getMessage());
                    return res;
                }
            }
        } else {
            // 手机号暂不支持短信（免费方案），用测试模式：验证码直接返回
            testMode = true;
            message = "当前为手机号测试模式（未接短信），验证码：" + code;
        }
        res.put("ok", "true");
        res.put("message", message);
        if (testMode) {
            res.put("testCode", code);
        }
        return res;
    }

    static synchronized Map<String, String> register(Map<String, String> req) {
        Map<String, String> res = new LinkedHashMap<>();
        String account = trim(req.get("account"));
        String password = trim(req.get("password"));
        String code = trim(req.get("code"));
        if (!isValidAccount(account)) {
            return err(res, "请输入正确的邮箱或 11 位手机号");
        }
        if (password.length() < 6) {
            return err(res, "密码至少 6 位");
        }
        if (!checkCode(account, code)) {
            return err(res, "验证码错误或已过期");
        }
        for (String[] u : users) {
            if (u.length > 1 && account.equals(u[1])) {
                return err(res, "该账号已注册，请直接登录");
            }
        }
        String salt = randomHex(16);
        String hash = pbkdf2(password, salt);
        String id = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        String email = account.contains("@") ? account : "";
        String phone = account.contains("@") ? "" : account;
        users.add(new String[]{id, account, email, phone, salt, hash, String.valueOf(System.currentTimeMillis()), "1", ""});
        codes.removeIf(c -> c.length > 0 && c[0].equals(account));
        writeTsv("users.tsv", users);
        writeTsv("codes.tsv", codes);
        String token = newToken(id);
        return withToken(res, token, id, account, email, phone);
    }

    static synchronized Map<String, String> login(Map<String, String> req) {
        Map<String, String> res = new LinkedHashMap<>();
        String account = trim(req.get("account"));
        String password = trim(req.get("password"));
        String[] found = null;
        for (String[] u : users) {
            if (u.length > 5 && (account.equals(u[1]) || account.equals(u[2]) || account.equals(u[3]))) {
                found = u;
                break;
            }
        }
        if (found == null) {
            return err(res, "账号或密码错误");
        }
        if (!pbkdf2(password, found[4]).equals(found[5])) {
            return err(res, "账号或密码错误");
        }
        String token = newToken(found[0]);
        return withToken(res, token, found[0], found[1], found[2], found[3]);
    }

    static synchronized Map<String, String> me(Map<String, String> req) {
        Map<String, String> res = new LinkedHashMap<>();
        String userId = userIdByToken(trim(req.get("token")));
        if (userId == null) {
            return err(res, "未登录或登录已过期");
        }
        String[] u = userById(userId);
        if (u == null) {
            return err(res, "用户不存在");
        }
        res.put("ok", "true");
        res.put("id", u[0]);
        res.put("account", u[1]);
        res.put("email", u[2]);
        res.put("phone", u[3]);
        res.put("avatar", u.length > 8 ? u[8] : "");
        return res;
    }

    static synchronized Map<String, String> changePassword(Map<String, String> req) {
        Map<String, String> res = new LinkedHashMap<>();
        String userId = userIdByToken(trim(req.get("token")));
        if (userId == null) {
            return err(res, "未登录或登录已过期");
        }
        String oldPw = trim(req.get("oldPassword"));
        String newPw = trim(req.get("newPassword"));
        if (newPw.length() < 6) {
            return err(res, "新密码至少 6 位");
        }
        String[] u = userById(userId);
        if (u == null) {
            return err(res, "用户不存在");
        }
        if (!pbkdf2(oldPw, u[4]).equals(u[5])) {
            return err(res, "原密码不正确");
        }
        String salt = randomHex(16);
        u[4] = salt;
        u[5] = pbkdf2(newPw, salt);
        writeTsv("users.tsv", users);
        res.put("ok", "true");
        res.put("message", "密码已修改");
        return res;
    }

    static synchronized Map<String, String> setAvatar(Map<String, String> req) {
        Map<String, String> res = new LinkedHashMap<>();
        String userId = userIdByToken(trim(req.get("token")));
        if (userId == null) {
            return err(res, "未登录或登录已过期");
        }
        String avatar = trim(req.get("avatar"));
        if (avatar.length() > 300000) {
            return err(res, "头像图片太大（请小于 200KB）");
        }
        if (!avatar.isEmpty() && !avatar.matches("^[A-Za-z0-9+/=]+$")) {
            return err(res, "头像数据格式不正确（应为 base64）");
        }
        String[] u = userById(userId);
        if (u == null) {
            return err(res, "用户不存在");
        }
        if (u.length < 9) {
            String[] nu = java.util.Arrays.copyOf(u, 9);
            for (int i = 0; i < users.size(); i++) {
                if (users.get(i) == u) {
                    users.set(i, nu);
                    u = nu;
                    break;
                }
            }
        }
        u[8] = avatar;
        writeTsv("users.tsv", users);
        res.put("ok", "true");
        res.put("message", "头像已更新");
        return res;
    }

    static synchronized Map<String, String> logout(Map<String, String> req) {
        Map<String, String> res = new LinkedHashMap<>();
        String token = trim(req.get("token"));
        tokens.removeIf(t -> t.length > 0 && t[0].equals(token));
        writeTsv("tokens.tsv", tokens);
        res.put("ok", "true");
        return res;
    }

    static synchronized Map<String, String> bind(Map<String, String> req) {
        Map<String, String> res = new LinkedHashMap<>();
        String userId = userIdByToken(trim(req.get("token")));
        if (userId == null) {
            return err(res, "未登录或登录已过期");
        }
        String type = trim(req.get("type"));
        String target = trim(req.get("target"));
        String code = trim(req.get("code"));
        if (!("email".equals(type) || "phone".equals(type))) {
            return err(res, "type 只能是 email 或 phone");
        }
        if ("email".equals(type) && !target.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            return err(res, "邮箱格式不正确");
        }
        if ("phone".equals(type) && !target.matches("^1\\d{10}$")) {
            return err(res, "手机号格式不正确");
        }
        if (!checkCode(target, code)) {
            return err(res, "验证码错误或已过期");
        }
        for (String[] u : users) {
            if (u.length > 3 && !u[0].equals(userId) && (target.equals(u[2]) || target.equals(u[3]) || target.equals(u[1]))) {
                return err(res, "该账号已被其他用户使用");
            }
        }
        String[] u = userById(userId);
        if (u == null) {
            return err(res, "用户不存在");
        }
        if ("email".equals(type)) {
            u[2] = target;
            if (u[1].isEmpty() || u[1].contains("@")) {
                u[1] = target;
            }
        } else {
            u[3] = target;
            if (u[1].isEmpty()) {
                u[1] = target;
            }
        }
        writeTsv("users.tsv", users);
        res.put("ok", "true");
        res.put("account", u[1]);
        res.put("email", u[2]);
        res.put("phone", u[3]);
        return res;
    }

    static synchronized Map<String, String> feedback(Map<String, String> req) {
        Map<String, String> res = new LinkedHashMap<>();
        String content = trim(req.get("content"));
        String contact = trim(req.get("contact"));
        String account = "";
        String userId = userIdByToken(trim(req.get("token")));
        if (userId != null) {
            String[] u = userById(userId);
            if (u != null) {
                account = u[1];
            }
        }
        if (content.isEmpty()) {
            return err(res, "请填写反馈内容");
        }
        if (content.length() > 4000) {
            content = content.substring(0, 4000);
        }
        feedback.add(new String[]{String.valueOf(System.currentTimeMillis()), account, contact, content});
        writeTsv("feedback.tsv", feedback);
        boolean mailOk = false;
        if (smtpAuthCode != null && !smtpAuthCode.isEmpty() && mailTo != null && !mailTo.isEmpty()) {
            try {
                String body = "用户反馈\n时间：" + now() + "\n账号：" + (account.isEmpty() ? "（未登录）" : account)
                        + "\n联系方式：" + contact + "\n\n" + content + "\n";
                sendMail(mailTo, "六爻排盘 Bug&建议", body);
                mailOk = true;
            } catch (Exception ignored) { }
        }
        res.put("ok", "true");
        res.put("message", mailOk ? "反馈已收到，并已发送邮件通知作者" : "反馈已收到（保存在后台）");
        return res;
    }

    static Map<String, String> adminStats(HttpExchange ex) {
        Map<String, String> res = new LinkedHashMap<>();
        String key = query(ex, "key");
        if (!adminKey.equals(key)) {
            res.put("ok", "false");
            res.put("error", "管理密钥不正确");
            return res;
        }
        res.put("ok", "true");
        res.put("users", String.valueOf(users.size()));
        res.put("feedback", String.valueOf(feedback.size()));
        res.put("todayUsers", String.valueOf(countToday(users, 6)));
        res.put("todayFeedback", String.valueOf(countToday(feedback, 0)));
        return res;
    }

    static synchronized Map<String, String> adminDeleteUser(Map<String, String> req) {
        Map<String, String> res = new LinkedHashMap<>();
        if (!adminKey.equals(req.get("key"))) {
            res.put("ok", "false");
            res.put("error", "管理密钥不正确");
            return res;
        }
        String id = req.get("id");
        int idx = -1;
        String[] target = null;
        for (int i = 0; i < users.size(); i++) {
            String[] u = users.get(i);
            if (u.length > 0 && u[0].equals(id)) {
                idx = i;
                target = u;
                break;
            }
        }
        if (idx < 0 || target == null) {
            res.put("ok", "false");
            res.put("error", "用户不存在或已被注销");
            return res;
        }
        String account = target.length > 1 ? target[1] : "";
        String email = target.length > 2 ? target[2] : "";
        String phone = target.length > 3 ? target[3] : "";
        users.remove(idx);
        tokens.removeIf(t -> t.length > 1 && id.equals(t[1]));
        codes.removeIf(c -> c.length > 0 && (account.equals(c[0]) || (!email.isEmpty() && email.equals(c[0]))
                || (!phone.isEmpty() && phone.equals(c[0]))));
        writeTsv("users.tsv", users);
        writeTsv("tokens.tsv", tokens);
        writeTsv("codes.tsv", codes);
        res.put("ok", "true");
        res.put("message", "已注销用户 " + (account.isEmpty() ? id : account));
        return res;
    }

    static synchronized Map<String, String> adminDeleteFeedback(Map<String, String> req) {
        Map<String, String> res = new LinkedHashMap<>();
        if (!adminKey.equals(req.get("key"))) {
            res.put("ok", "false");
            res.put("error", "管理密钥不正确");
            return res;
        }
        String raw = req.get("indexes");
        if (raw == null || raw.trim().isEmpty()) {
            res.put("ok", "false");
            res.put("error", "未选择反馈");
            return res;
        }
        java.util.TreeSet<Integer> set = new java.util.TreeSet<>();
        for (String part : raw.split(",")) {
            try {
                int v = Integer.parseInt(part.trim());
                if (v >= 0 && v < feedback.size()) {
                    set.add(v);
                }
            } catch (Exception ignored) { }
        }
        if (set.isEmpty()) {
            res.put("ok", "false");
            res.put("error", "没有可删除的反馈");
            return res;
        }
        int deleted = 0;
        for (int idx : set.descendingSet()) {
            feedback.remove(idx);
            deleted++;
        }
        writeTsv("feedback.tsv", feedback);
        res.put("ok", "true");
        res.put("deleted", String.valueOf(deleted));
        return res;
    }
    static void adminPage(HttpExchange ex) {
        String key = query(ex, "key");
        if (!adminKey.equals(key)) {
            out(ex, 403, "text/html; charset=UTF-8", "<meta charset='utf-8'><h3>管理密钥不正确</h3><p>地址：/admin?key=你的adminKey</p>");
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("<!doctype html><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'><title>六爻排盘 管理后台</title>");
        sb.append("<style>body{font-family:system-ui,'Microsoft YaHei';background:#faf7ef;color:#2a251f;margin:24px;}"
                + "h1{font-size:22px} .stat{display:inline-block;margin:8px 18px 8px 0;padding:10px 16px;background:#fffdf8;border:1px solid #dfd1bb;border-radius:8px}"
                + "table{border-collapse:collapse;margin-top:12px;background:#fffdf8} th,td{border:1px solid #e2d5bf;padding:6px 10px;font-size:13px;text-align:left;vertical-align:top}"
                + "th{background:#f3e9d9} .m{color:#8a7a63;font-size:12px}"
                + ".danger{background:#fffaf7;border:1px solid #d9a79a;color:#b23a2f;border-radius:6px;padding:4px 9px;cursor:pointer;font-size:12px}"
                + ".danger:hover{background:#fbece7}.bar{margin:8px 0;display:flex;gap:12px;align-items:center;flex-wrap:wrap}"
                + ".bar label{font-size:13px;color:#5c5142;cursor:pointer}</style>");
        sb.append("<h1>六爻排盘 用户系统 管理后台</h1>");
        sb.append("<div class='m'>刷新页面即可更新数据 · ").append(now()).append("</div>");
        sb.append("<div><div class='stat'>用户总数：<b>").append(users.size()).append("</b></div>")
                .append("<div class='stat'>今日注册：<b>").append(countToday(users, 6)).append("</b></div>")
                .append("<div class='stat'>反馈总数：<b>").append(feedback.size()).append("</b></div>")
                .append("<div class='stat'>今日反馈：<b>").append(countToday(feedback, 0)).append("</b></div></div>");
        sb.append("<h2>用户列表</h2><table><tr><th>ID</th><th>账号</th><th>邮箱</th><th>手机号</th><th>注册时间</th><th>操作</th></tr>");
        for (int i = users.size() - 1; i >= 0; i--) {
            String[] u = users.get(i);
            sb.append("<tr><td>").append(esc(u[0])).append("</td><td>").append(esc(u[1])).append("</td><td>")
                    .append(esc(u[2])).append("</td><td>").append(esc(u[3])).append("</td><td>")
                    .append(esc(fmt(u.length > 6 ? u[6] : "0"))).append("</td><td>")
                    .append("<button class='danger' data-id='").append(esc(u[0])).append("' data-account='").append(esc(u[1]))
                    .append("' onclick='delUser(this)'>注销</button></td></tr>");
        }
        sb.append("</table>");
        sb.append("<h2>Bug&amp;建议反馈</h2>");
        sb.append("<div class='bar'><label><input type='checkbox' id='checkAll'> 全选</label>")
                .append("<button class='danger' id='delFeedback'>删除选中反馈</button></div>");
        sb.append("<table><tr><th></th><th>时间</th><th>账号</th><th>联系方式</th><th>内容</th></tr>");
        for (int i = feedback.size() - 1; i >= 0; i--) {
            String[] f = feedback.get(i);
            sb.append("<tr><td><input type='checkbox' class='fbcheck' value='").append(i).append("'></td><td>")
                    .append(esc(fmt(f[0]))).append("</td><td>").append(esc(f[1])).append("</td><td>")
                    .append(esc(f[2])).append("</td><td>").append(esc(f[3]).replace("\n", "<br>")).append("</td></tr>");
        }
        sb.append("</table>");
        sb.append("<script>");
        sb.append("var ADMIN_KEY=").append(LiuYaoWeb.js(adminKey)).append(";");
        sb.append("function postJson(url,data){return fetch(url,{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(data)}).then(function(r){return r.json();});}");
        sb.append("function delUser(btn){var id=btn.getAttribute('data-id'),account=btn.getAttribute('data-account');")
                .append("if(!confirm('确定彻底注销用户「'+account+'」吗？\\n账号和登录会话将删除，无法恢复；该用户提交的反馈会保留。'))return;")
                .append("postJson('/api/admin/delete-user',{key:ADMIN_KEY,id:id}).then(function(r){if(r.ok!=='true'){alert(r.error||'删除失败');return;}location.reload();})")
                .append(".catch(function(e){alert('请求失败：'+e);});}");
        sb.append("document.getElementById('checkAll').onchange=function(){var on=this.checked;document.querySelectorAll('.fbcheck').forEach(function(c){c.checked=on;});};");
        sb.append("document.getElementById('delFeedback').onclick=function(){var sel=Array.prototype.slice.call(document.querySelectorAll('.fbcheck:checked'));")
                .append("if(!sel.length){alert('请先勾选要删除的反馈');return;}")
                .append("if(!confirm('确定永久删除选中的 '+sel.length+' 条反馈吗？删除后不可恢复。'))return;")
                .append("var idx=sel.map(function(c){return c.value;}).join(',');")
                .append("postJson('/api/admin/delete-feedback',{key:ADMIN_KEY,indexes:idx}).then(function(r){if(r.ok!=='true'){alert(r.error||'删除失败');return;}location.reload();})")
                .append(".catch(function(e){alert('请求失败：'+e);});};");
        sb.append("</script>");
        out(ex, 200, "text/html; charset=UTF-8", sb.toString());
    }
    // ------------------------------------------------------------ 工具
    static Map<String, String> getOrPut(Map<String, String> m, String k, String v) {
        m.put(k, v);
        return m;
    }

    static boolean isValidAccount(String s) {
        if (s == null || s.isEmpty()) {
            return false;
        }
        if (s.contains("@")) {
            return s.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
        }
        return s.matches("^1\\d{10}$");
    }

    static boolean checkCode(String account, String code) {
        long now = System.currentTimeMillis();
        for (String[] c : codes) {
            if (c.length >= 3 && c[0].equals(account) && c[1].equals(code) && Long.parseLong(c[2]) >= now) {
                return true;
            }
        }
        return false;
    }

    static String userIdByToken(String token) {
        long now = System.currentTimeMillis();
        for (String[] t : tokens) {
            if (t.length >= 3 && t[0].equals(token) && Long.parseLong(t[2]) >= now) {
                return t[1];
            }
        }
        return null;
    }

    static String[] userById(String id) {
        for (String[] u : users) {
            if (u.length > 0 && u[0].equals(id)) {
                return u;
            }
        }
        return null;
    }

    static String newToken(String userId) {
        String token = UUID.randomUUID().toString().replace("-", "") + randomHex(8);
        tokens.removeIf(t -> t.length > 0 && t[0].equals(token));
        tokens.add(new String[]{token, userId, String.valueOf(System.currentTimeMillis() + TOKEN_TTL)});
        writeTsv("tokens.tsv", tokens);
        return token;
    }

    static Map<String, String> withToken(Map<String, String> res, String token, String id, String account,
                                         String email, String phone) {
        res.put("ok", "true");
        res.put("token", token);
        res.put("id", id);
        res.put("account", account);
        res.put("email", email == null ? "" : email);
        res.put("phone", phone == null ? "" : phone);
        String[] u = userById(id);
        res.put("avatar", u != null && u.length > 8 ? u[8] : "");
        return res;
    }

    static Map<String, String> err(Map<String, String> res, String msg) {
        res.put("ok", "false");
        res.put("error", msg);
        return res;
    }

    static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    static String randomHex(int bytes) {
        byte[] b = new byte[bytes];
        RANDOM.nextBytes(b);
        StringBuilder sb = new StringBuilder();
        for (byte x : b) {
            sb.append(String.format("%02x", x));
        }
        return sb.toString();
    }

    static String pbkdf2(String password, String saltHex) {
        try {
            byte[] salt = hexToBytes(saltHex);
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, 12000, 256);
            SecretKeyFactory skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            byte[] hash = skf.generateSecret(spec).getEncoded();
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    static byte[] hexToBytes(String hex) {
        int n = hex.length() / 2;
        byte[] out = new byte[n];
        for (int i = 0; i < n; i++) {
            out[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }

    static String now() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
    }

    static String fmt(String millis) {
        try {
            return new SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date(Long.parseLong(millis)));
        } catch (Exception e) {
            return "";
        }
    }

    static long countToday(List<String[]> rows, int col) {
        String today = new SimpleDateFormat("yyyy-MM-dd").format(new Date());
        long n = 0;
        for (String[] r : rows) {
            if (r.length > col && fmt(r[col]).startsWith(today)) {
                n++;
            }
        }
        return n;
    }

    static String query(HttpExchange ex, String name) {
        String q = ex.getRequestURI().getRawQuery();
        if (q == null) {
            return "";
        }
        for (String kv : q.split("&")) {
            int i = kv.indexOf('=');
            if (i > 0 && kv.substring(0, i).equals(name)) {
                return java.net.URLDecoder.decode(kv.substring(i + 1), StandardCharsets.UTF_8);
            }
        }
        return "";
    }

    static String esc(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    /** 极简 JSON：解析一层对象（字符串/数字/布尔）。 */
    static Map<String, String> parseFlatJson(String s) {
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
            int kq2 = findClosingQuote(s, kq + 1);
            if (kq2 < 0) {
                break;
            }
            String key = unescape(s.substring(kq + 1, kq2));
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
                int end = findClosingQuote(s, i + 1);
                if (end < 0) {
                    break;
                }
                val = unescape(s.substring(i + 1, end));
                i = end + 1;
            } else {
                int start = i;
                while (i < n && s.charAt(i) != ',' && s.charAt(i) != '}' && !Character.isWhitespace(s.charAt(i))) {
                    i++;
                }
                val = s.substring(start, i);
                if ("null".equals(val)) {
                    val = "";
                }
            }
            out.put(key, val);
        }
        return out;
    }

    static int findClosingQuote(String s, int from) {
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

    static String unescape(String s) {
        return s.replace("\\n", "\n").replace("\\r", "").replace("\\t", "\t").replace("\\\"", "\"")
                .replace("\\\\", "\\");
    }

    static String toJson(Map<String, String> map) {
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, String> e : map.entrySet()) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            sb.append('"').append(esc(e.getKey())).append("\":\"").append(esc(e.getValue())).append('"');
        }
        sb.append('}');
        return sb.toString();
    }

    // ------------------------------------------------------------ 邮件（QQ 邮箱 SMTP SSL）
    static void sendMail(String to, String subject, String body) throws Exception {
        try (SSLSocket sock = (SSLSocket) SSLSocketFactory.getDefault().createSocket(smtpHost, smtpPort)) {
            sock.setSoTimeout(15000);
            BufferedReader in = new BufferedReader(new InputStreamReader(sock.getInputStream(), StandardCharsets.UTF_8));
            BufferedWriter out = new BufferedWriter(new OutputStreamWriter(sock.getOutputStream(), StandardCharsets.UTF_8));
            readLineResponse(in);
            smtpCmd(out, in, "EHLO liuyao");
            smtpCmd(out, in, "AUTH LOGIN");
            smtpCmd(out, in, Base64.getEncoder().encodeToString(smtpUser.getBytes(StandardCharsets.UTF_8)));
            smtpCmd(out, in, Base64.getEncoder().encodeToString(smtpAuthCode.getBytes(StandardCharsets.UTF_8)));
            smtpCmd(out, in, "MAIL FROM:<" + smtpUser + ">");
            smtpCmd(out, in, "RCPT TO:<" + to + ">");
            smtpCmd(out, in, "DATA");
            String msg = "From: " + smtpUser + "\r\nTo: " + to + "\r\nSubject: =?UTF-8?B?"
                    + Base64.getEncoder().encodeToString(subject.getBytes(StandardCharsets.UTF_8)) + "?=\r\n"
                    + "MIME-Version: 1.0\r\nContent-Type: text/plain; charset=UTF-8\r\nContent-Transfer-Encoding: base64\r\n\r\n"
                    + Base64.getMimeEncoder(76, "\r\n".getBytes(StandardCharsets.UTF_8)).encodeToString(body.getBytes(StandardCharsets.UTF_8))
                    + "\r\n.";
            smtpCmd(out, in, msg);
            smtpCmd(out, in, "QUIT");
        }
    }

    static String smtpCmd(BufferedWriter out, BufferedReader in, String line) throws IOException {
        out.write(line + "\r\n");
        out.flush();
        String resp = readLineResponse(in);
        int code = resp.isEmpty() ? 0 : Integer.parseInt(resp.substring(0, Math.min(3, resp.length())));
        if (code >= 400) {
            throw new IOException("SMTP 错误：" + resp.trim());
        }
        return resp;
    }

    static String readLineResponse(BufferedReader in) throws IOException {
        StringBuilder sb = new StringBuilder();
        String l;
        while ((l = in.readLine()) != null) {
            sb.append(l).append('\n');
            if (l.length() < 4 || l.charAt(3) != '-') {
                break;
            }
        }
        return sb.toString();
    }
}
