package liuyao.core;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 起卦历史：一行一盘，存于 liuyao.home（默认 ~/.liuyao）下的 history.tsv。
 * 字段：毫秒时间戳 \t 时间串 \t 六爻值 \t 本卦 \t 变卦 \t 动爻
 */
final class LiuYaoHistory {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final int MAX = 200;

    private LiuYaoHistory() {
    }

    static final class Entry {
        long millis;
        String datetime;
        int[] values;
        String gua;
        String bian;
        String moving;

        LocalDateTime time() {
            return LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(millis),
                    LiuYaoCore.ZONE);
        }
    }

    static File home() {
        String prop = System.getProperty("liuyao.home");
        File dir;
        if (prop != null && !prop.isBlank()) {
            dir = new File(prop);
        } else {
            dir = new File(System.getProperty("user.home", "."), ".liuyao");
        }
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    static File file() {
        return new File(home(), "history.tsv");
    }

    static List<Entry> load() {
        List<Entry> out = new ArrayList<>();
        File f = file();
        if (!f.isFile()) {
            return out;
        }
        try {
            for (String line : Files.readAllLines(f.toPath(), StandardCharsets.UTF_8)) {
                if (line.isBlank()) {
                    continue;
                }
                String[] parts = line.split("\t", -1);
                if (parts.length < 6) {
                    continue;
                }
                Entry e = new Entry();
                e.millis = Long.parseLong(parts[0].trim());
                e.datetime = parts[1];
                String[] vs = parts[2].split(",");
                if (vs.length != 6) {
                    continue;
                }
                e.values = new int[6];
                for (int i = 0; i < 6; i++) {
                    e.values[i] = Integer.parseInt(vs[i].trim());
                }
                e.gua = parts[3];
                e.bian = parts[4];
                e.moving = parts[5];
                out.add(e);
            }
        } catch (IOException | RuntimeException ignored) {
            // 文件损坏则忽略，不影响主流程
        }
        out.sort((a, b) -> Long.compare(b.millis, a.millis));
        return out;
    }

    static void save(List<Entry> entries) {
        StringBuilder sb = new StringBuilder();
        int count = 0;
        for (Entry e : entries) {
            if (count++ >= MAX) {
                break;
            }
            sb.append(e.millis).append('\t').append(e.datetime).append('\t');
            for (int i = 0; i < 6; i++) {
                if (i > 0) {
                    sb.append(',');
                }
                sb.append(e.values[i]);
            }
            sb.append('\t').append(nz(e.gua)).append('\t').append(nz(e.bian)).append('\t').append(nz(e.moving))
                    .append('\n');
        }
        try {
            Files.write(file().toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // 写失败不影响使用
        }
    }

    private static String nz(String s) {
        return s == null ? "" : s.replace('\t', ' ').replace('\n', ' ');
    }

    static Entry of(LiuYaoCore.Chart chart) {
        Entry e = new Entry();
        e.millis = chart.time.atZone(LiuYaoCore.ZONE).toInstant().toEpochMilli();
        e.datetime = chart.time.format(FMT);
        e.values = chart.values.clone();
        e.gua = chart.ben.name;
        e.bian = chart.hasMoving ? chart.bian.name : "";
        e.moving = chart.movingText();
        return e;
    }

    /** 记录一盘（去重：同时间同爻值不重复写入）。 */
    static List<Entry> record(LiuYaoCore.Chart chart, List<Entry> current) {
        Entry e = of(chart);
        List<Entry> list = current == null ? load() : current;
        for (Entry old : list) {
            if (old.millis == e.millis && java.util.Arrays.equals(old.values, e.values)) {
                return list;
            }
        }
        list.add(0, e);
        while (list.size() > MAX) {
            list.remove(list.size() - 1);
        }
        save(list);
        return list;
    }
}
