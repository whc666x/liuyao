import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 弹层命中区域与真实点击自检：确保按钮能被真实鼠标事件触发，且不被同 id 覆盖。 */
public class OverlayProbe {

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

    static int fails;

    @SuppressWarnings("unchecked")
    static Map<String, Rectangle> paintAndSnapshot(LiuYaoApp.ChartPanel panel, int mode) throws Exception {
        set(panel, "overlay", mode);
        panel.setSize(1440, 960);
        BufferedImage img = new BufferedImage(1440, 960, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        panel.paint(g);
        g.dispose();
        Map<String, Rectangle> map = (Map<String, Rectangle>) get(panel, "overlayHotspots");
        return new HashMap<>(map);
    }

    static void expect(Map<String, Rectangle> map, String want) {
        boolean ok = map.containsKey(want);
        if (!ok) {
            fails++;
        }
        System.out.println("  " + (ok ? "[OK]   " : "[FAIL] ") + "存在命中区域: " + want);
    }

    static void clickAndExpectClose(LiuYaoApp.ChartPanel panel, Map<String, Rectangle> map, String id, int mode)
            throws Exception {
        Rectangle r = map.get(id);
        if (r == null) {
            return;
        }
        paintAndSnapshot(panel, mode);
        fireClick(panel, r.x + r.width / 2, r.y + r.height / 2);
        int left = (Integer) get(panel, "overlay");
        boolean ok = left == 0;
        if (!ok) {
            fails++;
        }
        System.out.println("  " + (ok ? "[OK]   " : "[FAIL] ") + "真实点击 " + id + " -> overlay=" + left);
    }

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        LiuYaoCore.Chart chart = LiuYaoCore.chart(java.time.LocalDateTime.of(2026, 12, 11, 16, 59),
                new int[]{6, 7, 7, 7, 7, 7});

        String[][] expect = {
                {},
                {},
                {"expPng", "expTxt", "expMd", "expHtml", "expCopy", "expPrint", "ovClose"},
                {"hisAll", "hisClear", "hisUp", "hisDown", "hisClose", "ovClose"},
                {"detYong", "detClose", "ovClose"},
                {"setFu", "setKong", "setDay", "setPo", "setTomb", "setNote", "setClose", "ovClose"},
                {"hx0_0", "hx7_7", "ovClose"}
        };

        for (int mode = 2; mode <= 6; mode++) {
            LiuYaoApp.ChartPanel panel = new LiuYaoApp.ChartPanel(chart, false, true, true, true, true, true);
            set(panel, "detailPos", 3);
            set(panel, "yongPos", 3);
            set(panel, "history", LiuYaoHistory.load());
            Map<String, Rectangle> map = paintAndSnapshot(panel, mode);
            List<String> keys = new ArrayList<>(map.keySet());
            System.out.println("overlay=" + mode + " 命中区域 " + keys.size() + " 个: " + keys);

            for (String want : expect[mode]) {
                expect(map, want);
            }

            // 同一弹层里命中区 id 重复会让先注册的按钮点不到（注册次数应等于去重后的个数）
            int regs = (Integer) get(panel, "overlayRegCount");
            boolean noDup = regs == map.size();
            if (!noDup) {
                fails++;
            }
            System.out.println("  " + (noDup ? "[OK]   " : "[FAIL] ") + "命中区无重复 id（注册 " + regs + " / 去重 " + map.size() + "）");

            for (String closeId : new String[]{"ovClose", "detClose", "hisClose", "setClose"}) {
                if (map.containsKey(closeId)) {
                    clickAndExpectClose(panel, map, closeId, mode);
                }
            }

            if (mode == 4) {
                Rectangle r = map.get("detYong");
                if (r != null) {
                    paintAndSnapshot(panel, 4);
                    int before = (Integer) get(panel, "yongPos");
                    fireClick(panel, r.x + r.width / 2, r.y + r.height / 2);
                    int after = (Integer) get(panel, "yongPos");
                    boolean ok = after != before;
                    if (!ok) {
                        fails++;
                    }
                    System.out.println("  " + (ok ? "[OK]   " : "[FAIL] ") + "真实点击 定用神: 用神 " + before + " -> " + after);
                }
            }
            if (mode == 3) {
                Rectangle r = map.get("his0");
                if (r != null) {
                    paintAndSnapshot(panel, 3);
                    fireClick(panel, r.x + r.width / 2, r.y + r.height / 2);
                    int after = (Integer) get(panel, "overlay");
                    boolean ok = after == 0;
                    if (!ok) {
                        fails++;
                    }
                    System.out.println("  " + (ok ? "[OK]   " : "[FAIL] ") + "真实点击 历史首条 -> overlay=" + after);
                }
                Rectangle up = map.get("hisUp");
                if (up != null) {
                    paintAndSnapshot(panel, 3);
                    set(panel, "historyOffset", 1);
                    paintAndSnapshot(panel, 3);
                    fireClick(panel, up.x + up.width / 2, up.y + up.height / 2);
                    int off = (Integer) get(panel, "historyOffset");
                    boolean ok = off == 0;
                    if (!ok) {
                        fails++;
                    }
                    System.out.println("  " + (ok ? "[OK]   " : "[FAIL] ") + "真实点击 ↑ : historyOffset=1 -> " + off);
                }
            }
            if (mode == 2) {
                Rectangle r = map.get("expCopy");
                if (r != null) {
                    paintAndSnapshot(panel, 2);
                    fireClick(panel, r.x + r.width / 2, r.y + r.height / 2);
                    String toast = (String) get(panel, "toast");
                    boolean ok = toast != null && !toast.isEmpty();
                    if (!ok) {
                        fails++;
                    }
                    System.out.println("  " + (ok ? "[OK]   " : "[FAIL] ") + "真实点击 复制文字盘 -> toast=" + toast);
                }
            }
        }
        System.out.println(fails == 0 ? "ALL OVERLAY TESTS OK" : ("FAILS = " + fails));
    }

    /** 真实派发一次按下 + 单击（AWT 事件分发路径与鼠标操作一致）。 */
    static void fireClick(java.awt.Component c, int x, int y) {
        long now = System.currentTimeMillis();
        c.dispatchEvent(new java.awt.event.MouseEvent(c, java.awt.event.MouseEvent.MOUSE_PRESSED, now,
                java.awt.event.InputEvent.BUTTON1_DOWN_MASK, x, y, 1, false, java.awt.event.MouseEvent.BUTTON1));
        c.dispatchEvent(new java.awt.event.MouseEvent(c, java.awt.event.MouseEvent.MOUSE_CLICKED, now + 10,
                java.awt.event.InputEvent.BUTTON1_DOWN_MASK, x, y, 1, false, java.awt.event.MouseEvent.BUTTON1));
    }
}
