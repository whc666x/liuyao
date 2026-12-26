import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** 一次性工具：通过 GitHub REST API 创建仓库、批量上传文件、创建 Release 并上传附件。 */
public final class GitHubUpload {
    static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(25)).build();
    static String token;
    static final Pattern STATUS = Pattern.compile("\\bHTTP (\\d{3})\\b");
    static int lastStatus = 0;

    public static void main(String[] args) throws Exception {
        token = System.getenv("GH_TOKEN");
        if (token == null || token.isEmpty()) {
            throw new IllegalStateException("请先设置环境变量 GH_TOKEN");
        }
        String cmd = args[0];
        if ("verify".equals(cmd)) {
            String body = request("GET", "https://api.github.com/user", null, "application/json", null);
            System.out.println("user: " + field(body, "login") + " status=" + lastStatus);
        } else if ("push".equals(cmd)) {
            Path dir = Paths.get(args[1]);
            String repo = args[2];
            String message = args.length > 3 ? args[3] : "upload";
            push(dir, repo, message);
        } else if ("release".equals(cmd)) {
            String repo = args[1];
            String tag = args[2];
            String title = args[3];
            String bodyFile = args[4];
            List<String> assets = new ArrayList<>();
            for (int i = 5; i < args.length; i++) {
                assets.add(args[i]);
            }
            release(repo, tag, title, bodyFile, assets);
        } else {
            throw new IllegalArgumentException("用法: verify | push <目录> <owner/repo> [message] | release <owner/repo> <tag> <标题> <说明文件> <附件...>");
        }
    }

    static String request(String method, String url, String body, String contentType, Path file) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(120))
                .header("Authorization", "Bearer " + token)
                .header("User-Agent", "liuyao-upload")
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28");
        HttpRequest.BodyPublisher pub;
        if (file != null) {
            pub = HttpRequest.BodyPublishers.ofFile(file);
        } else if (body != null) {
            pub = HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8);
        } else {
            pub = HttpRequest.BodyPublishers.noBody();
        }
        if (contentType != null) {
            b.header("Content-Type", contentType);
        }
        HttpRequest req = b.method(method, pub).build();
        HttpResponse<String> resp = CLIENT.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        lastStatus = resp.statusCode();
        return resp.body();
    }

    static void push(Path dir, String repo, String message) throws Exception {
        String defaultBranch = "main";
        String repoJson = request("GET", "https://api.github.com/repos/" + repo, null, "application/json", null);
        if (lastStatus == 404) {
            String create = "{\"name\":\"" + repo.substring(repo.indexOf('/') + 1)
                    + "\",\"description\":\"六爻排盘 · Java Swing 增强版（自动更新）\",\"public\":true,\"has_issues\":true}";
            String created = request("POST", "https://api.github.com/user/repos", create, "application/json", null);
            System.out.println("created repo: " + field(created, "full_name") + " status=" + lastStatus);
            if (lastStatus != 201 && lastStatus != 200) {
                throw new IllegalStateException("创建仓库失败: " + created);
            }
            // 重新读取默认分支
            String again = request("GET", "https://api.github.com/repos/" + repo, null, "application/json", null);
            String db = field(again, "default_branch");
            if (!db.isEmpty()) {
                defaultBranch = db;
            }
        } else {
            String db = field(repoJson, "default_branch");
            if (!db.isEmpty()) {
                defaultBranch = db;
            }
            System.out.println("repo exists, default_branch=" + defaultBranch);
        }

        List<Path> files = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.filter(Files::isRegularFile).forEach(files::add);
        }
        files.sort((a, b) -> a.toString().compareToIgnoreCase(b.toString()));
        System.out.println("files: " + files.size());

        int idx = 0;
        for (Path f : files) {
            String rel = dir.relativize(f).toString().replace('\\', '/');

            String b64 = Base64.getEncoder().encodeToString(Files.readAllBytes(f));
            String urlPath = "https://api.github.com/repos/" + repo + "/contents/" + encodePath(rel);
            String existingSha = "";
            request("GET", urlPath + "?ref=" + defaultBranch, null, "application/json", null);
            if (lastStatus == 200) {
                existingSha = field(request("GET", urlPath + "?ref=" + defaultBranch, null, "application/json", null), "sha");
            }
            String body = "{\"message\":\"" + esc(message + " · " + rel) + "\",\"content\":\"" + b64
                    + "\",\"branch\":\"" + defaultBranch + "\""
                    + (existingSha.isEmpty() ? "" : ",\"sha\":\"" + existingSha + "\"") + "}";
            String resp = request("PUT", urlPath, body, "application/json", null);
            if (lastStatus != 201 && lastStatus != 200) {
                if (rel.startsWith(".github/workflows/")) {
                    System.out.println("SKIP(需要 token 的 workflow 权限): " + rel);
                    continue;
                }
                throw new IllegalStateException("上传失败(" + rel + "): " + resp);
            }
            idx++;
            if (idx % 10 == 0) {
                System.out.println("uploaded " + idx + "/" + files.size());
            }
        }
        System.out.println("pushed " + idx + " files to branch " + defaultBranch);
    }

    static String encodePath(String p) {
        StringBuilder sb = new StringBuilder();
        for (String seg : p.split("/")) {
            if (sb.length() > 0) {
                sb.append('/');
            }
            try {
                sb.append(java.net.URLEncoder.encode(seg, StandardCharsets.UTF_8).replace("+", "%20"));
            } catch (Exception e) {
                sb.append(seg);
            }
        }
        return sb.toString();
    }

    static void release(String repo, String tag, String title, String bodyFile, List<String> assets) throws Exception {
        String notes = Files.readString(Paths.get(bodyFile), StandardCharsets.UTF_8);
        String body = "{\"tag_name\":\"" + esc(tag) + "\",\"name\":\"" + esc(title)
                + "\",\"body\":\"" + esc(notes) + "\",\"draft\":false,\"prerelease\":false}";
        String resp = request("POST", "https://api.github.com/repos/" + repo + "/releases", body, "application/json", null);
        String id;
        if (lastStatus == 201) {
            id = field(resp, "id");
            System.out.println("release id=" + id + " tag=" + field(resp, "tag_name"));
        } else {
            // 该 tag 的 Release 已存在：改为更新（改说明 + 替换同名附件）
            String existing = request("GET", "https://api.github.com/repos/" + repo + "/releases/tags/" + tag, null, "application/json", null);
            if (lastStatus != 200) {
                throw new IllegalStateException("创建/查找 Release 失败: " + resp);
            }
            id = field(existing, "id");
            String patch = request("PATCH", "https://api.github.com/repos/" + repo + "/releases/" + id,
                    "{\"name\":\"" + esc(title) + "\",\"body\":\"" + esc(notes) + "\"}", "application/json", null);
            System.out.println("release exists, updated id=" + id + " status=" + lastStatus);
            java.util.Map<String, Long> oldAssets = new java.util.HashMap<>();
            java.util.regex.Matcher am = java.util.regex.Pattern.compile("\"id\":(\\d+),\"node_id\":\"[^\"]*\",\"name\":\"([^\"]*)\"").matcher(existing);
            while (am.find()) {
                oldAssets.put(am.group(2), Long.parseLong(am.group(1)));
            }
            for (String asset : assets) {
                String name = Paths.get(asset).getFileName().toString();
                Long aid = oldAssets.get(name);
                if (aid != null) {
                    request("DELETE", "https://api.github.com/repos/" + repo + "/releases/assets/" + aid, null, "application/json", null);
                    System.out.println("delete old asset " + name + " status=" + lastStatus);
                }
            }
        }
        for (String asset : assets) {
            Path p = Paths.get(asset);
            String name = p.getFileName().toString();
            String url = "https://uploads.github.com/repos/" + repo + "/releases/" + id + "/assets?name="
                    + java.net.URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20");
            String up = request("POST", url, null, "application/octet-stream", p);
            System.out.println("asset " + name + " status=" + lastStatus);
            if (lastStatus != 201) {
                System.out.println("  -> " + up);
            }
        }
    }

    static String field(String json, String name) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(name) + "\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
        if (m.find()) {
            return m.group(1);
        }
        m = Pattern.compile("\"" + Pattern.quote(name) + "\"\\s*:\\s*(\\d+)").matcher(json);
        return m.find() ? m.group(1) : "";
    }

    static String esc(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "");
    }
}
