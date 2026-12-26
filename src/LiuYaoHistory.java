import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 起卦历史：一行一盘，存于「程序目录\records\history.tsv」（不可写时退回 ~/.liuyao）。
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
        String question = "";
        String name = "";
        String gender = "";
        String code = "";
        String yong = "";
        String comment = "";
        // 简道云档案字段（表格1/表格2）
        boolean daiZhan = false;      // 是否代占（是/不是）
        String guaShi = "";           // 卦师
        String category = "";         // 大类
        String fee = "";              // 卦金
        String contact = "";          // 卦主联系方式
        String extra = "";            // 其他补充
        String verified = "未知";      // 是否应验
        String dataId = "";           // 简道云 data_id（导入保留）
        String serial = "";           // 占卜编号（导入保留）

        /** 记录名：卦主 + 性别 + 「问」+ 问题，如「张三男问10月运势」；没填则用「某某」「未知」。 */
        String recordName() {
            StringBuilder sb = new StringBuilder();
            sb.append(name == null || name.isBlank() ? "\u67D0\u67D0" : name.trim());
            if (gender != null && !gender.isBlank()) {
                sb.append(gender.trim());
            }
            sb.append('\u95EE').append(question == null || question.isBlank() ? "\u672A\u77E5" : question.trim());
            return sb.toString();
        }

        LocalDateTime time() {
            return LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(millis),
                    LiuYaoCore.ZONE);
        }
    }

    /** 程序所在目录（app-image 里是 <根>\app\liuyao.jar 的父级的父级）。 */
    private static File appDir() {
        try {
            File code = new File(LiuYaoHistory.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            File base = code.isFile() ? code.getParentFile() : code;
            if (base != null && base.getName().equals("app") && base.getParentFile() != null) {
                return base.getParentFile();
            }
            return base;
        } catch (Exception ignored) {
            return null;
        }
    }

    private static boolean ensureWritable(File dir) {
        if (dir == null) {
            return false;
        }
        if (!dir.isDirectory() && !dir.mkdirs()) {
            return false;
        }
        File probe = new File(dir, ".wtest");
        try {
            java.nio.file.Files.write(probe.toPath(), new byte[]{1});
            probe.delete();
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    /**
     * 记录目录：优先放在程序目录下的 records\（绿色版/安装版都随程序走），
     * 程序目录不可写时退回 ~/.liuyao。旧位置的数据会自动迁移一次。
     */
    static File home() {
        String prop = System.getProperty("liuyao.home");
        if (prop != null && !prop.isBlank()) {
            File dir = new File(prop);
            dir.mkdirs();
            return dir;
        }

        File legacy = new File(System.getProperty("user.home", "."), ".liuyao");
        File app = appDir();
        if (app != null) {
            File dir = new File(app, "records");
            if (ensureWritable(dir)) {
                migrate(legacy, dir);
                return dir;
            }
        }
        legacy.mkdirs();
        return legacy;
    }

    /** 旧目录（~/.liuyao）里的 history.tsv 迁移到新目录，只在目标不存在时做一次。 */
    private static void migrate(File legacy, File dir) {
        try {
            File from = new File(legacy, "history.tsv");
            File to = new File(dir, "history.tsv");
            if (from.isFile() && !to.isFile()) {
                java.nio.file.Files.copy(from.toPath(), to.toPath());
            }
        } catch (Exception ignored) {
            // 迁移失败不影响新目录使用
        }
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
                if (parts.length > 6) {
                    e.question = parts[6];
                }
                if (parts.length > 7) {
                    e.name = parts[7];
                }
                if (parts.length > 8) {
                    e.gender = parts[8];
                }
                if (parts.length > 9) {
                    e.code = parts[9];
                }
                if (parts.length > 10) {
                    e.yong = parts[10];
                }
                if (parts.length > 11) {
                    e.comment = parts[11];
                }
                if (parts.length > 12) {
                    e.daiZhan = "是".equals(parts[12]);
                }
                if (parts.length > 13) {
                    e.guaShi = parts[13];
                }
                if (parts.length > 14) {
                    e.category = parts[14];
                }
                if (parts.length > 15) {
                    e.fee = parts[15];
                }
                if (parts.length > 16) {
                    e.contact = parts[16];
                }
                if (parts.length > 17) {
                    e.extra = parts[17];
                }
                if (parts.length > 18) {
                    e.verified = parts[18].isEmpty() ? "未知" : parts[18];
                }
                if (parts.length > 19) {
                    e.dataId = parts[19];
                }
                if (parts.length > 20) {
                    e.serial = parts[20];
                }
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
                    .append('\t').append(nz(e.question)).append('\t').append(nz(e.name)).append('\t').append(nz(e.gender))
                    .append('\t').append(nz(e.code)).append('\t').append(nz(e.yong)).append('\t').append(nz(e.comment))
                    .append('\t').append(e.daiZhan ? "是" : "不是")
                    .append('\t').append(nz(e.guaShi)).append('\t').append(nz(e.category)).append('\t').append(nz(e.fee))
                    .append('\t').append(nz(e.contact)).append('\t').append(nz(e.extra))
                    .append('\t').append(nz(e.verified == null || e.verified.isEmpty() ? "未知" : e.verified))
                    .append('\t').append(nz(e.dataId)).append('\t').append(nz(e.serial))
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
        return of(chart, "", "", "", 0, "");
    }

    static Entry of(LiuYaoCore.Chart chart, String question, String name, String gender, int yongPos, String comment) {
        Entry e = of(chart, question, name, gender);
        e.code = LiuYaoCore.chartCode(chart);
        e.yong = LiuYaoCore.yongCode(yongPos);
        e.comment = comment == null ? "" : comment;
        return e;
    }

    static Entry of(LiuYaoCore.Chart chart, String question, String name, String gender) {
        Entry e = new Entry();
        e.question = question == null ? "" : question;
        e.name = name == null ? "" : name;
        e.gender = gender == null ? "" : gender;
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
        return record(chart, current, "", "", "", 0, "");
    }
    static List<Entry> record(LiuYaoCore.Chart chart, List<Entry> current, String question, String name, String gender) {
        return record(chart, current, question, name, gender, 0, "");
    }

    /** 记录一盘并把档案字段（简道云）一起写入。 */
    static List<Entry> recordArchive(LiuYaoCore.Chart chart, List<Entry> current, String question, String name,
                                     String gender, int yongPos, String comment, Entry archive) {
        List<Entry> list = record(chart, current, question, name, gender, yongPos, comment);
        long m = chart.time.atZone(LiuYaoCore.ZONE).toInstant().toEpochMilli();
        for (Entry e : list) {
            if (e.millis == m && java.util.Arrays.equals(e.values, chart.values)) {
                e.daiZhan = archive.daiZhan;
                e.guaShi = archive.guaShi;
                e.category = archive.category;
                e.fee = archive.fee;
                e.contact = archive.contact;
                e.extra = archive.extra;
                e.verified = archive.verified;
                e.dataId = archive.dataId;
                e.serial = archive.serial;
                break;
            }
        }
        save(list);
        return list;
    }

    static List<Entry> record(LiuYaoCore.Chart chart, List<Entry> current, String question, String name,
                              String gender, int yongPos, String comment) {
        Entry e = of(chart, question, name, gender, yongPos, comment);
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

