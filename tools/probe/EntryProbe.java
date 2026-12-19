import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

/** 起卦页（四种方式）↔ 盘面 流程自检 + 设置弹层 + 卦名起卦 + 用神按爻标注。 */
public class EntryProbe {

    static int fails;

    static Object get(Object o, String name) throws Exception {
        Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(o);
    }

    static void set(Object o, String name, Object v) throws Exception {
        Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(o, v);
    }

    @SuppressWarnings("unchecked")
    static Map<String, Rectangle> paint(LiuYaoApp.ChartPanel panel, boolean overlay) throws Exception {
        panel.setSize(1440, 960);
        BufferedImage img = new BufferedImage(1440, 960, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        panel.paint(g);
        g.dispose();
        Map<String, Rectangle> map = (Map<String, Rectangle>) get(panel, overlay ? "overlayHotspots" : "hotspots");
        return new HashMap<>(map);
    }

    static void fireClick(java.awt.Component c, int x, int y) {
        long now = System.currentTimeMillis();
        c.dispatchEvent(new java.awt.event.MouseEvent(c, java.awt.event.MouseEvent.MOUSE_PRESSED, now,
                java.awt.event.InputEvent.BUTTON1_DOWN_MASK, x, y, 1, false, java.awt.event.MouseEvent.BUTTON1));
        c.dispatchEvent(new java.awt.event.MouseEvent(c, java.awt.event.MouseEvent.MOUSE_CLICKED, now + 10,
                java.awt.event.InputEvent.BUTTON1_DOWN_MASK, x, y, 1, false, java.awt.event.MouseEvent.BUTTON1));
    }

    static void click(LiuYaoApp.ChartPanel panel, Map<String, Rectangle> map, String id) {
        Rectangle r = map.get(id);
        if (r == null) {
            fails++;
            System.out.println("  [FAIL] 缺少命中区域 " + id);
            return;
        }
        fireClick(panel, r.x + r.width / 2, r.y + r.height / 2);
    }

    static void expect(String name, boolean ok) {
        if (!ok) {
            fails++;
        }
        System.out.println("  " + (ok ? "[OK]   " : "[FAIL] ") + name);
    }

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        LiuYaoCore.Chart sample = LiuYaoCore.chart(java.time.LocalDateTime.of(2026, 12, 11, 16, 59),
                new int[]{6, 7, 7, 7, 7, 7});
        LiuYaoApp.ChartPanel panel = new LiuYaoApp.ChartPanel(sample, false, true, true, true, true, true);
        set(panel, "view", 0);
        set(panel, "overlay", 0);

        Map<String, Rectangle> map = paint(panel, false);
        System.out.println("起卦页命中区域: " + map.keySet());
        for (int i = 0; i < 4; i++) {
            expect("entryMethod" + i, map.containsKey("entryMethod" + i));
        }
        expect("entryTime", map.containsKey("entryTime"));
        expect("entryNow", map.containsKey("entryNow"));
        expect("entrySex0/1", map.containsKey("entrySex0") && map.containsKey("entrySex1"));
        expect("startCast", map.containsKey("startCast"));
        expect("settings（顶部）", map.containsKey("settings"));

        // 顶部「设置」：打开弹层，翻一个开关
        click(panel, map, "settings");
        expect("点设置后 overlay=5", ((Integer) get(panel, "overlay")) == 5);
        Map<String, Rectangle> ov = paint(panel, true);
        System.out.println("设置弹层命中区域: " + ov.keySet());
        boolean before = Boolean.TRUE.equals(get(panel, "showFu"));
        click(panel, ov, "setFu");
        expect("设置里可切换「显示伏神」", Boolean.TRUE.equals(get(panel, "showFu")) != before);
        click(panel, paint(panel, true), "ovClose");
        expect("设置弹层可关闭", ((Integer) get(panel, "overlay")) == 0);

        // 电脑排盘：一次点击直接成卦（无动画）
        click(panel, paint(panel, false), "startCast");
        expect("电脑排盘：直接进入盘面 view=1", ((Integer) get(panel, "view")) == 1);
        LiuYaoCore.Chart c1 = (LiuYaoCore.Chart) get(panel, "chart");
        System.out.println("    电脑排盘：" + c1.ben.name + " 动：" + c1.movingText());

        // 回起卦页 → 在线摇卦：点六次
        click(panel, paint(panel, false), "backEntry");
        expect("回起卦页 view=0", ((Integer) get(panel, "view")) == 0);
        click(panel, paint(panel, false), "entryMethod1");
        expect("方式=在线摇卦(1)", ((Integer) get(panel, "method")) == 1);
        for (int i = 1; i <= 6; i++) {
            click(panel, paint(panel, false), "startCast");
            if (i < 6) {
                expect("第 " + i + " 次点击后仍在起卦页（已摇 " + i + " 爻）",
                        ((Integer) get(panel, "view")) == 0 && ((Integer) get(panel, "onlineCount")) == i);
            }
        }
        expect("第 6 次点击后进入盘面", ((Integer) get(panel, "view")) == 1);
        LiuYaoCore.Chart c2 = (LiuYaoCore.Chart) get(panel, "chart");
        System.out.println("    在线摇卦：" + c2.ben.name + " 动：" + c2.movingText());

        // 回起卦页 → 卦名起卦：选本卦/变卦
        click(panel, paint(panel, false), "backEntry");
        click(panel, paint(panel, false), "entryMethod2");
        expect("方式=卦名起卦(2)", ((Integer) get(panel, "method")) == 2);
        Map<String, Rectangle> m3 = paint(panel, false);
        expect("有 namePickBen", m3.containsKey("namePickBen"));
        click(panel, m3, "namePickBen");
        expect("打开选卦弹层 overlay=6", ((Integer) get(panel, "overlay")) == 6);
        Map<String, Rectangle> pick = paint(panel, true);
        expect("64 卦按钮齐全", pick.size() >= 64);
        click(panel, pick, "hx0_0");
        expect("选中本卦（乾为天 63）", ((Integer) get(panel, "benBits")) == 63);
        click(panel, paint(panel, false), "namePickBian");
        click(panel, paint(panel, true), "hx7_7");
        int bianBits = (Integer) get(panel, "bianBits");
        expect("选中变卦", bianBits >= 0);
        click(panel, paint(panel, false), "startCast");
        expect("卦名起卦后进入盘面", ((Integer) get(panel, "view")) == 1);
        LiuYaoCore.Chart c3 = (LiuYaoCore.Chart) get(panel, "chart");
        System.out.println("    卦名起卦：" + c3.ben.name + " → " + c3.bian.name + " 动：" + c3.movingText());
        expect("本卦名与所选一致", c3.ben.name.equals("乾为天"));
        expect("变卦名与所选一致",
                c3.bian.name.equals(LiuYaoCore.NAME_BY_BITS[bianBits >> 3 & 7][bianBits & 7]));

        // 用神按爻
        set(panel, "chart", sample);
        set(panel, "yongPos", 0);
        set(panel, "analysis", new LiuYaoAux.Analysis(sample, 0));
        set(panel, "view", 1);
        set(panel, "overlay", 0);
        Map<String, Rectangle> m4 = paint(panel, false);
        click(panel, m4, "row4");
        expect("点爻后弹层=4", ((Integer) get(panel, "overlay")) == 4);
        click(panel, paint(panel, true), "detYong");
        expect("定为用神后 yongPos=4", ((Integer) get(panel, "yongPos")) == 4);
        LiuYaoAux.Analysis an = (LiuYaoAux.Analysis) get(panel, "analysis");
        int yongCount = 0;
        for (int i = 0; i < 6; i++) {
            if ("用神".equals(an.rows[i].relTag)) {
                yongCount++;
            }
        }
        expect("全盘只有一个「用神」标记", yongCount == 1);

        System.out.println(fails == 0 ? "ALL ENTRY TESTS OK" : ("FAILS = " + fails));
    }
}
