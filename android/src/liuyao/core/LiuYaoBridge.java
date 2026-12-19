package liuyao.core;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Android（或任何非默认包）用的桥接层：
 * 排盘内核在默认包且成员包可见，这里把结果转成纯字符串，供界面直接渲染。
 */
public final class LiuYaoBridge {

    private LiuYaoBridge() {
    }

    /** 单爻信息（全部是给界面直接显示用的字符串）。 */
    public static final class RowInfo {
        public String shen = "";
        public String relation = "";
        public String naJia = "";
        public String sub = "";
        public String detail = "";
        public String shi = "";
        public boolean yang;
        public boolean moving;
        public boolean yong;
    }

    /** 一盘的全部展示数据。 */
    public static final class ChartInfo {
        public String header = "";
        public String footer = "";
        public String plain = "";
        public String movingText = "";
        public RowInfo[] rows = new RowInfo[6];
        public int yongPos;
        public boolean valid;
    }

    /** 摇一爻 / 摇六爻。 */
    public static int tossOne() {
        java.util.Random random = new java.util.Random();
        int n = 0;
        for (int i = 0; i < 3; ++i) {
            if (random.nextBoolean()) {
                ++n;
            }
        }
        return 6 + n;
    }

    public static int[] tossAll() {
        int[] nArray = new int[6];
        for (int i = 0; i < 6; ++i) {
            nArray[i] = LiuYaoBridge.tossOne();
        }
        return nArray;
    }

    /**
     * 构建一盘的展示数据。
     *
     * @param values   六爻值（初爻到上爻）
     * @param question 占问（可空）
     * @param yongPos  用神爻位（1..6，0 未定）
     * @param showFu   是否显示伏神
     * @param showNotes 是否显示断卦注解
     */
    public static ChartInfo build(LocalDateTime time, int[] values, String question, int yongPos,
                                  boolean showFu, boolean showNotes, boolean showKong, boolean showTomb) {
        ChartInfo info = new ChartInfo();
        LiuYaoCore.Chart chart = LiuYaoCore.chart(time, values);
        LiuYaoAux.Analysis analysis = new LiuYaoAux.Analysis(chart, yongPos);
        info.yongPos = yongPos;
        info.valid = true;
        info.movingText = chart.hasMoving ? chart.movingText() : "无";

        info.header = chart.ben.name + "　" + chart.ben.palaceName() + "宫 · "
                + chart.ben.palaceElementName() + " · " + chart.ben.sequenceLabel() + "卦"
                + (chart.hasMoving ? ("  →  " + chart.bian.name) : "");

        for (int i = 0; i < 6; ++i) {
            int pos = i + 1;
            LiuYaoCore.Row row = chart.rows.get(i);
            LiuYaoAux.RowNote note = analysis.rows[i];
            RowInfo ri = new RowInfo();
            ri.shen = row.shen;
            ri.relation = row.relation;
            ri.naJia = row.naJia.stem + row.naJia.branch + LiuYaoCore.WUXING[row.naJia.element];
            ri.yang = row.yang;
            ri.moving = row.moving;
            ri.yong = yongPos == pos;
            if (pos == chart.ben.shi) {
                ri.shi = "世";
            } else if (pos == chart.ben.ying) {
                ri.shi = "应";
            }

            StringBuilder sub = new StringBuilder();
            if (showKong && row.kong) {
                sub.append("空　");
            }
            if (showTomb && (row.tombDay || row.tombMonth)) {
                sub.append("入墓　");
            }
            if (showFu && !row.fuShen.isEmpty()) {
                LiuYaoCore.FuShen fu = row.fuShen.get(0);
                sub.append("伏 ").append(fu.relation).append(fu.naJia).append(fu.elementName).append("　");
            }
            if (showNotes) {
                List<String> parts = new ArrayList<String>();
                for (LiuYaoAux.Note n : note.line) {
                    parts.add(n.text);
                }
                for (int k = 0; k < parts.size(); ++k) {
                    if (k > 0) {
                        sub.append(" · ");
                    }
                    sub.append(parts.get(k));
                }
            }
            if (row.moving) {
                sub.append("　→ ").append(row.bianRelation).append(row.bianNaJia.stem).append(row.bianNaJia.branch);
            }
            ri.sub = sub.toString();

            StringBuilder detail = new StringBuilder();
            for (String s : note.detail) {
                detail.append(s).append('\n');
            }
            ri.detail = detail.toString();
            info.rows[i] = ri;
        }

        StringBuilder foot = new StringBuilder();
        foot.append("四柱 ").append(chart.pillars.year.text()).append(' ')
                .append(chart.pillars.month.text()).append(' ')
                .append(chart.pillars.day.text()).append(' ')
                .append(chart.pillars.hour.text());
        foot.append("　旬空 ").append(chart.xunKong);
        foot.append("　动爻 ").append(info.movingText);
        foot.append('\n').append(analysis.guaTi).append(" · ").append(analysis.shiYing);
        if (yongPos >= 1) {
            foot.append('\n').append("用神 ").append(analysis.yongText);
            foot.append('\n').append(analysis.yongDetail);
        } else {
            foot.append('\n').append("用神未定 · 点任一爻行可指定");
        }
        info.footer = foot.toString();

        info.plain = LiuYaoText.plain(chart, analysis, question);
        return info;
    }

    /** 记录到历史（失败静默）。 */
    public static void record(LocalDateTime time, int[] values) {
        try {
            LiuYaoHistory.record(LiuYaoCore.chart(time, values), null);
        } catch (RuntimeException ignored) {
        }
    }

    /** 爻位中文名。 */
    public static String positionName(int pos) {
        return LiuYaoAux.Li(pos);
    }
}
