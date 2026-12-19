/*
 * Decompiled with CFR 0.152.
 */
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

final class LiuYaoCore {
    static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    static final String[] GAN = new String[]{"甲", "乙", "丙", "丁", "戊", "己", "庚", "辛", "壬", "癸"};
    static final String[] ZHI = new String[]{"子", "丑", "寅", "卯", "辰", "巳", "午", "未", "申", "酉", "戌", "亥"};
    static final String[] WUXING = new String[]{"木", "火", "土", "金", "水"};
    static final String[] LIUQIN = new String[]{"父母", "兄弟", "子孙", "妻财", "官鬼"};
    static final String[] LIUSHEN = new String[]{"青龙", "朱雀", "勾陈", "螣蛇", "白虎", "玄武"};
    static final int[] ZHI_ELEMENT = new int[]{4, 2, 0, 0, 2, 1, 1, 2, 3, 3, 2, 4};
    static final String[] TRI_NAME = new String[]{"坤", "震", "坎", "兑", "艮", "离", "巽", "乾"};
    static final String[] TRI_NATURE = new String[]{"地", "雷", "水", "泽", "山", "火", "风", "天"};
    static final String[] TRI_SYMBOL = new String[]{"☷", "☳", "☵", "☱", "☶", "☲", "☴", "☰"};
    static final int[] TRI_ELEMENT = new int[]{2, 0, 4, 3, 2, 1, 0, 3};
    static final int[] PALACE_TRIGRAM = new int[]{7, 2, 4, 1, 6, 5, 0, 3};
    static final String[] PALACE_NAME = new String[]{"乾", "坎", "艮", "震", "巽", "离", "坤", "兑"};
    static final int[][] SHI_YING = new int[][]{{6, 3}, {1, 4}, {2, 5}, {3, 6}, {4, 1}, {5, 2}, {4, 1}, {3, 6}};
    static final String[][] NAJIA_INNER = new String[][]{{"乙未", "乙巳", "乙卯"}, {"庚子", "庚寅", "庚辰"}, {"戊寅", "戊辰", "戊午"}, {"丁巳", "丁卯", "丁丑"}, {"丙辰", "丙午", "丙申"}, {"己卯", "己丑", "己亥"}, {"辛丑", "辛亥", "辛酉"}, {"甲子", "甲寅", "甲辰"}};
    static final String[][] NAJIA_OUTER = new String[][]{{"癸丑", "癸亥", "癸酉"}, {"庚午", "庚申", "庚戌"}, {"戊申", "戊戌", "戊子"}, {"丁亥", "丁酉", "丁未"}, {"丙戌", "丙子", "丙寅"}, {"己酉", "己未", "己巳"}, {"辛未", "辛巳", "辛卯"}, {"壬午", "壬申", "壬戌"}};
    static final String[][] NAME_BY_BITS = new String[8][8];
    static final byte[] PALACE_OF = new byte[64];
    static final byte[] SEQUENCE_OF = new byte[64];
    static final String[] SEQUENCE_LABEL = new String[]{"本宫", "一世", "二世", "三世", "四世", "五世", "游魂", "归魂"};

    private LiuYaoCore() {
    }

    static String element(int n) {
        return WUXING[Math.floorMod(n, 5)];
    }

    static int mod(int n, int n2) {
        return Math.floorMod(n, n2);
    }

    static int branchIndex(char c) {
        for (int i = 0; i < ZHI.length; ++i) {
            if (ZHI[i].charAt(0) != c) continue;
            return i;
        }
        throw new IllegalArgumentException("未知地支: " + c);
    }

    private static void fillNames() {
        int[] nArray = new int[]{7, 3, 5, 1, 6, 2, 4, 0};
        LiuYaoCore.putNameRow(7, nArray, new String[]{"乾为天", "天泽履", "天火同人", "天雷无妄", "天风姤", "天水讼", "天山遁", "天地否"});
        LiuYaoCore.putNameRow(3, nArray, new String[]{"泽天夬", "兑为泽", "泽火革", "泽雷随", "泽风大过", "泽水困", "泽山咸", "泽地萃"});
        LiuYaoCore.putNameRow(5, nArray, new String[]{"火天大有", "火泽睽", "离为火", "火雷噬嗑", "火风鼎", "火水未济", "火山旅", "火地晋"});
        LiuYaoCore.putNameRow(1, nArray, new String[]{"雷天大壮", "雷泽归妹", "雷火丰", "震为雷", "雷风恒", "雷水解", "雷山小过", "雷地豫"});
        LiuYaoCore.putNameRow(6, nArray, new String[]{"风天小畜", "风泽中孚", "风火家人", "风雷益", "巽为风", "风水涣", "风山渐", "风地观"});
        LiuYaoCore.putNameRow(2, nArray, new String[]{"水天需", "水泽节", "水火既济", "水雷屯", "水风井", "坎为水", "水山蹇", "水地比"});
        LiuYaoCore.putNameRow(4, nArray, new String[]{"山天大畜", "山泽损", "山火贲", "山雷颐", "山风蛊", "山水蒙", "艮为山", "山地剥"});
        LiuYaoCore.putNameRow(0, nArray, new String[]{"地天泰", "地泽临", "地火明夷", "地雷复", "地风升", "地水师", "地山谦", "坤为地"});
    }

    private static void putNameRow(int n, int[] nArray, String[] stringArray) {
        for (int i = 0; i < nArray.length; ++i) {
            LiuYaoCore.NAME_BY_BITS[n][nArray[i]] = stringArray[i];
        }
    }

    private static void fillPalaces() {
        int n;
        Arrays.fill(PALACE_OF, (byte)-1);
        for (n = 0; n < PALACE_TRIGRAM.length; ++n) {
            int n2 = PALACE_TRIGRAM[n];
            int n3 = n2 | n2 << 3;
            for (int i = 0; i < 8; ++i) {
                int n4 = n3;
                switch (i) {
                    case 1: {
                        n4 ^= 1;
                        break;
                    }
                    case 2: {
                        n4 ^= 3;
                        break;
                    }
                    case 3: {
                        n4 ^= 7;
                        break;
                    }
                    case 4: {
                        n4 ^= 0xF;
                        break;
                    }
                    case 5: {
                        n4 ^= 0x1F;
                        break;
                    }
                    case 6: {
                        n4 ^= 0x17;
                        break;
                    }
                    case 7: {
                        n4 ^= 0x10;
                        break;
                    }
                }
                if (PALACE_OF[n4] != -1) {
                    throw new IllegalStateException("八宫卦重复: " + n4);
                }
                LiuYaoCore.PALACE_OF[n4] = (byte)n;
                LiuYaoCore.SEQUENCE_OF[n4] = (byte)i;
            }
        }
        for (n = 0; n < 64; ++n) {
            if (PALACE_OF[n] != -1 && NAME_BY_BITS[n >> 3][n & 7] != null) continue;
            throw new IllegalStateException("六十四卦初始化不完整: " + n);
        }
    }

    static int tombBranch(int n) {
        return switch (n) {
            case 0 -> 7;
            case 1 -> 10;
            case 2, 4 -> 4;
            case 3 -> 1;
            default -> 4;
        };
    }

    static String liuQin(int n, int n2) {
        if (n == n2) {
            return "兄弟";
        }
        if (LiuYaoCore.mod(n2 + 1, 5) == n) {
            return "父母";
        }
        if (LiuYaoCore.mod(n + 1, 5) == n2) {
            return "子孙";
        }
        if (LiuYaoCore.mod(n2 + 2, 5) == n) {
            return "官鬼";
        }
        return "妻财";
    }

    static String lineName(boolean bl, int n) {
        if (n == 1) {
            return bl ? "初九" : "初六";
        }
        if (n == 6) {
            return bl ? "上九" : "上六";
        }
        return (bl ? "九" : "六") + LiuYaoCore.positionName(n);
    }

    static String positionName(int n) {
        return switch (n) {
            case 1 -> "初";
            case 2 -> "二";
            case 3 -> "三";
            case 4 -> "四";
            case 5 -> "五";
            case 6 -> "上";
            default -> "?";
        };
    }

    static Chart chart(LocalDateTime localDateTime, int[] nArray) {
        return new Chart(localDateTime, nArray);
    }

    static String weekday(LocalDateTime localDateTime) {
        return switch (localDateTime.getDayOfWeek()) {
            case MONDAY -> "星期一";
            case TUESDAY -> "星期二";
            case WEDNESDAY -> "星期三";
            case THURSDAY -> "星期四";
            case FRIDAY -> "星期五";
            case SATURDAY -> "星期六";
            case SUNDAY -> "星期日";
        };
    }

    static {
        LiuYaoCore.fillNames();
        LiuYaoCore.fillPalaces();
    }

    static final class Chart {
        final LocalDateTime time;
        final FourPillars pillars;
        final int[] values;
        final Hexagram ben;
        final Hexagram bian;
        final boolean hasMoving;
        final List<Row> rows = new ArrayList<Row>();
        final List<Integer> movingPositions = new ArrayList<Integer>();
        final String xunKong;

        Chart(LocalDateTime localDateTime, int[] nArray) {
            int n;
            boolean bl;
            boolean bl2;
            int n2;
            int n3;
            this.time = localDateTime;
            this.values = (int[])nArray.clone();
            this.pillars = FourPillars.of(localDateTime);
            this.xunKong = this.pillars.xunKongText();
            int n4 = 0;
            int n5 = 0;
            boolean bl3 = false;
            for (n3 = 0; n3 < 6; ++n3) {
                n2 = nArray[n3];
                if (n2 < 6 || n2 > 9) {
                    throw new IllegalArgumentException("爻值必须为 6/7/8/9: " + n2);
                }
                bl2 = n2 == 7 || n2 == 9;
                boolean bl4 = bl = n2 == 6 || n2 == 9;
                if (bl2) {
                    n4 |= 1 << n3;
                }
                if (bl) {
                    bl3 = true;
                    this.movingPositions.add(n3 + 1);
                    if (bl2) continue;
                    n5 |= 1 << n3;
                    continue;
                }
                if (!bl2) continue;
                n5 |= 1 << n3;
            }
            this.hasMoving = bl3;
            this.ben = new Hexagram(n4);
            this.bian = new Hexagram(n5);
            n3 = switch (this.pillars.day.stem) {
                case 0, 1 -> 0;
                case 2, 3 -> 1;
                case 4 -> 2;
                case 5 -> 3;
                case 6, 7 -> 4;
                default -> 5;
            };
            for (n2 = 1; n2 <= 6; ++n2) {
                bl2 = this.ben.yang(n2);
                bl = nArray[n2 - 1] == 6 || nArray[n2 - 1] == 9;
                NaJia naJia = this.ben.naJia(n2);
                String string = LiuYaoCore.liuQin(this.ben.element, naJia.element);
                String string2 = LIUSHEN[(n3 + n2 - 1) % 6];
                boolean kong = this.pillars.isXunKong(naJia.branchIndex);
                boolean bl5 = this.pillars.isMonthBroken(naJia.branchIndex);
                boolean bl6 = LiuYaoCore.mod(naJia.branchIndex - this.pillars.day.branch, 12) == 6;
                int n6 = this.pillars.month.element();
                boolean bl7 = !bl5 && (n6 == naJia.element || LiuYaoCore.mod(n6 + 1, 5) == naJia.element);
                boolean bl8 = bl6 && bl7 && !bl;
                boolean bl9 = bl6 && !bl7;
                int n7 = LiuYaoCore.tombBranch(naJia.element);
                boolean bl10 = naJia.branchIndex == n7;
                boolean bl11 = !bl10 && this.pillars.day.branch == n7;
                boolean bl12 = !bl10 && this.pillars.month.branch == n7;
                NaJia naJia2 = this.bian.naJia(n2);
                String string3 = LiuYaoCore.liuQin(this.ben.element, naJia2.element);
                boolean bl13 = bl ? !bl2 : bl2;
                this.rows.add(new Row(n2, bl2, bl, string2, string, naJia, kong, bl5, bl6, bl9, bl8, bl11, bl12, bl13, string3, naJia2));
            }
            HashSet<String> hashSet = new HashSet<String>();
            for (Row row : this.rows) {
                hashSet.add(row.relation);
            }
            Hexagram hexagram = new Hexagram(this.ben.palaceTrigram | this.ben.palaceTrigram << 3);
            block10: for (String string2 : LIUQIN) {
                if (hashSet.contains(string2)) continue;
                for (n = 1; n <= 6; ++n) {
                    NaJia naJia = hexagram.naJia(n);
                    if (!LiuYaoCore.liuQin(this.ben.element, naJia.element).equals(string2)) continue;
                    this.rows.get((int)(n - 1)).fuShen.add(new FuShen(string2, naJia.text(), naJia.element, n));
                    continue block10;
                }
            }
        }

        String movingText() {
            if (this.movingPositions.isEmpty()) {
                return "无";
            }
            StringBuilder stringBuilder = new StringBuilder();
            for (int i = 0; i < this.movingPositions.size(); ++i) {
                if (i > 0) {
                    stringBuilder.append("、");
                }
                int n = this.movingPositions.get(i);
                stringBuilder.append(LiuYaoCore.lineName(this.ben.yang(n), n));
            }
            return stringBuilder.toString();
        }

        String movingTextCompact() {
            if (this.movingPositions.isEmpty()) {
                return "无";
            }
            if (this.movingPositions.size() <= 2) {
                return this.movingText();
            }
            if (this.movingPositions.size() == 6) {
                return "六爻皆动";
            }
            StringBuilder stringBuilder = new StringBuilder();
            for (int i = 0; i < this.movingPositions.size(); ++i) {
                if (i > 0) {
                    stringBuilder.append("、");
                }
                stringBuilder.append(LiuYaoCore.positionName(this.movingPositions.get(i)));
            }
            return stringBuilder.toString();
        }

        String summaryText() {
            StringBuilder stringBuilder = new StringBuilder();
            stringBuilder.append("时间：").append(this.time.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))).append('\n');
            stringBuilder.append("四柱：").append(this.pillars.year.text()).append("年 ").append(this.pillars.month.text()).append("月 ").append(this.pillars.day.text()).append("日 ").append(this.pillars.hour.text()).append("时\n");
            stringBuilder.append("旬空：").append(this.xunKong).append('\n');
            stringBuilder.append("本卦：").append(this.ben.name).append("（").append(this.ben.palaceName()).append("宫·").append(this.ben.palaceElementName()).append("·").append(this.ben.sequenceLabel()).append("）\n");
            if (this.hasMoving) {
                stringBuilder.append("变卦：").append(this.bian.name).append('\n');
                stringBuilder.append("动爻：").append(this.movingText()).append('\n');
            } else {
                stringBuilder.append("静卦：无动爻\n");
            }
            stringBuilder.append('\n');
            for (int i = 5; i >= 0; --i) {
                Row row = this.rows.get(i);
                stringBuilder.append(row.shen).append(' ').append(row.relation).append(' ').append(row.naJia.textWithElement());
                if (row.kong) {
                    stringBuilder.append(" 空");
                }
                if (row.monthBroken) {
                    stringBuilder.append(" 月破");
                }
                if (row.dayClash) {
                    stringBuilder.append(' ').append(row.dayClashLabel());
                }
                if (row.tomb()) {
                    stringBuilder.append(" 入墓");
                }
                if (!row.fuShen.isEmpty()) {
                    stringBuilder.append(" 伏：").append(row.fuShen.get((int)0).relation).append(' ').append(row.fuShen.get((int)0).naJia).append(row.fuShen.get((int)0).elementName);
                }
                if (row.position == this.ben.ying) {
                    stringBuilder.append(" 应");
                }
                if (row.position == this.ben.shi) {
                    stringBuilder.append(" 世");
                }
                if (row.moving) {
                    stringBuilder.append(" 动→").append(row.bianRelation).append(' ').append(row.bianNaJia.textWithElement());
                }
                stringBuilder.append('\n');
            }
            return stringBuilder.toString();
        }
    }

    static final class Row {
        final int position;
        final boolean yang;
        final boolean moving;
        final String shen;
        final String relation;
        final NaJia naJia;
        final boolean kong;
        final boolean monthBroken;
        final boolean dayClash;
        final boolean dayBroken;
        final boolean anDong;
        final boolean tombDay;
        final boolean tombMonth;
        final boolean bianYang;
        final String bianRelation;
        final NaJia bianNaJia;
        final List<FuShen> fuShen = new ArrayList<FuShen>();

        Row(int n, boolean bl, boolean bl2, String string, String string2, NaJia naJia, boolean bl3, boolean bl4, boolean bl5, boolean bl6, boolean bl7, boolean bl8, boolean bl9, boolean bl10, String string3, NaJia naJia2) {
            this.position = n;
            this.yang = bl;
            this.moving = bl2;
            this.shen = string;
            this.relation = string2;
            this.naJia = naJia;
            this.kong = bl3;
            this.monthBroken = bl4;
            this.dayClash = bl5;
            this.dayBroken = bl6;
            this.anDong = bl7;
            this.tombDay = bl8;
            this.tombMonth = bl9;
            this.bianYang = bl10;
            this.bianRelation = string3;
            this.bianNaJia = naJia2;
        }

        boolean tomb() {
            return this.tombDay || this.tombMonth;
        }

        String dayClashLabel() {
            if (this.dayBroken) {
                return "日破";
            }
            if (this.anDong) {
                return "暗动";
            }
            return "日冲";
        }

        String lineName() {
            return LiuYaoCore.lineName(this.yang, this.position);
        }
    }

    static final class FuShen {
        final String relation;
        final String naJia;
        final int element;
        final String elementName;
        final int position;

        FuShen(String string, String string2, int n, int n2) {
            this.relation = string;
            this.naJia = string2;
            this.element = n;
            this.elementName = WUXING[n];
            this.position = n2;
        }
    }

    static final class Hexagram {
        final int bits;
        final int lowerBits;
        final int upperBits;
        final String name;
        final int palaceIndex;
        final int sequence;
        final int palaceTrigram;
        final int element;
        final int shi;
        final int ying;

        Hexagram(int n) {
            this.bits = n & 0x3F;
            this.lowerBits = this.bits & 7;
            this.upperBits = this.bits >> 3 & 7;
            this.name = NAME_BY_BITS[this.upperBits][this.lowerBits];
            this.palaceIndex = PALACE_OF[this.bits];
            this.sequence = SEQUENCE_OF[this.bits];
            this.palaceTrigram = PALACE_TRIGRAM[this.palaceIndex];
            this.element = TRI_ELEMENT[this.palaceTrigram];
            this.shi = SHI_YING[this.sequence][0];
            this.ying = SHI_YING[this.sequence][1];
        }

        boolean yang(int n) {
            return (this.bits >> n - 1 & 1) == 1;
        }

        int lineBits(int n) {
            return this.bits >> n - 1 & 1;
        }

        NaJia naJia(int n) {
            if (n <= 3) {
                return new NaJia(NAJIA_INNER[this.lowerBits][n - 1]);
            }
            return new NaJia(NAJIA_OUTER[this.upperBits][n - 4]);
        }

        String palaceName() {
            return PALACE_NAME[this.palaceIndex];
        }

        String palaceElementName() {
            return WUXING[this.element];
        }

        String sequenceLabel() {
            return SEQUENCE_LABEL[this.sequence];
        }

        String lowerTrigramName() {
            return TRI_NAME[this.lowerBits];
        }

        String upperTrigramName() {
            return TRI_NAME[this.upperBits];
        }
    }

    // ---------------------------------------------------------------- 卦象编码
    //
    // 宫号：乾1 巽2 坎3 离4 艮5 兑6 震7 坤8（按需求顺序，非传统八宫序）
    // 位码：本宫0 一世1 二世2 三世3 四世4 五世5 游魂6 归魂7
    // 单卦码 = 宫号*10 + 位码；整卦码 = 本卦码(2位) + 变卦码(2位)，如 乾为天→乾为天 = 1010
    // 用神确定时再追加一位：初a 二b 三c 四d 五e 上f（伏神不计）

    /** 需求规定的宫号，下标为 PALACE_NAME 的索引（乾坎艮震巽离坤兑）。 */
    static final int[] PALACE_CODE = new int[]{1, 3, 5, 7, 2, 4, 8, 6};
    private static final int[] CODE_TO_BITS = new int[90];

    static synchronized void fillCodes() {
        if (codesReady) {
            return;
        }
        java.util.Arrays.fill(CODE_TO_BITS, -1);
        for (int b = 0; b < 64; ++b) {
            CODE_TO_BITS[PALACE_CODE[PALACE_OF[b]] * 10 + SEQUENCE_OF[b]] = b;
        }
        codesReady = true;
    }

    /** 单卦码（如 乾宫本宫 = 10）。 */
    static int hexCode(Hexagram h) {
        return PALACE_CODE[h.palaceIndex] * 10 + h.sequence;
    }

    private static boolean codesReady;

    /** 单卦码 → 64 卦 bits；非法返回 -1。 */
    static int bitsOfCode(int code) {
        if (!codesReady) {
            fillCodes();
        }
        if (code < 10 || code >= 90) {
            return -1;
        }
        int palace = code / 10;
        int seq = code % 10;
        if (seq > 7) {
            return -1;
        }
        return CODE_TO_BITS[code];
    }

    /** 整卦码：本卦码 + 变卦码，共 4 位数字。 */
    static String chartCode(Chart c) {
        return String.format("%02d%02d", hexCode(c.ben), hexCode(c.bian));
    }

    /** 用神位码：初a 二b 三c 四d 五e 上f；未定或越界返回空串。 */
    static String yongCode(int yongPos) {
        if (yongPos < 1 || yongPos > 6) {
            return "";
        }
        return String.valueOf((char)('a' + yongPos - 1));
    }

    /** 用神位码 → 爻位（1..6）；非法返回 0。 */
    static int yongPosOfCode(String s) {
        if (s == null || s.length() != 1) {
            return 0;
        }
        char c = Character.toLowerCase(s.charAt(0));
        if (c < 'a' || c > 'f') {
            return 0;
        }
        return c - 'a' + 1;
    }

    /**
     * 解析整卦码（4 位数字，可带一位用神码）→ 6 爻值 + 用神位。
     * 返回 {值1..值6, 用神位(0 未定)}；格式错误返回 null。
     */
    static int[] valuesOfChartCode(String code) {
        if (code == null) {
            return null;
        }
        String s = code.trim().toLowerCase(java.util.Locale.ROOT);
        if (s.length() != 4 && s.length() != 5) {
            return null;
        }
        String digits = s.substring(0, 4);
        if (!digits.matches("\\d{4}")) {
            return null;
        }
        int benBits = bitsOfCode(Integer.parseInt(digits.substring(0, 2)));
        int bianBits = bitsOfCode(Integer.parseInt(digits.substring(2, 4)));
        if (benBits < 0 || bianBits < 0) {
            return null;
        }
        int[] out = new int[7];
        for (int i = 0; i < 6; ++i) {
            int ben = benBits >> i & 1;
            int bian = bianBits >> i & 1;
            out[i] = 8 - 2 * bian + ben;
        }
        if (s.length() == 5) {
            int pos = yongPosOfCode(s.substring(4));
            if (pos == 0) {
                return null;
            }
            out[6] = pos;
        }
        return out;
    }

    /** 去掉用神码后的 4 位卦码（用于展示/比较）。 */
    static String digits4(String code) {
        if (code == null) {
            return "";
        }
        String s = code.trim();
        return s.length() >= 4 ? s.substring(0, 4) : s;
    }
    static final class NaJia {
        final String raw;
        final String stem;
        final String branch;
        final int branchIndex;
        final int element;

        NaJia(String string) {
            this.raw = string;
            this.stem = string.substring(0, 1);
            this.branch = string.substring(1, 2);
            this.branchIndex = LiuYaoCore.branchIndex(string.charAt(1));
            this.element = ZHI_ELEMENT[this.branchIndex];
        }

        String text() {
            return this.stem + this.branch;
        }

        String textWithElement() {
            return this.stem + this.branch + WUXING[this.element];
        }
    }

    static final class SolarTerms {
        private static final Map<Long, Instant> CACHE = new HashMap<Long, Instant>();

        private SolarTerms() {
        }

        static Instant term(int n, int n2) {
            double d;
            double d2;
            long l = (long)n * 100L + (long)n2;
            Instant instant = CACHE.get(l);
            if (instant != null) {
                return instant;
            }
            int[] nArray = new int[]{6, 20, 4, 19, 6, 21, 5, 20, 6, 21, 6, 21, 7, 23, 8, 23, 8, 23, 8, 24, 7, 22, 7, 22};
            int n3 = n2 / 2 + 1;
            int n4 = nArray[n2];
            ZonedDateTime zonedDateTime = ZonedDateTime.of(n, n3, n4, 12, 0, 0, 0, ZONE);
            double d3 = SolarTerms.toJulianDay(zonedDateTime.toInstant());
            double d4 = Math.floorMod(285 + 15 * n2, 360);
            for (int i = 0; i < 12 && !(Math.abs(d2 = SolarTerms.normalize180((d = SolarTerms.apparentSolarLongitude(d3)) - d4)) < 1.0E-7); ++i) {
                d3 -= d2 / 0.98564736;
            }
            Instant instant2 = SolarTerms.fromJulianDay(d3);
            CACHE.put(l, instant2);
            return instant2;
        }

        static Instant liChun(int n) {
            return SolarTerms.term(n, 2);
        }

        private static double apparentSolarLongitude(double d) {
            double d2 = (d - 2451545.0) / 36525.0;
            double d3 = 280.46646 + 36000.76983 * d2 + 3.032E-4 * d2 * d2;
            double d4 = 357.52911 + 35999.05029 * d2 - 1.537E-4 * d2 * d2;
            double d5 = Math.toRadians(d4);
            double d6 = (1.914602 - 0.004817 * d2 - 1.4E-5 * d2 * d2) * Math.sin(d5) + (0.019993 - 1.01E-4 * d2) * Math.sin(2.0 * d5) + 2.89E-4 * Math.sin(3.0 * d5);
            double d7 = d3 + d6;
            double d8 = 125.04 - 1934.136 * d2;
            double d9 = d7 - 0.00569 - 0.00478 * Math.sin(Math.toRadians(d8));
            return SolarTerms.normalize360(d9);
        }

        private static double normalize360(double d) {
            double d2 = d % 360.0;
            return d2 < 0.0 ? d2 + 360.0 : d2;
        }

        private static double normalize180(double d) {
            double d2 = SolarTerms.normalize360(d);
            return d2 > 180.0 ? d2 - 360.0 : d2;
        }

        private static double toJulianDay(Instant instant) {
            return (double)instant.toEpochMilli() / 8.64E7 + 2440587.5;
        }

        private static Instant fromJulianDay(double d) {
            long l = Math.round((d - 2440587.5) * 8.64E7);
            return Instant.ofEpochMilli(l);
        }
    }

    static final class FourPillars {
        final LocalDateTime time;
        final Pillar year;
        final Pillar month;
        final Pillar day;
        final Pillar hour;
        final int dayIndex;
        final int xunStart;

        FourPillars(LocalDateTime localDateTime, Pillar pillar, Pillar pillar2, Pillar pillar3, Pillar pillar4, int n) {
            this.time = localDateTime;
            this.year = pillar;
            this.month = pillar2;
            this.day = pillar3;
            this.hour = pillar4;
            this.dayIndex = n;
            this.xunStart = n / 10 * 10;
        }

        boolean isXunKong(int n) {
            int n2 = LiuYaoCore.mod(n, 12);
            return n2 == LiuYaoCore.mod(this.xunStart + 10, 12) || n2 == LiuYaoCore.mod(this.xunStart + 11, 12);
        }

        boolean isMonthBroken(int n) {
            return LiuYaoCore.mod(n - this.month.branch, 12) == 6;
        }

        String xunKongText() {
            return ZHI[LiuYaoCore.mod(this.xunStart + 10, 12)] + ZHI[LiuYaoCore.mod(this.xunStart + 11, 12)];
        }

        static FourPillars of(LocalDateTime localDateTime) {
            int n;
            int n2;
            ZonedDateTime zonedDateTime = localDateTime.atZone(ZONE);
            Instant instant = zonedDateTime.toInstant();
            if (instant.isBefore(SolarTerms.term(n2 = localDateTime.getYear(), 2))) {
                --n2;
            }
            int n3 = LiuYaoCore.mod(n2 - 1984, 60);
            Pillar pillar = new Pillar(n3 % 10, n3 % 12);
            int[] nArray = new int[]{2, 4, 6, 8, 10, 12, 14, 16, 18, 20, 22, 0, 2};
            int[] nArray2 = new int[]{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 1};
            int n4 = 0;
            for (n = 0; n < 12; ++n) {
                Instant instant2 = SolarTerms.term(n2 + nArray2[n], nArray[n]);
                Instant instant3 = SolarTerms.term(n2 + nArray2[n + 1], nArray[n + 1]);
                if (instant.isBefore(instant2) || !instant.isBefore(instant3)) continue;
                n4 = n;
                break;
            }
            n = LiuYaoCore.mod(2 + n4, 12);
            int n5 = LiuYaoCore.mod(pillar.stem % 5 * 2 + 2, 10);
            int n6 = LiuYaoCore.mod(n5 + n4, 10);
            Pillar pillar2 = new Pillar(n6, n);
            LocalDate localDate = localDateTime.toLocalDate();
            if (localDateTime.getHour() == 23) {
                localDate = localDate.plusDays(1L);
            }
            long l = ChronoUnit.DAYS.between(LocalDate.of(1949, 10, 1), localDate);
            int n7 = (int)Math.floorMod(l, 60L);
            Pillar pillar3 = new Pillar(n7 % 10, n7 % 12);
            int n8 = (localDateTime.getHour() + 1) / 2 % 12;
            int n9 = LiuYaoCore.mod(pillar3.stem % 5 * 2 + n8, 10);
            Pillar pillar4 = new Pillar(n9, n8);
            return new FourPillars(localDateTime, pillar, pillar2, pillar3, pillar4, n7);
        }
    }

    static final class Pillar {
        final int stem;
        final int branch;

        Pillar(int n, int n2) {
            this.stem = LiuYaoCore.mod(n, 10);
            this.branch = LiuYaoCore.mod(n2, 12);
        }

        String text() {
            return GAN[this.stem] + ZHI[this.branch];
        }

        int element() {
            return ZHI_ELEMENT[this.branch];
        }

        String elementName() {
            return WUXING[this.element()];
        }

        public String toString() {
            return this.text();
        }
    }
}

