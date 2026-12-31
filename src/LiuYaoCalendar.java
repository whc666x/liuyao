import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

/**
 * 万年历数据：农历换算（1900-2100）、节气、建除十二神、简易宜忌、冲煞。
 * 农历数据表来自公开的 1900-2100 农历表（常见 lunarInfo 表）。
 */
final class LiuYaoCalendar {
    private LiuYaoCalendar() {
    }

    static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    static final String[] GAN = {"甲", "乙", "丙", "丁", "戊", "己", "庚", "辛", "壬", "癸"};
    static final String[] ZHI = {"子", "丑", "寅", "卯", "辰", "巳", "午", "未", "申", "酉", "戌", "亥"};
    static final String[] ANIMALS = {"鼠", "牛", "虎", "兔", "龙", "蛇", "马", "羊", "猴", "鸡", "狗", "猪"};
    static final String[] SOLAR_TERMS = {
            "小寒", "大寒", "立春", "雨水", "惊蛰", "春分", "清明", "谷雨",
            "立夏", "小满", "芒种", "夏至", "小暑", "大暑", "立秋", "处暑",
            "白露", "秋分", "寒露", "霜降", "立冬", "小雪", "大雪", "冬至"
    };

    /** 农历 1900-2100 闰大小信息表。 */
    static final int[] LUNAR_INFO = {
            0x04bd8, 0x04ae0, 0x0a570, 0x054d5, 0x0d260, 0x0d950, 0x16554, 0x056a0, 0x09ad0, 0x055d2,
            0x04ae0, 0x0a5b6, 0x0a4d0, 0x0d250, 0x1d255, 0x0b540, 0x0d6a0, 0x0ada2, 0x095b0, 0x14977,
            0x04970, 0x0a4b0, 0x0b4b5, 0x06a50, 0x06d40, 0x1ab54, 0x02b60, 0x09570, 0x052f2, 0x04970,
            0x06566, 0x0d4a0, 0x0ea50, 0x06e95, 0x05ad0, 0x02b60, 0x186e3, 0x092e0, 0x1c8d7, 0x0c950,
            0x0d4a0, 0x1d8a6, 0x0b550, 0x056a0, 0x1a5b4, 0x025d0, 0x092d0, 0x0d2b2, 0x0a950, 0x0b557,
            0x06ca0, 0x0b550, 0x15355, 0x04da0, 0x0a5b0, 0x14573, 0x052b0, 0x0a9a8, 0x0e950, 0x06aa0,
            0x0aea6, 0x0ab50, 0x04b60, 0x0aae4, 0x0a570, 0x05260, 0x0f263, 0x0d950, 0x05b57, 0x056a0,
            0x096d0, 0x04dd5, 0x04ad0, 0x0a4d0, 0x0d4d4, 0x0d250, 0x0d558, 0x0b540, 0x0b6a0, 0x195a6,
            0x095b0, 0x049b0, 0x0a974, 0x0a4b0, 0x0b27a, 0x06a50, 0x06d40, 0x0af46, 0x0ab60, 0x09570,
            0x04af5, 0x04970, 0x064b0, 0x074a3, 0x0ea50, 0x06b58, 0x05ac0, 0x0ab60, 0x096d5, 0x092e0,
            0x0c960, 0x0d954, 0x0d4a0, 0x0da50, 0x07552, 0x056a0, 0x0abb7, 0x025d0, 0x092d0, 0x0cab5,
            0x0a950, 0x0b4a0, 0x0baa4, 0x0ad50, 0x055d9, 0x04ba0, 0x0a5b0, 0x15176, 0x052b0, 0x0a930,
            0x07954, 0x06aa0, 0x0ad50, 0x05b52, 0x04b60, 0x0a6e6, 0x0a4e0, 0x0d260, 0x0ea65, 0x0d530,
            0x05aa0, 0x076a3, 0x096d0, 0x04afb, 0x04ad0, 0x0a4d0, 0x1d0b6, 0x0d250, 0x0d520, 0x0dd45,
            0x0b5a0, 0x056d0, 0x055b2, 0x049b0, 0x0a577, 0x0a4b0, 0x0aa50, 0x1b255, 0x06d20, 0x0ada0,
            0x14b63, 0x09370, 0x049f8, 0x04970, 0x064b0, 0x168a6, 0x0ea50, 0x06b20, 0x1a6c4, 0x0aae0,
            0x092e0, 0x0d2e3, 0x0c960, 0x0d557, 0x0d4a0, 0x0da50, 0x05d55, 0x056a0, 0x0a6d0, 0x055d4,
            0x052d0, 0x0a9b8, 0x0a950, 0x0b4a0, 0x0b6a6, 0x0ad50, 0x055a0, 0x0aba4, 0x0a5b0, 0x052b0,
            0x0b273, 0x06930, 0x07337, 0x06aa0, 0x0ad50, 0x14b55, 0x04b60, 0x0a570, 0x054e4, 0x0d160,
            0x0e968, 0x0d520, 0x0daa0, 0x16aa6, 0x056d0, 0x04ae0, 0x0a9d4, 0x0a4d0, 0x0d150, 0x0f252,
            0x0d520
    };

    static int mod(int a, int b) {
        return Math.floorMod(a, b);
    }

    static int leapMonth(int y) {
        return LUNAR_INFO[y - 1900] & 0xf;
    }

    static int leapDays(int y) {
        if (leapMonth(y) != 0) {
            return (LUNAR_INFO[y - 1900] & 0x10000) != 0 ? 30 : 29;
        }
        return 0;
    }

    static int monthDays(int y, int m) {
        if (m < 1 || m > 12) {
            return 0;
        }
        return (LUNAR_INFO[y - 1900] & (0x10000 >> m)) != 0 ? 30 : 29;
    }

    static int yearDays(int y) {
        int sum = 348;
        for (int i = 0x8000; i > 0x8; i >>= 1) {
            if ((LUNAR_INFO[y - 1900] & i) != 0) {
                sum++;
            }
        }
        return sum + leapDays(y);
    }

    /** 公历 → 农历。 */
    static final class Lunar {
        int year;
        int month;
        int day;
        boolean leap;
        String monthName;
        String dayName;
        String term;
    }

    static Lunar solarToLunar(LocalDate date) {
        Lunar l = new Lunar();
        if (date == null) {
            return l;
        }
        LocalDate base = LocalDate.of(1900, 1, 31);
        long offset = ChronoUnit.DAYS.between(base, date);
        int y = 1900;
        while (y <= 2100 && offset >= yearDays(y)) {
            offset -= yearDays(y);
            y++;
        }
        if (y > 2100) {
            y = 2100;
        }
        int leapMonth = leapMonth(y);
        boolean isLeap = false;
        int m = 1;
        for (; m <= 12; m++) {
            int days;
            if (leapMonth > 0 && m == leapMonth + 1 && !isLeap) {
                m--;
                isLeap = true;
                days = leapDays(y);
            } else {
                days = monthDays(y, m);
            }
            if (isLeap && m == leapMonth + 1) {
                isLeap = false;
            }
            if (offset < days) {
                break;
            }
            offset -= days;
        }
        if (m > 12) {
            m = 12;
            offset = Math.max(0, offset);
        }
        l.year = y;
        l.month = Math.max(1, Math.min(12, m));
        l.day = (int) offset + 1;
        l.leap = isLeap;
        l.monthName = (isLeap ? "闰" : "") + monthRawName(l.month);
        l.dayName = dayRawName(l.day);
        l.term = solarTermOf(date);
        return l;
    }

    static String monthRawName(int m) {
        String[] names = {"正月", "二月", "三月", "四月", "五月", "六月", "七月", "八月", "九月", "十月", "冬月", "腊月"};
        if (m < 1 || m > 12) {
            return "";
        }
        return names[m - 1];
    }

    static String dayRawName(int d) {
        String[] tens = {"初", "十", "廿", "三"};
        String[] ones = {"十", "一", "二", "三", "四", "五", "六", "七", "八", "九", "十"};
        if (d == 10) {
            return "初十";
        }
        if (d == 20) {
            return "二十";
        }
        if (d == 30) {
            return "三十";
        }
        if (d < 1 || d > 30) {
            return "";
        }
        return tens[d / 10] + ones[d % 10];
    }

    /** 当天的节气名；没有返回 null。 */
    static String solarTermOf(LocalDate date) {
        if (date == null) {
            return null;
        }
        int y = date.getYear();
        if (y < 1900 || y > 2100) {
            return null;
        }
        for (int i = 0; i < 24; i++) {
            try {
                Instant t = LiuYaoCore.SolarTerms.term(y, i);
                LocalDate d = t.atZone(ZONE).toLocalDate();
                if (d.equals(date)) {
                    return SOLAR_TERMS[i];
                }
            } catch (Exception ignored) {
                return null;
            }
        }
        return null;
    }

    /** 农历月的节气名称（初一显示月名用）：当日节气优先。 */
    static String lunarCellText(LocalDate date) {
        Lunar l = solarToLunar(date);
        return l.term != null ? l.term : l.dayName;
    }

    // ------------------------------------------------------------ 建除 / 宜忌 / 冲煞
    static final String[] JIANCHU = {"建", "除", "满", "平", "定", "执", "破", "危", "成", "收", "开", "闭"};

    static final String[] JIANCHU_YI = {
            "出行 上任 会友 上书 见工",
            "除服 疗病 出行 拆卸 入宅",
            "祈福 祭祀 结亲 开市 交易",
            "祭祀 修填 涂泥 作灶 嫁娶",
            "祭祀 祈福 嫁娶 造屋 装修",
            "祈福 祭祀 求子 结婚 立约",
            "破屋 坏垣 求医 治病",
            "祭祀 祈福 安床 拆卸 破土",
            "结婚 开市 修造 动土 安床 搬家",
            "祭祀 求财 签约 嫁娶 订盟",
            "祈福 入学 上任 修造 开市 出行",
            "祭祀 交易 收财 安葬"
    };

    static final String[] JIANCHU_JI = {
            "动土 开仓 出货财 安葬",
            "求官 上任 开张 搬家 探病",
            "服药 求医 栽种 动土 迁移",
            "祈福 求嗣 开光 出行",
            "诉讼 出行 交涉",
            "搬家 远行 开市",
            "嫁娶 开市 交易 入宅",
            "登山 出行 乘船 行丧",
            "诉讼 出行",
            "开市 安床 安葬 入宅 破土",
            "放债 诉讼 安葬",
            "出行 宴会 上任 求医 开市"
    };

    /** 建除十二神下标：日支与月建支相差几位（建=0）。 */
    static int jianchuIndex(int monthBranch, int dayBranch) {
        return mod(dayBranch - monthBranch, 12);
    }

    static boolean isHuangDao(int index) {
        return index == 1 || index == 4 || index == 5 || index == 7 || index == 8 || index == 10;
    }

    /** 日冲生肖（日支六冲）。 */
    static String chongAnimal(int dayBranch) {
        return ANIMALS[mod(dayBranch + 6, 12)];
    }

    /** 日煞方。 */
    static String shaFang(int dayBranch) {
        int b = mod(dayBranch, 12);
        if (b == 8 || b == 0 || b == 4) {
            return "南";
        }
        if (b == 2 || b == 6 || b == 10) {
            return "北";
        }
        if (b == 11 || b == 3 || b == 7) {
            return "西";
        }
        return "东";
    }

    static String animalOfYear(LocalDate date) {
        int y = date.getYear();
        try {
            return ANIMALS[mod(y - 4, 12)];
        } catch (Exception ex) {
            return "";
        }
    }
}
