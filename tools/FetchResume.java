import java.io.*;
import java.net.*;
import java.nio.file.*;

/**
 * 支持断点续传的下载器（Java 17，无需 curl/openssl）。
 * 用法：java FetchResume <url> <outfile> [maxRetries]
 * 行为：读取本地已有长度，用 Range 续传；失败重试；完成后打印总字节数。
 */
public class FetchResume {
    public static void main(String[] args) throws Exception {
        String url = args[0];
        Path out = Paths.get(args[1]);
        int maxRetries = args.length > 2 ? Integer.parseInt(args[2]) : 40;
        long total = contentLength(url);
        System.out.println("目标大小: " + (total > 0 ? total + " 字节 (" + (total / 1048576.0) + " MB)" : "未知"));

        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            long have = Files.exists(out) ? Files.size(out) : 0;
            if (total > 0 && have >= total) break;
            try {
                have = download(url, out, have);
                if (total > 0 && have >= total) break;
                System.out.println("第 " + attempt + " 次结束，已有 " + have + " / " + total);
            } catch (Exception e) {
                System.out.println("第 " + attempt + " 次中断: " + e.getMessage());
                Thread.sleep(1500);
            }
        }
        long size = Files.exists(out) ? Files.size(out) : 0;
        System.out.println("完成: " + out.toAbsolutePath() + " = " + size + " 字节"
                + (total > 0 ? (size == total ? "（大小一致 ✓）" : "（仍不完整 ✗）") : ""));
    }

    static long contentLength(String url) {
        try {
            HttpURLConnection c = open(url);
            c.setRequestMethod("HEAD");
            int code = c.getResponseCode();
            long len = c.getContentLengthLong();
            c.disconnect();
            if (code == 200 && len > 0) return len;
        } catch (Exception ignored) {
        }
        try {
            HttpURLConnection c = open(url);
            c.setRequestProperty("Range", "bytes=0-0");
            int code = c.getResponseCode();
            String cr = c.getHeaderField("Content-Range");
            c.disconnect();
            if (cr != null && cr.contains("/")) {
                return Long.parseLong(cr.substring(cr.lastIndexOf('/') + 1).trim());
            }
        } catch (Exception ignored) {
        }
        return -1;
    }

    static long download(String url, Path out, long from) throws IOException {
        HttpURLConnection c = open(url);
        if (from > 0) c.setRequestProperty("Range", "bytes=" + from + "-");
        int code = c.getResponseCode();
        if (code != 200 && code != 206) throw new IOException("HTTP " + code);
        long written = from;
        try (InputStream in = c.getInputStream();
             OutputStream os = new FileOutputStream(out.toFile(), from > 0)) {
            byte[] buf = new byte[65536];
            int n;
            long lastReport = System.currentTimeMillis();
            while ((n = in.read(buf)) > 0) {
                os.write(buf, 0, n);
                written += n;
                if (System.currentTimeMillis() - lastReport > 15000) {
                    System.out.println("  ... " + written + " 字节 (" + (written / 1048576.0) + " MB)");
                    lastReport = System.currentTimeMillis();
                }
            }
        } finally {
            c.disconnect();
        }
        return written;
    }

    static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(30000);
        c.setReadTimeout(60000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "Mozilla/5.0");
        return c;
    }
}
