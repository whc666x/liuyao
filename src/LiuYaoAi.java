import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 接入 AI 的准备：
 *  - json(...): 整盘结构化数据（机器可读，便于任何 AI/服务端消费）
 *  - prompt(...): 可直接发给大模型的提示词（盘面摘要 + 输出要求）
 *  - trainingJsonl(...): 历史记录导出的训练语料（JSON Lines），供后续微调/评估
 */
public final class LiuYaoAi {
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private LiuYaoAi() {
    }

    private static String esc(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\':
                    sb.append("\\\\");
                    break;
                case '"':
                    sb.append("\\\"");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.toString();
    }

    private static String s(String v) {
        return "\"" + esc(v) + "\"";
    }

    /** 整盘 JSON 数据。 */
    public static String json(LiuYaoCore.Chart chart, LiuYaoAux.Analysis analysis, String question,
                              String name, String gender, String comment, int yongPos, boolean yongFu) {
        StringBuilder sb = new StringBuilder();
        sb.append("{");
        sb.append("\"app\":\"六爻排盘\",");
        sb.append("\"version\":").append(s(LiuYaoApp.VERSION)).append(',');
        sb.append("\"time\":").append(s(chart.time.format(DT))).append(',');
        sb.append("\"pillars\":{");
        sb.append("\"year\":").append(s(chart.pillars.year.text())).append(',');
        sb.append("\"month\":").append(s(chart.pillars.month.text())).append(',');
        sb.append("\"day\":").append(s(chart.pillars.day.text())).append(',');
        sb.append("\"hour\":").append(s(chart.pillars.hour.text())).append('}').append(',');
        sb.append("\"xunKong\":").append(s(chart.xunKong)).append(',');
        sb.append("\"question\":").append(s(question)).append(',');
        sb.append("\"host\":{\"name\":").append(s(name)).append(",\"gender\":").append(s(gender)).append("},");
        sb.append("\"ben\":{").append("\"name\":").append(s(chart.ben.name))
                .append(",\"palace\":").append(s(chart.ben.palaceName()))
                .append(",\"element\":").append(s(LiuYaoCore.WUXING[chart.ben.element]))
                .append(",\"shi\":").append(chart.ben.shi).append(",\"ying\":").append(chart.ben.ying).append('}').append(',');
        sb.append("\"bian\":").append(chart.hasMoving
                ? "{\"name\":" + s(chart.bian.name) + ",\"element\":" + s(LiuYaoCore.WUXING[chart.bian.element]) + "}"
                : "null").append(',');
        sb.append("\"code\":").append(s(LiuYaoCore.chartCode(chart) + LiuYaoCore.yongCode(yongPos))).append(',');
        sb.append("\"yong\":{\"position\":").append(yongPos).append(",\"fu\":").append(yongFu)
                .append(",\"text\":").append(s(analysis.yongText)).append("},");
        sb.append("\"analysis\":{");
        sb.append("\"guaTi\":").append(s(analysis.guaTi)).append(',');
        sb.append("\"shiYing\":").append(s(analysis.shiYing)).append(',');
        sb.append("\"chartNotes\":[");
        for (int i = 0; i < analysis.chartNotes.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(s(analysis.chartNotes.get(i)));
        }
        sb.append("]},");
        sb.append("\"rows\":[");
        for (int i = 0; i < chart.rows.size(); i++) {
            LiuYaoCore.Row r = chart.rows.get(i);
            LiuYaoAux.RowNote n = analysis.rows[i];
            if (i > 0) {
                sb.append(',');
            }
            sb.append('{');
            sb.append("\"position\":").append(r.position).append(',');
            sb.append("\"shen\":").append(s(r.shen)).append(',');
            sb.append("\"relation\":").append(s(r.relation)).append(',');
            sb.append("\"najia\":").append(s(r.naJia.textWithElement())).append(',');
            sb.append("\"element\":").append(s(LiuYaoCore.WUXING[r.naJia.element])).append(',');
            sb.append("\"yang\":").append(r.yang).append(',');
            sb.append("\"moving\":").append(r.moving).append(',');
            sb.append("\"shi\":").append(r.position == chart.ben.shi).append(',');
            sb.append("\"ying\":").append(r.position == chart.ben.ying).append(',');
            sb.append("\"kong\":").append(r.kong).append(',');
            sb.append("\"tomb\":").append(r.tombDay || r.tombMonth).append(',');
            sb.append("\"wangShuai\":").append(s(n.wangShuai)).append(',');
            sb.append("\"relTag\":").append(s(n.relTag)).append(',');
            sb.append("\"notes\":[");
            for (int k = 0; k < n.line.size(); k++) {
                if (k > 0) {
                    sb.append(',');
                }
                sb.append(s(n.line.get(k).text));
            }
            sb.append("],");
            sb.append("\"shenSha\":[");
            for (int k = 0; k < n.shenSha.size(); k++) {
                if (k > 0) {
                    sb.append(',');
                }
                sb.append(s(n.shenSha.get(k)));
            }
            sb.append("],");
            if (!r.fuShen.isEmpty()) {
                LiuYaoCore.FuShen fu = r.fuShen.get(0);
                sb.append("\"fu\":{\"relation\":").append(s(fu.relation))
                        .append(",\"najia\":").append(s(fu.naJia + fu.elementName))
                        .append(",\"position\":").append(fu.position).append("},");
            } else {
                sb.append("\"fu\":null,");
            }
            if (r.moving) {
                sb.append("\"bian\":{\"relation\":").append(s(r.bianRelation))
                        .append(",\"najia\":").append(s(r.bianNaJia.textWithElement())).append("}");
            } else {
                sb.append("\"bian\":null");
            }
            sb.append('}');
        }
        sb.append("],");
        sb.append("\"comment\":").append(s(comment)).append(',');
        sb.append("\"detail\":[");
        for (int i = 0; i < 6; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append('[');
            for (int k = 0; k < analysis.rows[i].detail.size(); k++) {
                if (k > 0) {
                    sb.append(',');
                }
                sb.append(s(analysis.rows[i].detail.get(k)));
            }
            sb.append(']');
        }
        sb.append("]}");
        return sb.toString();
    }

    /** 可直接发给 AI 的提示词。 */
    public static String prompt(LiuYaoCore.Chart chart, LiuYaoAux.Analysis analysis, String question,
                                String name, String gender, String comment, int yongPos, boolean yongFu) {
        StringBuilder sb = new StringBuilder();
        sb.append("你是一位精通传统纳甲六爻的断卦师。下面是一盘六爻卦，请按传统方法分析：\n");
        sb.append("1) 先定卦体、世应、用神（及其原神/忌神/仇神）；\n");
        sb.append("2) 结合月建、日辰、旬空、月破、日冲、入墓、动变、合冲刑害判断旺衰与生克；\n");
        sb.append("3) 给出明确结论（吉凶/趋势/应期参考），并说明依据；\n");
        sb.append("4) 若信息不足请指出需要补充的条件，不要编造。\n\n");
        sb.append("【起卦信息】\n");
        sb.append("时间：").append(chart.time.format(DT)).append('\n');
        sb.append("四柱：").append(chart.pillars.year.text()).append(' ')
                .append(chart.pillars.month.text()).append(' ')
                .append(chart.pillars.day.text()).append(' ')
                .append(chart.pillars.hour.text()).append("　旬空：").append(chart.xunKong).append('\n');
        sb.append("卦主：").append(name == null || name.isEmpty() ? "未填" : name)
                .append(" · ").append(gender == null || gender.isEmpty() ? "未填" : gender).append('\n');
        sb.append("占问：").append(question == null || question.isEmpty() ? "未填" : question).append('\n');
        sb.append("本卦：").append(chart.ben.name).append("（").append(chart.ben.palaceName()).append("宫）");
        if (chart.hasMoving) {
            sb.append("　变卦：").append(chart.bian.name);
        }
        sb.append("　卦象编码：").append(LiuYaoCore.chartCode(chart) + LiuYaoCore.yongCode(yongPos)).append('\n');
        sb.append("用神：").append(analysis.yongText == null || analysis.yongText.isEmpty() ? "未定" : analysis.yongText).append('\n');
        sb.append("卦体：").append(analysis.guaTi).append("；").append(analysis.shiYing).append('\n');
        if (!analysis.chartNotes.isEmpty()) {
            sb.append("卦级提示：").append(String.join("；", analysis.chartNotes)).append('\n');
        }
        sb.append("\n【六爻】（自上而下：上爻→初爻）\n");
        for (int i = 5; i >= 0; i--) {
            LiuYaoCore.Row r = chart.rows.get(i);
            LiuYaoAux.RowNote n = analysis.rows[i];
            sb.append(LiuYaoAux.Li(i + 1)).append("爻　").append(r.shen).append('　')
                    .append(r.relation).append(' ').append(r.naJia.textWithElement()).append('　')
                    .append(r.yang ? "阳" : "阴").append(r.moving ? " 动" : " 静");
            if (r.position == chart.ben.shi) {
                sb.append("　世");
            } else if (r.position == chart.ben.ying) {
                sb.append("　应");
            }
            sb.append("　").append(n.wangShuai);
            if (n.relTag != null && !n.relTag.isEmpty()) {
                sb.append("　").append(n.relTag);
            }
            if (r.moving) {
                sb.append("　动→").append(r.bianRelation).append(' ').append(r.bianNaJia.textWithElement());
            }
            if (!r.fuShen.isEmpty()) {
                LiuYaoCore.FuShen fu = r.fuShen.get(0);
                sb.append("　伏：").append(fu.relation).append(' ').append(fu.naJia).append(fu.elementName);
            }
            sb.append('\n');
            sb.append("　　注解：");
            for (int k = 0; k < n.line.size(); k++) {
                if (k > 0) {
                    sb.append("　");
                }
                sb.append(n.line.get(k).text);
            }
            sb.append('\n');
        }
        sb.append("\n【逐爻详解（可选参考）】\n");
        for (int i = 0; i < 6; i++) {
            sb.append(LiuYaoAux.Li(i + 1)).append("爻：")
                    .append(String.join("；", analysis.rows[i].detail)).append('\n');
        }
        if (comment != null && !comment.isEmpty()) {
            sb.append("\n【卦主自评/解评】\n").append(comment).append('\n');
        }
        sb.append("\n请用中文回答，分点清晰。");
        return sb.toString();
    }

    /** 一条历史记录 → 训练语料 JSON 行（含卦象、问题、解评）。 */
    public static String trainingLine(LiuYaoHistory.Entry e, String user) {
        StringBuilder sb = new StringBuilder();
        sb.append('{');
        sb.append("\"user\":").append(s(user)).append(',');
        sb.append("\"time\":").append(s(e.datetime)).append(',');
        sb.append("\"code\":").append(s(e.code + (e.yong == null ? "" : e.yong))).append(',');
        sb.append("\"name\":").append(s(e.name)).append(',');
        sb.append("\"gender\":").append(s(e.gender)).append(',');
        sb.append("\"question\":").append(s(e.question)).append(',');
        sb.append("\"gua\":").append(s(e.gua)).append(',');
        sb.append("\"bian\":").append(s(e.bian)).append(',');
        sb.append("\"moving\":").append(s(e.moving)).append(',');
        sb.append("\"values\":[");
        if (e.values != null) {
            for (int i = 0; i < e.values.length; i++) {
                if (i > 0) {
                    sb.append(',');
                }
                sb.append(e.values[i]);
            }
        }
        sb.append("],");
        sb.append("\"comment\":").append(s(e.comment == null ? "" : e.comment));
        sb.append('}');
        return sb.toString();
    }

    /** 历史记录 → JSON Lines（每行一条）。 */
    public static String trainingJsonl(List<LiuYaoHistory.Entry> entries, String user) {
        StringBuilder sb = new StringBuilder();
        for (LiuYaoHistory.Entry e : entries) {
            sb.append(trainingLine(e, user)).append('\n');
        }
        return sb.toString();
    }
}
