import java.util.ArrayList;
import java.util.List;

/**
 * 断卦辅助层：在不改动原排盘内核的前提下，补充
 *   六合 / 六冲 / 三合 / 三刑 / 六害、旺相休囚死、
 *   用神 / 原神 / 忌神 / 仇神、动变关系（化进退化、回头生克、化空化墓）、
 *   伏神飞神关系、世应关系、卦体（六冲卦 / 六合卦）。
 */
final class LiuYaoAux {

    private LiuYaoAux() {
    }

    // 注解片段类型，界面按类型上色
    static final int K_PLAIN = 0;
    static final int K_YONG = 1;
    static final int K_BIAN = 3;
    static final int K_FU = 4;
    static final int K_BAD = 5;

    static final String[] YONG_NAMES = {"父母", "兄弟", "子孙", "妻财", "官鬼"};

    /** 界面选项：日月害（默认关）、伏反吟（默认开）、月墓成立（默认开）。 */
    static boolean showRiYueHai = false;
    static boolean showFuFanYin = true;
    static boolean tombMonthOn = true;
    static boolean showSanHe = true;

    // ---------------------------------------------------------------- 基础

    static int mod(int a, int b) {
        return LiuYaoCore.mod(a, b);
    }

    /** 六亲 → 五行（以本卦宫五行为「我」）。 */
    static int elemOfRelation(int palace, int rel) {
        switch (rel) {
            case 0:
                return mod(palace + 4, 5); // 父母：生我者
            case 1:
                return palace;             // 兄弟：同我者
            case 2:
                return mod(palace + 1, 5); // 子孙：我生者
            case 3:
                return mod(palace + 2, 5); // 妻财：我克者
            default:
                return mod(palace + 3, 5); // 官鬼：克我者
        }
    }

    /** 五行 → 六亲下标。 */
    static int relationOfElem(int palace, int elem) {
        for (int r = 0; r < 5; r++) {
            if (elemOfRelation(palace, r) == elem) {
                return r;
            }
        }
        return 1;
    }

    static int relationIndex(String relation) {
        for (int i = 0; i < YONG_NAMES.length; i++) {
            if (YONG_NAMES[i].equals(relation)) {
                return i;
            }
        }
        return 1;
    }

    static String zhi(int branch) {
        return LiuYaoCore.ZHI[mod(branch, 12)];
    }

    // ---------------------------------------------------------------- 地支关系

    /** 六合：子丑 寅亥 卯戌 辰酉 巳申 午未。 */
    static boolean liuHe(int a, int b) {
        return mod(a, 12) != mod(b, 12) && mod(mod(a, 12) + mod(b, 12), 12) == 1;
    }

    /** 六冲：相隔六位。 */
    static boolean liuChong(int a, int b) {
        return mod(mod(a, 12) - mod(b, 12), 12) == 6;
    }

    private static final int[][] LIU_HAI = {{0, 7}, {1, 6}, {2, 5}, {3, 4}, {8, 11}, {9, 10}};

    /** 六害：子未 丑午 寅巳 卯辰 申亥 酉戌。 */
    static boolean liuHai(int a, int b) {
        int x = mod(a, 12);
        int y = mod(b, 12);
        if (x == y) {
            return false;
        }
        for (int[] pair : LIU_HAI) {
            if ((pair[0] == x && pair[1] == y) || (pair[0] == y && pair[1] == x)) {
                return true;
            }
        }
        return false;
    }

    /** 三合局：返回 0 水(申子辰) 1 木(亥卯未) 2 火(寅午戌) 3 金(巳酉丑)，-1 无。 */
    static int sanHeGroup(int branch) {
        switch (mod(branch, 12)) {
            case 8, 0, 4:
                return 0;
            case 11, 3, 7:
                return 1;
            case 2, 6, 10:
                return 2;
            case 5, 9, 1:
                return 3;
            default:
                return -1;
        }
    }

    static final String[] SAN_HE_NAME = {"申子辰", "亥卯未", "寅午戌", "巳酉丑"};
    static final int[] SAN_HE_ELEM = {4, 0, 1, 3}; // 水 木 火 金

    /** 三合：三点同组即合（此处用于「爻 + 日月」凑局判断）。 */
    static boolean sanHe(int a, int b) {
        return sanHeGroup(a) >= 0 && sanHeGroup(a) == sanHeGroup(b);
    }

    /** 相刑：返回「寅巳申」「丑戌未」「子卯」「自刑」，空串表示不刑。 */
    static String xingLabel(int a, int b) {
        int x = mod(a, 12);
        int y = mod(b, 12);
        if (x == y) {
            return (x == 4 || x == 6 || x == 9 || x == 11) ? "自刑" : "";
        }
        if (inGroup(x, 2, 5, 8) && inGroup(y, 2, 5, 8)) {
            return "寅巳申刑";
        }
        if (inGroup(x, 1, 10, 7) && inGroup(y, 1, 10, 7)) {
            return "丑戌未刑";
        }
        if (inGroup(x, 0, 3) && inGroup(y, 0, 3)) {
            return "子卯刑";
        }
        return "";
    }

    private static boolean inGroup(int v, int... set) {
        for (int s : set) {
            if (s == v) {
                return true;
            }
        }
        return false;
    }

    /** 两个地支的关系串，如「六合」「相冲」「相害」，无关系返回空串。 */
    static String pairRelation(int a, int b) {
        if (liuChong(a, b)) {
            return "相冲";
        }
        if (liuHe(a, b)) {
            return "六合";
        }
        if (liuHai(a, b)) {
            return "相害";
        }
        String x = xingLabel(a, b);
        if (!x.isEmpty()) {
            return x;
        }
        return "";
    }

    // ---------------------------------------------------------------- 旺衰

    /** 旺相休囚死（以月建五行为准）。 */
    static String wangShuai(int monthElem, int elem) {
        if (elem == monthElem) {
            return "旺";
        }
        if (mod(monthElem + 1, 5) == elem) {
            return "相";
        }
        if (mod(elem + 1, 5) == monthElem) {
            return "休";
        }
        if (mod(elem + 2, 5) == monthElem) {
            return "囚";
        }
        return "死";
    }

    /** 日月对应：同支=临月/临日；同五行=比和；泄不标；其余生/克/耗。 */
    static String relationWordFor(String prefix, int otherBranch, int otherElem, int branch, int elem) {
        if (mod(otherBranch, 12) == mod(branch, 12)) {
            return "临" + prefix;
        }
        if (otherElem == elem) {
            return prefix + "比和";
        }
        if (mod(otherElem + 1, 5) == elem) {
            return prefix + "生";
        }
        if (mod(otherElem + 2, 5) == elem) {
            return prefix + "克";
        }
        if (mod(elem + 1, 5) == otherElem) {
            return "";
        }
        return prefix + "耗";
    }

    /** 五行生克：prefix+比和/生/克/泄/耗（例如 月生、日克）。 */
    static String relationWord(String prefix, int otherElem, int elem) {
        if (otherElem == elem) {
            return prefix + "比和";
        }
        if (mod(otherElem + 1, 5) == elem) {
            return prefix + "生";
        }
        if (mod(otherElem + 2, 5) == elem) {
            return prefix + "克";
        }
        if (mod(elem + 1, 5) == otherElem) {
            return prefix + "泄";
        }
        return prefix + "耗";
    }

    /** 卦变反吟：乾↔巽、坎↔离、震↔兑、艮↔坤。 */
    static boolean fanTrigram(int a, int b) {
        return (a == 7 && b == 6) || (a == 6 && b == 7)
                || (a == 2 && b == 5) || (a == 5 && b == 2)
                || (a == 1 && b == 3) || (a == 3 && b == 1)
                || (a == 4 && b == 0) || (a == 0 && b == 4);
    }

    /** 卦变伏吟：乾↔震（纳甲地支全同）。 */
    static boolean fuTrigram(int a, int b) {
        return (a == 7 && b == 1) || (a == 1 && b == 7);
    }

    /** 日辰对该五行的作用：日生 / 日克 / 日泄 / 日耗。 */
    static String dayAction(int dayElem, int elem) {
        if (dayElem == elem) {
            return "比和";
        }
        if (mod(dayElem + 1, 5) == elem) {
            return "日生";
        }
        if (mod(dayElem + 2, 5) == elem) {
            return "日克";
        }
        if (mod(elem + 1, 5) == dayElem) {
            return "日泄";
        }
        return "日耗";
    }

    // ---------------------------------------------------------------- 神煞

    /** 以日干、日支取常用神煞，返回该地支所带神煞。 */
    static List<String> shenSha(int dayStem, int dayBranch, int branch) {
        List<String> out = new ArrayList<>();
        int b = mod(branch, 12);
        int g = sanHeGroup(dayBranch);
        if (guiRen(dayStem, b)) {
            out.add("贵人");
        }
        if (wenChang(dayStem) == b) {
            out.add("文昌");
        }
        if (yangRen(dayStem) == b) {
            out.add("羊刃");
        }
        if (g >= 0) {
            int[] yiMa = {2, 5, 8, 11};
            int[] taoHua = {9, 0, 3, 6};
            int[] huaGai = {4, 7, 10, 1};
            int[] jiangXing = {0, 3, 6, 9};
            int[] jieSha = {5, 8, 11, 2};
            if (yiMa[g] == b) {
                out.add("驿马");
            }
            if (taoHua[g] == b) {
                out.add("桃花");
            }
            if (huaGai[g] == b) {
                out.add("华盖");
            }
            if (jiangXing[g] == b) {
                out.add("将星");
            }
            if (jieSha[g] == b) {
                out.add("劫煞");
            }
        }
        return out;
    }

    private static boolean guiRen(int stem, int branch) {
        switch (mod(stem, 10)) {
            case 0, 4, 6:
                return branch == 1 || branch == 7;
            case 1, 5:
                return branch == 0 || branch == 8;
            case 2, 3:
                return branch == 11 || branch == 9;
            case 7:
                return branch == 6 || branch == 2;
            default:
                return branch == 3 || branch == 5;
        }
    }

    private static int wenChang(int stem) {
        int[] t = {5, 6, 8, 9, 8, 9, 11, 0, 2, 3};
        return t[mod(stem, 10)];
    }

    private static int yangRen(int stem) {
        int[] t = {3, 2, 6, 5, 6, 5, 9, 8, 0, 11};
        return t[mod(stem, 10)];
    }

    // ---------------------------------------------------------------- 变爻关系

    /** 进神对：寅卯、巳午、申酉、亥子、辰未、未戌、戌丑、丑辰。 */
    private static final int[][] JIN_PAIRS = {{2, 3}, {5, 6}, {8, 9}, {11, 0}, {4, 7}, {7, 10}, {10, 1}, {1, 4}};

    /** 化进神 / 化退神 / 空串（不看五行，只看地支序）。 */
    static String jinTui(int elem, int from, int to) {
        int a = mod(from, 12);
        int b = mod(to, 12);
        if (a == b) {
            return "";
        }
        for (int[] pair : JIN_PAIRS) {
            if (pair[0] == a && pair[1] == b) {
                return "化进神";
            }
            if (pair[1] == a && pair[0] == b) {
                return "化退神";
            }
        }
        return "";
    }

    // ---------------------------------------------------------------- 注解结构

    static final class Note {
        final String text;
        final int kind;

        Note(String text, int kind) {
            this.text = text;
            this.kind = kind;
        }
    }

    /** 单爻断卦注解。 */
    static final class RowNote {
        String wangShuai = "";
        String relTag = "";
        final List<Note> line = new ArrayList<>();      // 行内一行注解（已按优先级排序）
        final List<String> detail = new ArrayList<>();  // 详解弹层用（较长）
        final List<String> shenSha = new ArrayList<>(); // 本爻神煞（只在详解里展示）

        void add(String text, int kind) {
            line.add(new Note(text, kind));
        }

        void detail(String text) {
            detail.add(text);
        }
    }

    /** 整盘断卦分析。 */
    static final class Analysis {
        final LiuYaoCore.Chart chart;
        final int yongPos;     // 用神所在爻位 1..6，0 表示未定
        final int yongIndex;   // 用神六亲下标，-1 未定（由 yongPos 推出）
        final int palaceElem;
        final RowNote[] rows = new RowNote[6];
        final List<String> chartNotes = new ArrayList<>();
        String guaTi = "";
        String shiYing = "";
        String yongText = "";
        String yongDetail = "";

        boolean fuYong;     // 用神取的是伏神

        Analysis(LiuYaoCore.Chart chart, int yongPos) {
            this(chart, yongPos, false);
        }

        Analysis(LiuYaoCore.Chart chart, int yongPos, boolean fuYong) {
            this.chart = chart;
            this.fuYong = fuYong;
            this.yongPos = Math.max(0, Math.min(6, yongPos));
            this.yongIndex = this.yongPos == 0 ? -1 : relationIndex(this.yongRelation());
            this.palaceElem = chart.ben.element;
            for (int i = 0; i < 6; i++) {
                rows[i] = new RowNote();
            }
            computeGuaTi();
            computeShiYing();
            computeRows();
            computeChartNotes();
            computeYong();
        }

        LiuYaoCore.Row row(int i) {
            return chart.rows.get(i);
        }

        /** 用神六亲（伏神为用神时取伏神的）。 */
        String yongRelation() {
            LiuYaoCore.Row r = chart.rows.get(this.yongPos - 1);
            if (this.fuYong && !r.fuShen.isEmpty()) {
                return r.fuShen.get(0).relation;
            }
            return r.relation;
        }

        /** 用神五行。 */
        int yongElem() {
            LiuYaoCore.Row r = chart.rows.get(this.yongPos - 1);
            if (this.fuYong && !r.fuShen.isEmpty()) {
                return r.fuShen.get(0).element;
            }
            return r.naJia.element;
        }

        private void computeGuaTi() {
            int lower = chart.ben.lowerBits;
            int upper = chart.ben.upperBits;
            boolean chun = lower == upper;
            String name = chart.ben.name;
            // 六冲卦：八纯卦 + 天雷无妄 + 雷天大壮
            boolean chong = chun || (upper == 7 && lower == 1) || (upper == 1 && lower == 7);
            // 六合卦：天地否 地天泰 雷地豫 地雷复 泽水困 水泽节 山火贲 火山旅
            boolean he = name.equals("天地否") || name.equals("地天泰") || name.equals("雷地豫")
                    || name.equals("地雷复") || name.equals("泽水困") || name.equals("水泽节")
                    || name.equals("山火贲") || name.equals("火山旅");
            if (chong) {
                guaTi = chun ? "八纯·六冲卦" : "六冲卦";
            } else if (he) {
                guaTi = "六合卦";
            } else {
                guaTi = "卦体平稳";
            }
        }

        private void computeShiYing() {
            LiuYaoCore.Row shi = row(chart.ben.shi - 1);
            LiuYaoCore.Row ying = row(chart.ben.ying - 1);
            int e1 = shi.naJia.element;
            int e2 = ying.naJia.element;
            String rel;
            if (e1 == e2) {
                rel = "世应比和";
            } else if (mod(e1 + 1, 5) == e2) {
                rel = "世生应";
            } else if (mod(e2 + 1, 5) == e1) {
                rel = "应生世";
            } else if (mod(e1 + 2, 5) == e2) {
                rel = "世克应";
            } else {
                rel = "应克世";
            }
            String br = pairRelation(shi.naJia.branchIndex, ying.naJia.branchIndex);
            shiYing = rel + (br.isEmpty() ? "" : "·" + br);
        }

        private void computeRows() {
            int monthElem = chart.pillars.month.element();
            int dayElem = chart.pillars.day.element();
            int dayBranch = chart.pillars.day.branch;
            int monthBranch = chart.pillars.month.branch;
            int dayStem = chart.pillars.day.stem;

            int yongElem = yongIndex >= 0 ? elemOfRelation(palaceElem, yongIndex) : -1;
            int yuanElem = yongIndex >= 0 ? mod(yongElem + 4, 5) : -1;   // 生用神者
            int jiElem = yongIndex >= 0 ? mod(yongElem + 3, 5) : -1;     // 克用神者
            int chouElem = yongIndex >= 0 ? mod(jiElem + 4, 5) : -1;     // 生忌神者

            boolean innerFan = showFuFanYin && fanTrigram(chart.ben.lowerBits, chart.bian.lowerBits);
            boolean outerFan = showFuFanYin && fanTrigram(chart.ben.upperBits, chart.bian.upperBits);
            boolean innerFu = showFuFanYin && fuTrigram(chart.ben.lowerBits, chart.bian.lowerBits);
            boolean outerFu = showFuFanYin && fuTrigram(chart.ben.upperBits, chart.bian.upperBits);

            for (int i = 0; i < 6; i++) {
                LiuYaoCore.Row r = row(i);
                RowNote n = rows[i];
                int elem = r.naJia.element;
                int branch = r.naJia.branchIndex;

                n.wangShuai = wangShuai(monthElem, elem);

                // 用神体系定位：用神只认被标注的那一爻（同类六亲的其它爻不算用神）
                if (yongPos >= 1) {
                    if (i == yongPos - 1) {
                        n.relTag = "用神";
                    } else if (elem == yuanElem) {
                        n.relTag = "原神";
                    } else if (elem == jiElem) {
                        n.relTag = "忌神";
                    } else if (elem == chouElem) {
                        n.relTag = "仇神";
                    }
                }

                // 月建关系
                List<String> monthNotes = new ArrayList<>();
                if (branch == monthBranch) {
                    monthNotes.add("临月建");
                } else {
                    if (liuChong(monthBranch, branch)) {
                        monthNotes.add("月破");
                    }
                    if (liuHe(monthBranch, branch)) {
                        monthNotes.add("月合");
                    }
                    String x = xingLabel(monthBranch, branch);
                    if (!x.isEmpty() && !x.equals("自刑")) {
                        monthNotes.add("月" + (x.endsWith("刑") ? "刑" : x));
                    } else if (!x.isEmpty()) {
                        monthNotes.add("月自刑");
                    }
                    if (showRiYueHai && liuHai(monthBranch, branch)) {
                        monthNotes.add("月害");
                    }

                }

                // 日辰关系
                List<String> dayNotes = new ArrayList<>();
                if (branch == dayBranch) {
                    dayNotes.add("临日建");
                } else {
                    if (liuChong(dayBranch, branch)) {
                        if (r.dayBroken) {
                            dayNotes.add("日破");
                        } else if (r.anDong) {
                            dayNotes.add("暗动");
                        } else {
                            dayNotes.add("日冲");
                        }
                    }
                    if (liuHe(dayBranch, branch)) {
                        dayNotes.add("日合");
                    }
                    String x = xingLabel(dayBranch, branch);
                    if (!x.isEmpty() && !x.equals("自刑")) {
                        dayNotes.add("日" + (x.endsWith("刑") ? "刑" : x));
                    } else if (!x.isEmpty()) {
                        dayNotes.add("日自刑");
                    }
                    if (showRiYueHai && liuHai(dayBranch, branch)) {
                        dayNotes.add("日害");
                    }

                }
                String dayAct = dayAction(dayElem, elem);
                n.shenSha.addAll(shenSha(dayStem, dayBranch, branch));
                // 本爻旺相且与日辰六合时，不提示日克
                if ("日克".equals(dayAct) && (n.wangShuai.equals("旺") || n.wangShuai.equals("相"))
                        && liuHe(dayBranch, branch)) {
                    dayAct = "";
                }


                // 伏神 / 飞神
                String fuText = "";
                if (!r.fuShen.isEmpty()) {
                    LiuYaoCore.FuShen fu = r.fuShen.get(0);
                    String relFuFei;
                    if (fu.element == elem) {
                        relFuFei = "伏飞比和";
                    } else if (mod(elem + 1, 5) == fu.element) {
                        relFuFei = "飞生伏";
                    } else if (mod(fu.element + 1, 5) == elem) {
                        relFuFei = "伏生飞";
                    } else if (mod(elem + 2, 5) == fu.element) {
                        relFuFei = "飞克伏";
                    } else {
                        relFuFei = "伏克飞";
                    }
                    if (this.fuYong && i == this.yongPos - 1) {
                        relFuFei = "伏神为用";
                    }
                    fuText = "伏" + fu.relation + fu.naJia + fu.elementName + "·" + relFuFei;
                }

                // 动变
                String bianText = "";
                if (r.moving) {
                    int be = r.bianNaJia.element;
                    int bb = r.bianNaJia.branchIndex;
                    List<String> parts = new ArrayList<>();
                    String jt = jinTui(elem, branch, bb);
                    if (!jt.isEmpty()) {
                        parts.add(jt);
                    }
                    if (be != elem) {
                        if (mod(be + 1, 5) == elem) {
                            parts.add("化回头生");
                        } else if (mod(be + 2, 5) == elem) {
                            parts.add("化回头克");
                        } else if (mod(elem + 1, 5) == be) {
                            parts.add("化泄气");
                        } else if (mod(elem + 2, 5) == be) {
                            parts.add("化耗气");
                        }
                    }
                    if (chart.pillars.isXunKong(bb)) {
                        parts.add("化空");
                    }
                    int tb = LiuYaoCore.tombBranch(elem);
                    if (bb == tb) {
                        parts.add("化墓");
                    }
                    if (liuHe(branch, bb)) {
                        parts.add("化合");
                    }
                    if (liuChong(branch, bb)) {
                        parts.add("化冲");
                    }
                    StringBuilder sb = new StringBuilder();
                    for (String p : parts) {
                        if (sb.length() > 0) {
                            sb.append(' ');
                        }
                        sb.append(p);
                    }
                    bianText = sb.toString();
                }

                // 与其他爻的关系（详解用）
                List<String> others = new ArrayList<>();
                for (int j = 0; j < 6; j++) {
                    if (j == i) {
                        continue;
                    }
                    LiuYaoCore.Row o = row(j);
                    String rel = pairRelation(branch, o.naJia.branchIndex);
                    if (!rel.isEmpty()) {
                        others.add(rel + " " + Li(pos(j)) + "爻" + o.relation + o.naJia.text());
                    }
                }
                // 与世爻
                String toShi;
                if (i == chart.ben.shi - 1) {
                    toShi = "本爻即为世爻";
                } else {
                    LiuYaoCore.Row shi = row(chart.ben.shi - 1);
                    int se = shi.naJia.element;
                    String rel;
                    if (elem == se) {
                        rel = "与世比和";
                    } else if (mod(se + 1, 5) == elem) {
                        rel = "世生本爻";
                    } else if (mod(elem + 1, 5) == se) {
                        rel = "本爻生世";
                    } else if (mod(se + 2, 5) == elem) {
                        rel = "世克本爻";
                    } else {
                        rel = "本爻克世";
                    }
                    String br = pairRelation(branch, shi.naJia.branchIndex);
                    toShi = rel + (br.isEmpty() ? "" : "·" + br);
                }

                // ---- 行内注解（优先级排序，控制长度）----
                if (!n.relTag.isEmpty()) {
                    n.add(n.relTag, K_YONG);
                }
                n.add(n.wangShuai, K_PLAIN);
                for (String m : monthNotes) {
                    n.add(m, m.equals("月破") ? K_BAD : K_PLAIN);
                }
                for (String d : dayNotes) {
                    n.add(d, d.equals("日破") ? K_BAD : K_PLAIN);
                }
                if (!dayAct.isEmpty()) {
                    n.add(dayAct, K_PLAIN);
                }

                if (!fuText.isEmpty()) {
                    n.add(fuText, K_FU);
                }
                if (!bianText.isEmpty()) {
                    n.add(bianText, K_BIAN);
                }

                // ---- 详解 ----
                n.detail(Li(pos(i)) + "爻　" + r.relation + "　" + r.naJia.stem + r.naJia.branch
                        + LiuYaoCore.WUXING[r.naJia.element] + "　" + (r.yang ? "阳" : "阴")
                        + (r.moving ? "　动" : "　静") + "　" + r.shen);
                String dayDisp = branch == dayBranch ? "临日" : dayAct;
                if ("日泄".equals(dayDisp)) {
                    dayDisp = "";
                } else if ("比和".equals(dayDisp)) {
                    dayDisp = "日比和";
                }
                n.detail("旺衰：月建" + chart.pillars.month.text() + "（" + LiuYaoCore.WUXING[monthElem] + "）→ "
                        + n.wangShuai + (dayDisp.isEmpty() ? "" : "　" + dayDisp));
                List<String> mNotes = new ArrayList<String>(monthNotes);
                if (branch == monthBranch) {
                    mNotes.remove("临月建");
                }
                List<String> dNotes = new ArrayList<String>(dayNotes);
                if (branch == dayBranch) {
                    dNotes.remove("临日建");
                }
                String mWord = relationWordFor("月", monthBranch, monthElem, branch, elem);
                String dWord = relationWordFor("日", dayBranch, dayElem, branch, elem);
                String mLine = (mWord.isEmpty() ? "" : mWord)
                        + (!mWord.isEmpty() && !mNotes.isEmpty() ? "、" : "") + join(mNotes);
                n.detail("月建：" + (mLine.isEmpty() ? "无" : mLine));
                String dLine = (dWord.isEmpty() ? "" : dWord)
                        + (!dWord.isEmpty() && !dNotes.isEmpty() ? "、" : "") + join(dNotes);
                n.detail("日辰：" + (dLine.isEmpty() ? "无" : dLine));
                if (r.kong) {
                    n.detail("旬空：空亡（出空、填实之期方可论用）");
                }
                boolean monthTomb = r.tombMonth && tombMonthOn;
                if (r.tombDay || monthTomb) {
                    if (tombMonthOn) {
                        String tombText = (r.tombDay ? "日墓" : "")
                                + (r.tombDay && monthTomb ? "、" : "") + (monthTomb ? "月墓" : "");
                        n.detail("入墓：" + tombText);
                    } else {
                        n.detail("入墓");
                    }
                }

                if (!n.relTag.isEmpty()) {
                    n.detail("定位：" + n.relTag + "（" + r.relation + "）");
                }
                if (!fuText.isEmpty()) {
                    n.detail("伏神：" + fuText.substring(1));
                }
                if (!others.isEmpty()) {
                    n.detail("爻间：" + join(others));
                }
                n.detail("世爻：" + toShi);
                if (!bianText.isEmpty()) {
                    n.detail("变爻：" + r.bianRelation + " " + r.bianNaJia.stem + r.bianNaJia.branch
                            + LiuYaoCore.WUXING[r.bianNaJia.element] + "　" + bianText);
                }
                if (showFuFanYin) {
                    if (i < 3) {
                        if (innerFan) {
                            n.detail("卦变反吟（内卦）");
                        }
                        if (innerFu) {
                            n.detail("卦变伏吟（内卦）");
                        }
                    } else {
                        if (outerFan) {
                            n.detail("卦变反吟（外卦）");
                        }
                        if (outerFu) {
                            n.detail("卦变伏吟（外卦）");
                        }
                    }
                }
            }
        }

        private void computeChartNotes() {
            if (showSanHe) {
            // 三合局：六爻 + 日月 凑齐三支
            int dayBranch = chart.pillars.day.branch;
            int monthBranch = chart.pillars.month.branch;
            for (int g = 0; g < 4; g++) {
                boolean[] got = new boolean[3];
                StringBuilder who = new StringBuilder();
                for (int i = 0; i < 6; i++) {
                    LiuYaoCore.Row r = row(i);
                    if (!r.moving) {
                        continue;
                    }
                    if (sanHeGroup(r.naJia.branchIndex) == g) {
                        int k = tripleIndex(g, r.naJia.branchIndex);
                        if (!got[k]) {
                            got[k] = true;
                            who.append(Li(pos(i))).append('爻').append(r.naJia.branch).append(' ');
                        }
                    }
                }
                if (sanHeGroup(dayBranch) == g) {
                    int k = tripleIndex(g, dayBranch);
                    if (!got[k]) {
                        got[k] = true;
                        who.append("日").append(zhi(dayBranch)).append(' ');
                    }
                }
                if (sanHeGroup(monthBranch) == g) {
                    int k = tripleIndex(g, monthBranch);
                    if (!got[k]) {
                        got[k] = true;
                        who.append("月").append(zhi(monthBranch)).append(' ');
                    }
                }
                if (got[0] && got[1] && got[2]) {
                    chartNotes.add("三合" + LiuYaoCore.WUXING[SAN_HE_ELEM[g]] + "局（" + SAN_HE_NAME[g] + "）："
                            + who.toString().trim());
                }
            }
            }
            if (chart.hasMoving) {
                chartNotes.add("动爻：" + chart.movingText());
            }
            chartNotes.add("旬空：" + chart.xunKong);
        }

        private void computeYong() {
            if (yongPos < 1) {
                yongText = "未定用神";
                yongDetail = "";
                return;
            }
            int idx = yongPos - 1;
            LiuYaoCore.Row r = row(idx);
            String name = this.yongRelation();
            yongText = "第" + Li(yongPos) + "爻 " + (this.fuYong ? "伏神 " : "") + name + " · " + rows[idx].wangShuai
                    + (r.moving ? "动" : "静");
            int elem = elemOfRelation(palaceElem, yongIndex);
            int yuan = relationOfElem(palaceElem, mod(elem + 4, 5));
            int ji = relationOfElem(palaceElem, mod(elem + 3, 5));
            int chou = relationOfElem(palaceElem, mod(elemOfRelation(palaceElem, ji) + 4, 5));
            yongDetail = "原神：" + YONG_NAMES[yuan] + "　忌神：" + YONG_NAMES[ji] + "　仇神：" + YONG_NAMES[chou];
        }

        /** 用神所在爻位（0 未定）。 */
        int yongPos() {
            return yongPos;
        }

        private static int tripleIndex(int group, int branch) {
            int b = mod(branch, 12);
            switch (group) {
                case 0:
                    return b == 8 ? 0 : (b == 0 ? 1 : 2);
                case 1:
                    return b == 11 ? 0 : (b == 3 ? 1 : 2);
                case 2:
                    return b == 2 ? 0 : (b == 6 ? 1 : 2);
                default:
                    return b == 5 ? 0 : (b == 9 ? 1 : 2);
            }
        }

        String lineText(int i) {
            StringBuilder sb = new StringBuilder();
            for (Note note : rows[i].line) {
                if (sb.length() > 0) {
                    sb.append(' ');
                }
                sb.append(note.text);
            }
            return sb.toString();
        }
    }

    private static String join(List<String> list) {
        StringBuilder sb = new StringBuilder();
        for (String s : list) {
            if (sb.length() > 0) {
                sb.append("、");
            }
            sb.append(s);
        }
        return sb.toString();
    }

    static String Li(int position) {
        switch (position) {
            case 1:
                return "初";
            case 2:
                return "二";
            case 3:
                return "三";
            case 4:
                return "四";
            case 5:
                return "五";
            case 6:
                return "上";
            default:
                return "?";
        }
    }

    /** 数组下标 → 爻位（1 起）。 */
    static int pos(int index) {
        return index + 1;
    }
}
