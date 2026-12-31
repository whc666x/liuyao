import java.util.List;

/** 文本化：纯文本 / Markdown / HTML 三种导出格式。 */
final class LiuYaoText {

    /** 「姓名 · 性别」合成一行；两者都空则返回空串。 */
    static String hostLine(String name, String gender) {
        StringBuilder sb = new StringBuilder();
        if (name != null && !name.isBlank()) {
            sb.append(name.trim());
        }
        if (gender != null && !gender.isBlank()) {
            if (sb.length() > 0) {
                sb.append(" · ");
            }
            sb.append(gender.trim());
        }
        return sb.toString();
    }

    static final String VERSION = "v0.0.36";

    private LiuYaoText() {
    }

    // ---------------------------------------------------------------- 编码 · 校验

    private static final java.time.format.DateTimeFormatter FMT =
            java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 整卦编码（含用神位码，若已定用神）。 */
    static String code(LiuYaoCore.Chart chart, LiuYaoAux.Analysis a) {
        return LiuYaoCore.chartCode(chart) + LiuYaoCore.yongCode(a.yongPos);
    }

    static String saveTime() {
        return java.time.LocalDateTime.now().format(FMT);
    }

    /** 记录的校验码（CRC32，十六进制 8 位），覆盖时间/编码/卦主/性别/占问/解评。 */
    static String checksum(String time, String code, String name, String gender, String question, String comment) {
        String s = nz(time) + "|" + nz(code) + "|" + nz(name) + "|" + nz(gender) + "|" + nz(question) + "|" + nz(comment);
        java.util.zip.CRC32 crc = new java.util.zip.CRC32();
        crc.update(s.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return String.format("%08X", crc.getValue());
    }

    private static String nz(String s) {
        return s == null ? "" : s.replace("\r", "").replace("\n", " ").trim();
    }

    /** 机器可读的记录块（导入时按它还原并校验）。 */
    static String recordBlock(LiuYaoCore.Chart chart, LiuYaoAux.Analysis a, String question,
                              String hostName, String hostGender, String comment) {
        String time = chart.time.format(FMT);
        String code = code(chart, a);
        String name = nz(hostName);
        String gender = nz(hostGender);
        String q = nz(question);
        String cm = nz(comment);
        StringBuilder sb = new StringBuilder();
        sb.append("【记录】\n");
        sb.append("时间=").append(time).append('\n');
        sb.append("编码=").append(code).append('\n');
        sb.append("卦主=").append(name).append('\n');
        sb.append("性别=").append(gender).append('\n');
        sb.append("占问=").append(q).append('\n');
        sb.append("解评=").append(cm).append('\n');
        sb.append("校验=").append(checksum(time, code, name, gender, q, cm)).append('\n');
        return sb.toString();
    }
    // ---------------------------------------------------------------- 公共片段


    private static String movingText(LiuYaoCore.Chart c) {
        return c.hasMoving ? c.movingText() : "无";
    }

    // ---------------------------------------------------------------- 纯文本

    static String plain(LiuYaoCore.Chart chart, LiuYaoAux.Analysis a) {
        return plain(chart, a, null);
    }

    static String plain(LiuYaoCore.Chart chart, LiuYaoAux.Analysis a, String question) {
        return plain(chart, a, question, "", "");
    }

    static String plain(LiuYaoCore.Chart chart, LiuYaoAux.Analysis a, String question, String hostName, String hostGender) {
        return plain(chart, a, question, hostName, hostGender, "");
    }

    static String plain(LiuYaoCore.Chart chart, LiuYaoAux.Analysis a, String question,
                        String hostName, String hostGender, String comment) {
        StringBuilder sb = new StringBuilder();
        sb.append("六爻排盘　").append(LiuYaoText.VERSION).append('\n');
        sb.append("════════════════════════════\n");
        String host = hostLine(hostName, hostGender);
        if (!host.isEmpty()) {
            sb.append("卦主　").append(host).append('\n');
        }
        if (question != null && !question.isBlank()) {
            sb.append("占问　").append(question.trim()).append('\n');
        }
        sb.append("时间　").append(chart.time.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")))
                .append(' ').append(LiuYaoCore.weekday(chart.time)).append('\n');
        sb.append("四柱　").append(chart.pillars.year.text()).append("年 ")
                .append(chart.pillars.month.text()).append("月 ")
                .append(chart.pillars.day.text()).append("日 ")
                .append(chart.pillars.hour.text()).append("时\n");
        sb.append("旬空　").append(chart.xunKong).append('\n');
        sb.append("本卦　").append(chart.ben.name).append("（").append(chart.ben.palaceName()).append("宫·")
                .append(chart.ben.palaceElementName()).append("·").append(chart.ben.sequenceLabel()).append("卦）")
                .append("　世").append(LiuYaoAux.Li(chart.ben.shi)).append(" 应").append(LiuYaoAux.Li(chart.ben.ying))
                .append('\n');
        if (chart.hasMoving) {
            sb.append("变卦　").append(chart.bian.name).append('\n');
        }
        sb.append("动爻　").append(movingText(chart)).append('\n');
        sb.append("卦体　").append(a.guaTi).append("　世应：").append(a.shiYing).append('\n');
        sb.append("用神　").append(a.yongText).append('\n');
        if (!a.yongDetail.isEmpty()) {
            sb.append("　　　").append(a.yongDetail).append('\n');
        }

        sb.append("\n【六爻】\n");
        for (int i = 5; i >= 0; i--) {
            LiuYaoCore.Row r = chart.rows.get(i);
            sb.append("第").append(LiuYaoAux.Li(i + 1)).append("爻　").append(r.shen).append(' ')
                    .append(r.relation).append(' ').append(r.naJia.textWithElement()).append(' ')
                    .append(r.yang ? "阳" : "阴").append(r.moving ? " 动" : " 静");
            if (r.moving) {
                sb.append(" → ").append(r.bianRelation).append(' ').append(r.bianNaJia.textWithElement());
            }
            if (i + 1 == chart.ben.shi) {
                sb.append("　世");
            }
            if (i + 1 == chart.ben.ying) {
                sb.append("　应");
            }
            sb.append('\n');
            for (int k = 1; k < a.rows[i].detail.size(); k++) {
                sb.append("　").append(a.rows[i].detail.get(k)).append('\n');
            }
        }

        sb.append("\n【卦级】\n");
        for (String note : a.chartNotes) {
            sb.append("· ").append(note).append('\n');
        }
        sb.append("五行：木 火 土 金 水\n");
        sb.append("说明：○ 老阳　× 老阴　老变少不变\n");
        sb.append("编码　").append(code(chart, a)).append('\n');
        sb.append("保存　").append(saveTime()).append('\n');
        if (comment != null && !comment.isBlank()) {
            sb.append("\n【解评】\n").append(comment.trim()).append('\n');
        }
        sb.append('\n').append(recordBlock(chart, a, question, hostName, hostGender, comment));
        return sb.toString();
    }

    // ---------------------------------------------------------------- Markdown

    private static final String[] ELEM_HEX = {"#3F6F4E", "#B23A2F", "#A8742C", "#7D6B38", "#2F5F7A"};

    static String markdown(LiuYaoCore.Chart chart, LiuYaoAux.Analysis a) {
        return markdown(chart, a, null);
    }

    static String markdown(LiuYaoCore.Chart chart, LiuYaoAux.Analysis a, String question) {
        return markdown(chart, a, question, "", "");
    }

    static String markdown(LiuYaoCore.Chart chart, LiuYaoAux.Analysis a, String question, String hostName, String hostGender) {
        return markdown(chart, a, question, hostName, hostGender, "");
    }

    static String markdown(LiuYaoCore.Chart chart, LiuYaoAux.Analysis a, String question,
                           String hostName, String hostGender, String comment) {
        StringBuilder sb = new StringBuilder();
        sb.append("# 六爻排盘 · ").append(chart.ben.name).append('\n').append('\n');
        sb.append("| 项目 | 内容 |\n| --- | --- |\n");
        String host = hostLine(hostName, hostGender);
        if (!host.isEmpty()) {
            sb.append("| 卦主 | ").append(host).append(" |\n");
        }
        if (question != null && !question.isBlank()) {
            sb.append("| 占问 | ").append(question.trim()).append(" |\n");
        }
        sb.append("| 时间 | ").append(chart.time.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")))
                .append(' ').append(LiuYaoCore.weekday(chart.time)).append(" |\n");
        sb.append("| 四柱 | ").append(chart.pillars.year.text()).append("年 ")
                .append(chart.pillars.month.text()).append("月 ")
                .append(chart.pillars.day.text()).append("日 ")
                .append(chart.pillars.hour.text()).append("时 |\n");
        sb.append("| 旬空 | ").append(chart.xunKong).append(" |\n");
        sb.append("| 本卦 | ").append(chart.ben.name).append("（").append(chart.ben.palaceName()).append("宫·")
                .append(chart.ben.palaceElementName()).append("·").append(chart.ben.sequenceLabel()).append("卦） |\n");
        if (chart.hasMoving) {
            sb.append("| 变卦 | ").append(chart.bian.name).append(" |\n");
        }
        sb.append("| 动爻 | ").append(movingText(chart)).append(" |\n");
        sb.append("| 卦体 | ").append(a.guaTi).append(" · ").append(a.shiYing).append(" |\n");
        sb.append("| 用神 | ").append(a.yongText).append(" |\n");
        if (!a.yongDetail.isEmpty()) {
            sb.append("| 用神定位 | ").append(a.yongDetail).append(" |\n");
        }
        sb.append("| 编码 | ").append(code(chart, a)).append(" |\n");
        sb.append("| 保存 | ").append(saveTime()).append(" |\n");
        sb.append('\n').append("## 六爻\n\n");
        sb.append("| 爻位 | 六神 | 六亲 | 纳甲 | 阴阳 | 动 | 断卦 |\n");
        sb.append("| --- | --- | --- | --- | --- | --- | --- |\n");
        for (int i = 5; i >= 0; i--) {
            LiuYaoCore.Row r = chart.rows.get(i);
            String pos = LiuYaoAux.Li(i + 1) + (i + 1 == chart.ben.shi ? "·世" : (i + 1 == chart.ben.ying ? "·应" : ""));
            StringBuilder ann = new StringBuilder();
            for (LiuYaoAux.Note note : a.rows[i].line) {
                if (ann.length() > 0) {
                    ann.append(' ');
                }
                ann.append(note.text);
            }
            sb.append("| ").append(pos).append(" | ").append(r.shen).append(" | ").append(r.relation)
                    .append(" | ").append(r.naJia.textWithElement()).append(" | ").append(r.yang ? "阳" : "阴")
                    .append(" | ").append(r.moving ? (r.yang ? "○" : "×") : "").append(" | ").append(ann).append(" |\n");
        }
        sb.append('\n').append("## 逐爻详断\n\n");
        for (int i = 5; i >= 0; i--) {
            sb.append("### 第").append(LiuYaoAux.Li(i + 1)).append("爻\n\n");
            for (String line : a.rows[i].detail) {
                sb.append("- ").append(line).append('\n');
            }
            sb.append('\n');
        }
        sb.append("## 卦级提示\n\n");
        for (String note : a.chartNotes) {
            sb.append("- ").append(note).append('\n');
        }
        if (comment != null && !comment.isBlank()) {
            sb.append("\n## 解评\n\n").append(comment.trim()).append('\n');
        }
        sb.append('\n').append("<sub>由「六爻排盘」导出</sub>\n");
        sb.append("\n```\n").append(recordBlock(chart, a, question, hostName, hostGender, comment)).append("```\n");
        return sb.toString();
    }

    // ---------------------------------------------------------------- HTML

    static String html(LiuYaoCore.Chart chart, LiuYaoAux.Analysis a) {
        return html(chart, a, null);
    }

    static String html(LiuYaoCore.Chart chart, LiuYaoAux.Analysis a, String question) {
        return html(chart, a, question, "", "");
    }

    static String html(LiuYaoCore.Chart chart, LiuYaoAux.Analysis a, String question, String hostName, String hostGender) {
        return html(chart, a, question, hostName, hostGender, "");
    }

    static String html(LiuYaoCore.Chart chart, LiuYaoAux.Analysis a, String question,
                       String hostName, String hostGender, String comment) {
        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html>\n<html lang=\"zh-CN\">\n<head>\n<meta charset=\"utf-8\">\n");
        sb.append("<title>六爻排盘 · ").append(chart.ben.name).append("</title>\n");
        sb.append("<style>\n");
        sb.append("body{margin:0;padding:40px 24px;background:linear-gradient(135deg,#fbf7ee,#ebdfcb);");
        sb.append("font-family:'Microsoft YaHei UI','PingFang SC',sans-serif;color:#2a251f;}\n");
        sb.append(".card{max-width:960px;margin:0 auto;background:#fffdf8;border:1px solid #dfd1bb;");
        sb.append("border-radius:18px;padding:34px 40px;box-shadow:0 18px 40px rgba(80,55,25,.12);}\n");
        sb.append("h1{font-size:34px;margin:0 0 6px;letter-spacing:2px;}\n");
        sb.append(".sub{color:#807463;font-size:13px;letter-spacing:1px;margin-bottom:22px;}\n");
        sb.append(".meta{display:grid;grid-template-columns:repeat(auto-fit,minmax(210px,1fr));gap:10px 26px;");
        sb.append("border-top:1px solid #eee3d2;border-bottom:1px solid #eee3d2;padding:14px 0;margin-bottom:22px;font-size:14px;}\n");
        sb.append(".meta b{color:#807463;font-weight:400;margin-right:8px;}\n");
        sb.append("table{width:100%;border-collapse:collapse;font-size:14px;}\n");
        sb.append("th{text-align:left;color:#a99b87;font-weight:400;font-size:12px;letter-spacing:2px;");
        sb.append("border-bottom:1px solid #dfd1bb;padding:6px 8px;}\n");
        sb.append("td{padding:9px 8px;border-bottom:1px solid #f0e8da;vertical-align:top;}\n");
        sb.append(".mov{color:#b23a2f;font-weight:600;}\n");
        sb.append(".yt{color:#b23a2f;}\n");
        sb.append(".ss{color:#a88246;}\n");
        sb.append(".fu{color:#8b7a62;}\n");
        sb.append(".bian{color:#8d2b24;}\n");
        sb.append(".bad{color:#c0392b;}\n");
        sb.append("h2{font-size:16px;letter-spacing:3px;color:#b23a2f;margin:30px 0 12px;font-weight:400;}\n");
        sb.append(".line{margin:0 0 14px;padding-left:14px;border-left:2px solid #f0e2cd;}\n");
        sb.append(".line h3{margin:0 0 6px;font-size:14px;font-weight:600;letter-spacing:1px;}\n");
        sb.append(".line ul{margin:0;padding-left:18px;color:#5c5346;font-size:13px;line-height:1.9;}\n");
        sb.append(".foot{margin-top:26px;color:#a99b87;font-size:12px;text-align:right;}\n");
        sb.append("</style>\n</head>\n<body>\n<div class=\"card\">\n");
        sb.append("<h1>").append(chart.ben.name).append("</h1>\n");
        sb.append("<div class=\"sub\">").append(chart.ben.palaceName()).append("宫 · ")
                .append(chart.ben.palaceElementName()).append(" · ").append(chart.ben.sequenceLabel())
                .append("卦 · ").append(a.guaTi).append("</div>\n");
        sb.append("<div class=\"meta\">\n");
        String host = hostLine(hostName, hostGender);
        if (!host.isEmpty()) {
            meta(sb, "卦主", host);
        }
        if (question != null && !question.isBlank()) {
            meta(sb, "占问", question.trim());
        }
        meta(sb, "时间", chart.time.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                + " " + LiuYaoCore.weekday(chart.time));
        meta(sb, "四柱", chart.pillars.year.text() + "年 " + chart.pillars.month.text() + "月 "
                + chart.pillars.day.text() + "日 " + chart.pillars.hour.text() + "时");
        meta(sb, "旬空", chart.xunKong);
        meta(sb, "动爻", movingText(chart));
        meta(sb, "世应", "世" + LiuYaoAux.Li(chart.ben.shi) + " 应" + LiuYaoAux.Li(chart.ben.ying) + " · " + a.shiYing);
        if (chart.hasMoving) {
            meta(sb, "变卦", chart.bian.name);
        }
        meta(sb, "用神", a.yongText);
        if (!a.yongDetail.isEmpty()) {
            meta(sb, "定位", a.yongDetail);
        }
        meta(sb, "编码", code(chart, a));
        meta(sb, "保存", saveTime());
        sb.append("</div>\n");
        sb.append("<h2>六 爻</h2>\n<table>\n<tr><th>爻位</th><th>六神</th><th>六亲</th><th>纳甲</th>");
        sb.append("<th>阴阳</th><th>断卦</th></tr>\n");
        for (int i = 5; i >= 0; i--) {
            LiuYaoCore.Row r = chart.rows.get(i);
            String pos = LiuYaoAux.Li(i + 1) + (i + 1 == chart.ben.shi ? "·世" : (i + 1 == chart.ben.ying ? "·应" : ""));
            sb.append("<tr><td>").append(pos).append("</td><td>").append(r.shen).append("</td><td>")
                    .append(r.relation).append("</td><td>").append(r.naJia.textWithElement()).append("</td><td>")
                    .append(r.yang ? (r.moving ? "<span class=\"mov\">○</span>" : "阳")
                            : (r.moving ? "<span class=\"mov\">×</span>" : "阴"))
                    .append("</td><td>");
            for (LiuYaoAux.Note note : a.rows[i].line) {
                sb.append("<span class=\"").append(kindClass(note.kind)).append("\">").append(note.text)
                        .append("</span> ");
            }
            sb.append("</td></tr>\n");
        }
        sb.append("</table>\n");
        sb.append("<h2>逐 爻 详 断</h2>\n");
        for (int i = 5; i >= 0; i--) {
            sb.append("<div class=\"line\"><h3>").append(a.rows[i].detail.isEmpty() ? ""
                    : a.rows[i].detail.get(0)).append("</h3><ul>\n");
            for (int k = 1; k < a.rows[i].detail.size(); k++) {
                sb.append("<li>").append(a.rows[i].detail.get(k)).append("</li>\n");
            }
            sb.append("</ul></div>\n");
        }
        sb.append("<h2>卦 级 提 示</h2>\n<ul>\n");
        for (String note : a.chartNotes) {
            sb.append("<li>").append(note).append("</li>\n");
        }
        sb.append("</ul>\n");
        if (comment != null && !comment.isBlank()) {
            sb.append("<h2>解 评</h2>\n<pre style=\"white-space:pre-wrap;font-family:inherit;font-size:14px;\">")
                    .append(comment.trim()).append("</pre>\n");
        }
        sb.append("<div class=\"foot\">由「六爻排盘」导出 · ")
                .append(chart.time.toString()).append("</div>\n</div>\n<pre style=\"display:none\">")
                .append(recordBlock(chart, a, question, hostName, hostGender, comment))
                .append("</pre>\n</body>\n</html>\n");
        return sb.toString();
    }

    private static void meta(StringBuilder sb, String key, String value) {
        sb.append("<div><b>").append(key).append("</b>").append(value).append("</div>\n");
    }

    private static String kindClass(int kind) {
        switch (kind) {
            case LiuYaoAux.K_YONG:
                return "yt";

            case LiuYaoAux.K_FU:
                return "fu";
            case LiuYaoAux.K_BIAN:
                return "bian";
            case LiuYaoAux.K_BAD:
                return "bad";
            default:
                return "";
        }
    }

    /** 历史记录批量导出（Markdown）：人类可读列表 + 每条的隐藏「记录块」（导入保留全部信息）。 */
    static String markdownAll(List<LiuYaoHistory.Entry> entries) {
        StringBuilder sb = new StringBuilder();
        sb.append("# 六爻排盘 · 历史记录\n\n");
        sb.append("共 ").append(entries.size()).append(" 盘。\n\n");
        for (LiuYaoHistory.Entry e : entries) {
            sb.append("- ").append(e.datetime).append("　").append(e.gua);
            if (e.bian != null && !e.bian.isEmpty()) {
                sb.append(" → ").append(e.bian);
            }
            if (e.moving != null && !e.moving.isEmpty()) {
                sb.append("　动：").append(e.moving);
            }
            sb.append('\n');
        }
        if (!entries.isEmpty()) {
            sb.append("\n<!-- 下面为导入用记录块（含卦主/问题/解评/用神/档案字段，重导入时需要） -->\n\n");
            for (LiuYaoHistory.Entry e : entries) {
                sb.append("```\n").append(historyRecordBlock(e)).append("```\n\n");
            }
        }
        return sb.toString();
    }

    /** 单条历史 → 导入用记录块。 */
    private static String historyRecordBlock(LiuYaoHistory.Entry e) {
        String time = nz(e.datetime);
        String code = nz(e.code);
        if (code.length() == 4 && e.yong != null && !e.yong.isEmpty()) {
            code = code + nz(e.yong);
        }
        if (!code.matches("\\d{4}[a-f]?")) {
            try {
                if (e.values != null && e.values.length == 6) {
                    code = LiuYaoCore.chartCode(LiuYaoCore.chart(e.time(), e.values))
                            + (e.yong == null ? "" : nz(e.yong));
                }
            } catch (Exception ignored) { }
        }
        String name = nz(e.name);
        String gender = nz(e.gender);
        String q = nz(e.question);
        String cm = nz(e.comment);
        StringBuilder sb = new StringBuilder();
        sb.append("【记录】\n");
        sb.append("时间=").append(time).append('\n');
        sb.append("编码=").append(code).append('\n');
        sb.append("卦主=").append(name).append('\n');
        sb.append("性别=").append(gender).append('\n');
        sb.append("占问=").append(q).append('\n');
        sb.append("解评=").append(cm).append('\n');
        sb.append("是否代占=").append(e.daiZhan ? "是" : "不是").append('\n');
        sb.append("大类=").append(nz(e.category)).append('\n');
        sb.append("卦师=").append(nz(e.guaShi)).append('\n');
        sb.append("卦金=").append(nz(e.fee)).append('\n');
        sb.append("联系方式=").append(nz(e.contact)).append('\n');
        sb.append("其他补充=").append(nz(e.extra)).append('\n');
        sb.append("是否应验=").append(nz(e.verified)).append('\n');
        sb.append("校验=").append(checksum(time, code, name, gender, q, cm)).append('\n');
        return sb.toString();
    }
}
