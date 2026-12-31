/*
 * Decompiled with CFR 0.152.
 */
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.Point;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.datatransfer.StringSelection;
import java.awt.print.Printable;
import java.awt.print.PrinterException;
import java.awt.print.PrinterJob;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.RenderedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import javax.imageio.ImageIO;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;

public class LiuYaoApp {
    /** 版本号：每次修改递增末位（v0.0.N），显示在标题下方。 */
    public static final String VERSION = "v0.0.39";
    static final int DESIGN_W = 1440;
    static final int DESIGN_H = 960;
    static final int[] SAMPLE_CAST = new int[]{6, 7, 7, 7, 7, 7};
    /** 八宫生成：本宫/一世…归魂 的异或掩码。 */
    static final int[] BIAN_MASK = {0, 1, 3, 7, 15, 31, 23, 16};

    public static void main(String[] stringArray) throws Exception {
        // 导出铜钱图片：--export-coins <目录> [--size 1024]
        for (int n = 0; n < stringArray.length - 1; ++n) {
            if (!"--export-coins".equals(stringArray[n])) {
                continue;
            }
            String string = stringArray[n + 1];
            int n2 = 1024;
            for (int k = n + 2; k < stringArray.length - 1; ++k) {
                if ("--size".equals(stringArray[k])) {
                    n2 = Integer.parseInt(stringArray[k + 1]);
                }
            }
            ChartPanel.exportCoins(new java.io.File(string), n2);
            System.out.println("已导出铜钱图片: " + string + "（" + n2 + "px）");
            return;
        }
        Options options = Options.parse(stringArray);
        if (options.help) {
            LiuYaoApp.printHelp();
            return;
        }
        LocalDateTime localDateTime = options.time != null ? options.time : LocalDateTime.now().withSecond(0).withNano(0);
        int[] nArray = options.cast != null ? options.cast : SAMPLE_CAST;
        LiuYaoCore.Chart chart = LiuYaoCore.chart(localDateTime, nArray);
        int yongPos = LiuYaoApp.yongPosOf(chart, options.yongRel);
        if (options.record) {
            LiuYaoHistory.record(chart, null);
            System.out.println("已记入历史: " + LiuYaoHistory.file().getAbsolutePath());
        }
        if (options.exportPath != null) {
            File file = new File(options.exportPath);
            String string = file.getName().toLowerCase(Locale.ROOT);
            LiuYaoAux.Analysis analysis = new LiuYaoAux.Analysis(chart, yongPos);
            String string2 = string.endsWith(".md") ? LiuYaoText.markdown(chart, analysis)
                    : (string.endsWith(".html") || string.endsWith(".htm") ? LiuYaoText.html(chart, analysis)
                    : LiuYaoText.plain(chart, analysis));
            Files.write(file.toPath(), string2.getBytes(StandardCharsets.UTF_8));
            System.out.println("已导出: " + file.getAbsolutePath());
        }
        if (options.text || options.detail) {
            System.out.println(options.detail
                    ? LiuYaoText.plain(chart, new LiuYaoAux.Analysis(chart, yongPos), options.question)
                    : chart.summaryText());
        }
        if (options.renderPath != null) {
            System.setProperty("java.awt.headless", "true");
            if (options.question != null) {
                System.setProperty("liuyao.question", options.question);
            }
            File file = new File(options.renderPath);
            LiuYaoApp.writePng(chart, false, true, true, true, true, true, yongPos,
                    !options.noNotes, file, options.scale);
            System.out.println("已生成图片: " + file.getAbsolutePath());
            return;
        }
        if (options.text || options.detail) {
            return;
        }
        if (options.record || options.exportPath != null) {
            return;
        }
        System.setProperty("java.awt.headless", "false");
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            }
            catch (Exception exception) {
                // empty catch block
            }
            double d = LiuYaoApp.guiScale();
            ChartPanel chartPanel = new ChartPanel(chart, true, true, true, true, true, true);
            chartPanel.yongPos = yongPos;
            chartPanel.syncAuxFlags();
            chartPanel.analysis = new LiuYaoAux.Analysis(chart, yongPos);
            chartPanel.question = options.question == null ? "" : options.question;
            chartPanel.view = Boolean.getBoolean("liuyao.chart") || System.getProperty("liuyao.demo") != null ? 1 : 0;
            chartPanel.layoutEntryInputs();
            int n = (int)Math.round(1440.0 * d);
            int n2 = (int)Math.round(960.0 * d);
            chartPanel.setPreferredSize(new Dimension(n, n2));
            JFrame jFrame = new JFrame("六爻排盘 · 纳甲");
            jFrame.setDefaultCloseOperation(0);
            jFrame.addWindowListener(new java.awt.event.WindowAdapter() {
                @Override
                public void windowClosing(java.awt.event.WindowEvent windowEvent) {
                    if (chartPanel.confirmExit()) {
                        System.exit(0);
                    }
                }
            });
            jFrame.setIconImage(ChartPanel.icon());
            jFrame.setContentPane(chartPanel);
            jFrame.pack();
            jFrame.setResizable(true);
            jFrame.setMinimumSize(new Dimension(1368, 912));
            jFrame.setLocationRelativeTo(null);
            if (Boolean.getBoolean("liuyao.ontop")) { jFrame.setAlwaysOnTop(true); }
            chartPanel.ensureLocalServer();
            chartPanel.registerOpenWith();
            jFrame.setVisible(true);
            try {

                Integer startOverlay = Integer.getInteger("liuyao.startOverlay");
                if (startOverlay != null && startOverlay.intValue() == 7) {
                    chartPanel.openComment();
                } else if (startOverlay != null && startOverlay.intValue() > 0) {
                    chartPanel.openOverlay(startOverlay.intValue());
                }
            } catch (Exception ignored) { }
            // 用足屏幕：最大化后缩放比更大，字更清楚（窗口较小的屏幕尤其明显）
            try {
                jFrame.setExtendedState(jFrame.getExtendedState() | 6);
            }
            catch (Exception exception) {
                // 忽略：某些无头/受限环境不支持最大化
            }

            // 启动时校验登录 token（未登录 → 只能仅排盘）
            if (!chartPanel.authToken.isEmpty()) {
                chartPanel.applyAvatar("");
                final ChartPanel cp = chartPanel;
                Thread t = new Thread(() -> {
                    java.util.Map<String, String> r = LiuYaoAuth.me(cp.authToken);
                    javax.swing.SwingUtilities.invokeLater(() -> cp.onAuthChecked(r));
                }, "liuyao-auth");
                t.setDaemon(true);
                t.start();
            } else {
                chartPanel.loggedIn = false;
                chartPanel.chartOnly = true;
                boolean prompted = "true".equals(LiuYaoApp.loadSettings().getProperty("authPrompted", "false"));
                if (!prompted) {
                    javax.swing.SwingUtilities.invokeLater(() -> chartPanel.showStartupAuth());
                } else {
                    chartPanel.showToast("未登录：当前仅排盘（点右上角头像可登录 / 注册）");
                }
            }
            // 启动时后台检查更新（失败/无网络静默忽略）；可用 -Dliuyao.noupdate=true 关闭
            if (!Boolean.getBoolean("liuyao.noupdate") && chartPanel.autoUpdate && System.getProperty("liuyao.demo") == null) {
                try {
                    chartPanel.checkUpdate(false);
                } catch (Exception ignored) { }
            }
            if (options.openFile != null) {
                final java.io.File openFile = new java.io.File(options.openFile);
                javax.swing.SwingUtilities.invokeLater(() -> chartPanel.openExportedFile(openFile));
            }
            String string = System.getProperty("liuyao.demo");
            if (string != null) {
                int n3 = Integer.parseInt(string.trim());
                String string2 = System.getProperty("liuyao.demo.pos");
                if (string2 != null) {
                    chartPanel.detailPos = Integer.parseInt(string2.trim());
                }
                if (n3 == 3) {
                    chartPanel.history = LiuYaoHistory.load();
                }
                chartPanel.overlay = n3 == 9 ? 0 : n3;
                if (n3 == 9) {
                    chartPanel.view = 0;
                    chartPanel.layoutEntryInputs();
                    chartPanel.method = 1;
                }
                chartPanel.repaint();
            }
        });
    }

    /** 用户设置文件（与历史记录同目录，绿色版随程序走）。 */
    static java.io.File settingsFile() {
        java.io.File dir = LiuYaoHistory.file().getParentFile();
        return new java.io.File(dir, "settings.properties");
    }

    /** 读取设置文件（所有键）。 */
    static java.util.Properties loadSettings() {
        java.util.Properties p = new java.util.Properties();
        try {
            java.io.File file = settingsFile();
            if (file.isFile()) {
                try (java.io.Reader r = java.nio.file.Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
                    p.load(r);
                }
            }
        } catch (Exception ignored) { }
        return p;
    }

    static void storeSettings(java.util.Properties p) {
        try {
            java.io.File file = settingsFile();
            java.io.File dir = file.getParentFile();
            if (dir != null && !dir.exists()) {
                dir.mkdirs();
            }
            try (java.io.Writer w = java.nio.file.Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8)) {
                p.store(w, "liuyao settings");
            }
        } catch (Exception ignored) { }
    }

    /** 是否启动时自动检查更新（默认开）。 */
    static boolean loadAutoUpdatePref() {
        return !"false".equalsIgnoreCase(loadSettings().getProperty("autoUpdate", "true").trim());
    }

    static void saveAutoUpdatePref(boolean on) {
        java.util.Properties p = loadSettings();
        p.setProperty("autoUpdate", on ? "true" : "false");
        storeSettings(p);
    }

    /** 用户标识（登录/训练数据归属准备，默认取系统用户名）。 */
    static String loadUserPref() {
        String u = loadSettings().getProperty("user", "").trim();
        if (u.isEmpty()) {
            u = System.getProperty("user.name", "user");
        }
        return u;
    }

    static void saveUserPref(String user) {
        java.util.Properties p = loadSettings();
        p.setProperty("user", user == null ? "" : user.trim());
        storeSettings(p);
    }

    /** 仅排盘：不填档案信息，姓名/问题不强制，禁止表格导出。 */
    static boolean loadChartOnlyPref() {
        return "true".equalsIgnoreCase(loadSettings().getProperty("chartOnly", "false").trim());
    }

    static void saveChartOnlyPref(boolean on) {
        java.util.Properties p = loadSettings();
        p.setProperty("chartOnly", on ? "true" : "false");
        storeSettings(p);
    }

    private static double guiScale() {
        try {
            Dimension dimension = Toolkit.getDefaultToolkit().getScreenSize();
            double d = ((double)dimension.width - 80.0) / 1440.0;
            double d2 = ((double)dimension.height - 120.0) / 960.0;
            return Math.max(0.78, Math.min(1.0, Math.min(d, d2)));
        }
        catch (Exception exception) {
            return 1.0;
        }
    }

    private static void printHelp() {
        System.out.println("六爻排盘 " + LiuYaoApp.VERSION + " · Java Swing\n\n图形界面（启动即起卦页）:\n  java LiuYaoApp\n\n导出 PNG（盘面）:\n  java LiuYaoApp --render out.png [--datetime \"2026-12-06 15:04\"] [--cast 6,7,7,7,7,7] [--scale 2] [--yong 官] [--question \"所问之事\"]\n\n仅打印文字盘:\n  java LiuYaoApp --text [--datetime ...] [--cast ...]\n\n打印完整断卦文字盘（含逐爻详断）:\n  java LiuYaoApp --detail [--yong 财] [--datetime ...] [--cast ...]\n\n--cast 从初爻到上爻，取值 6/7/8/9（老阴/少阳/少阴/老阳），也可写成 677777。\n--yong 用神：父母/兄弟/子孙/妻财/官鬼，可简写 父/兄/子/财/官，none 为关闭（取该类第一个爻）。\n--question 占问之事，会写进导出的文字盘。\n");
    }

    /** 竖版分享卡（参考「易师汇」样式）：标题 + 卦主/性别/占问/干支/编码 + 六爻 + 伏神 + 解评。 */
    static void writeShareCard(LiuYaoCore.Chart chart, LiuYaoAux.Analysis a, String question, String hostName,
                               String hostGender, String comment, int yongPos, boolean yongFu, File file, double d) throws IOException {
        Color INK = ChartPanel.INK;
        Color MUTED = ChartPanel.MUTED;
        Color CINNABAR = ChartPanel.CINNABAR;
        Color[] ELEMENT_COLORS = ChartPanel.ELEMENT_COLORS;
        int W = 900;
        int H = 1360;
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage((int) (W * d), (int) (H * d), 2);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.scale(d, d);

        // 背景
        g.setColor(new Color(248, 243, 232));
        g.fillRect(0, 0, W, H);
        g.setColor(new Color(255, 253, 248));
        g.fillRoundRect(24, 24, W - 48, H - 48, 18, 18);
        g.setColor(new Color(223, 209, 187));
        g.setStroke(new BasicStroke(1.2f));
        g.drawRoundRect(24, 24, W - 48, H - 48, 18, 18);

        // 标题
        ChartPanel.textCenter(g, "六爻排盘", W / 2.0f, 78, ChartPanel.display(34.0f), INK);
        ChartPanel.textCenter(g, "本卦 " + chart.ben.name + (chart.hasMoving ? "　→　变卦 " + chart.bian.name : ""),
                W / 2.0f, 110, ChartPanel.body(15.0f), MUTED);

        // 信息区
        int y = 150;
        y = metaLine(g, "卦主", (hostName == null || hostName.isEmpty() ? "未填写" : hostName) + "　" + hostGender, y);
        y = metaLine(g, "占问", (question == null || question.isEmpty() ? "（未填写）" : question), y);
        y = metaLine(g, "起卦", chart.time.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                + "　" + LiuYaoCore.weekday(chart.time), y);
        y = metaLine(g, "干支", chart.pillars.year.text() + "年 " + chart.pillars.month.text() + "月 "
                + chart.pillars.day.text() + "日 " + chart.pillars.hour.text() + "时　旬空 " + chart.xunKong, y);
        y = metaLine(g, "编码", LiuYaoCore.chartCode(chart) + LiuYaoCore.yongCode(yongPos)
                + "　保存 " + LiuYaoText.saveTime(), y);

        g.setColor(new Color(223, 209, 187));
        g.setStroke(new BasicStroke(1.0f));
        g.drawLine(60, y + 12, W - 60, y + 12);
        y += 40;

        // 表头
        int xShen = 60;
        int xBen = 190;
        int xBian = 560;
        g.setColor(new Color(160, 146, 125));
        ChartPanel.spacedText(g, "六神", xShen, y, ChartPanel.body(13.0f), new Color(150, 136, 116), 1.0f);
        ChartPanel.spacedText(g, "本卦", xBen, y, ChartPanel.body(13.0f), new Color(150, 136, 116), 1.0f);
        ChartPanel.spacedText(g, "变卦", xBian, y, ChartPanel.body(13.0f), new Color(150, 136, 116), 1.0f);
        y += 24;

        // 六爻
        int rowH = 84;
        for (int i = 5; i >= 0; i--) {
            LiuYaoCore.Row r = chart.rows.get(i);
            int pos = i + 1;
            boolean isYong = yongPos == pos;
            if (isYong) {
                g.setColor(new Color(178, 58, 47, 16));
                g.fillRoundRect(48, y - 30, W - 96, rowH - 6, 10, 10);
                if (a.fuYong) {
                    // 伏神为用：标记在伏神行
                    g.setColor(new Color(178, 58, 47, 160));
                    g.setStroke(new BasicStroke(1.2f));
                    g.drawRoundRect(48, y - 30, W - 96, rowH - 6, 10, 10);
                }
            }
            ChartPanel.text(g, r.shen, xShen, y + 8, ChartPanel.body(15.0f), INK);

            // 本卦：六亲 + 纳甲 + 爻
            ChartPanel.text(g, r.relation, xBen, y + 8, ChartPanel.bodyBold(17.0f), ELEMENT_COLORS[r.naJia.element]);
            ChartPanel.text(g, r.naJia.textWithElement(), xBen + 62, y + 6, ChartPanel.body(15.0f), ELEMENT_COLORS[r.naJia.element]);
            drawShareYao(g, xBen + 140, y, 120, r.yang, r.moving);
            String mark = "";
            if (pos == chart.ben.shi) {
                mark = "世";
            } else if (pos == chart.ben.ying) {
                mark = "应";
            }
            if (r.moving) {
                mark = mark + (r.yang ? "○" : "×");
            }
            if (!mark.isEmpty()) {
                ChartPanel.text(g, mark, xBen + 268, y + 8, ChartPanel.body(13.0f), CINNABAR);
            }
            // 伏神
            if (!r.fuShen.isEmpty()) {
                LiuYaoCore.FuShen fu = r.fuShen.get(i == pos - 1 ? 0 : 0);
                boolean fuIsYong = a.fuYong && isYong;
                ChartPanel.text(g, "伏 " + fu.relation + " " + fu.naJia + fu.elementName, xBen + 28, y + 34,
                        ChartPanel.body(12.0f), fuIsYong ? CINNABAR : new Color(139, 122, 98));
            }
            // 变卦
            if (r.moving) {
                ChartPanel.text(g, r.bianRelation, xBian, y + 8, ChartPanel.bodyBold(16.0f), ELEMENT_COLORS[r.bianNaJia.element]);
                ChartPanel.text(g, r.bianNaJia.textWithElement(), xBian + 60, y + 6, ChartPanel.body(14.0f), ELEMENT_COLORS[r.bianNaJia.element]);
                drawShareYao(g, xBian + 136, y, 120, r.bianYang, false);
            }
            y += rowH;
        }

        // 卦级 / 用神 / 解评
        g.setColor(new Color(223, 209, 187));
        g.drawLine(60, y, W - 60, y);
        y += 34;
        ChartPanel.text(g, a.guaTi + "　" + a.shiYing, 60, y, ChartPanel.body(13.0f), MUTED);
        y += 28;
        ChartPanel.text(g, "用神：" + (a.yongText == null || a.yongText.isEmpty() ? "未定" : a.yongText), 60, y, ChartPanel.body(13.0f), CINNABAR);
        y += 34;
        if (comment != null && !comment.trim().isEmpty()) {
            ChartPanel.text(g, "解评", 60, y, ChartPanel.body(14.0f), INK);
            y += 26;
            for (String line : ChartPanel.wrap(g, comment.trim(), W - 120.0f, ChartPanel.body(13.5f))) {
                ChartPanel.text(g, line, 60, y, ChartPanel.body(13.5f), INK);
                y += 26;
                if (y > H - 70) {
                    break;
                }
            }
        }
        ChartPanel.textCenter(g, "由「六爻排盘」生成", W / 2.0f, H - 48, ChartPanel.body(11.0f), new Color(169, 155, 135));

        g.dispose();
        File parent = file.getAbsoluteFile().getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("无法创建目录: " + parent);
        }
        javax.imageio.ImageIO.write(img, "png", file);
    }

    private static int metaLine(Graphics2D g, String label, String value, int y) {
        ChartPanel.text(g, label, 60, y, ChartPanel.bodyBold(15.0f), new Color(120, 108, 92));
        ChartPanel.text(g, value == null ? "" : value, 140, y, ChartPanel.body(15.0f), ChartPanel.INK);
        return y + 34;
    }

    private static void drawShareYao(Graphics2D g, float x, float yTop, float w, boolean yang, boolean moving) {
        float y = yTop - 8;
        g.setColor(moving ? new Color(178, 58, 47) : new Color(42, 37, 31));
        if (yang) {
            g.fillRoundRect((int) x, (int) y, (int) w, 12, 12, 12);
        } else {
            float half = (w - 16) / 2.0f;
            g.fillRoundRect((int) x, (int) y, (int) half, 12, 12, 12);
            g.fillRoundRect((int) (x + half + 16), (int) y, (int) half, 12, 12, 12);
        }
    }
    static void writePng(LiuYaoCore.Chart chart, boolean bl, boolean bl2, boolean bl3, boolean bl4, boolean bl5, boolean bl6, int yongPos, boolean notes, File file, double d) throws IOException {
        ChartPanel chartPanel = new ChartPanel(chart, bl, bl2, bl3, bl4, bl5, bl6);
        chartPanel.yongPos = yongPos;
        chartPanel.showNotes = notes;
        chartPanel.view = Integer.getInteger("liuyao.renderView", 1);
        chartPanel.question = System.getProperty("liuyao.question", "");
        chartPanel.hostName = System.getProperty("liuyao.host", "");
        chartPanel.male = !"女".equals(System.getProperty("liuyao.gender", "男"));
        chartPanel.method = Integer.getInteger("liuyao.renderMethod", 0);
        chartPanel.benBits = Integer.getInteger("liuyao.renderBen", -1);
        chartPanel.bianBits = Integer.getInteger("liuyao.renderBian", -1);
        chartPanel.overlay = Integer.getInteger("liuyao.renderOverlay", 0);
        chartPanel.dictDetailIndex = Integer.getInteger("liuyao.renderDictDetail", -1);
        int n6 = Integer.getInteger("liuyao.renderOnline", 0);
        if (n6 > 0) {
            chartPanel.onlineValues = new int[]{9, 8, 7, 6, 8, 7};
            chartPanel.onlineCount = n6;
        }
        chartPanel.analysis = new LiuYaoAux.Analysis(chart, yongPos);
        chartPanel.setSize(1440, 960);
        // 导出图片时隐藏真实输入组件，改由绘制层补画文字
        if (chartPanel.chartQuestionInput != null) {
            chartPanel.chartQuestionInput.setVisible(false);
        }
        if (chartPanel.questionInput != null) {
            chartPanel.questionInput.setVisible(false);
        }
        chartPanel.rendering = true;
        if (Boolean.getBoolean("liuyao.renderShaking")) {
            chartPanel.onlineShaking = true;
            chartPanel.onlineAnimFrame = 1;
        }
        if (Integer.getInteger("liuyao.renderPicker", 0) == 1) {
            chartPanel.pickerOpen = true;
            chartPanel.pickerTime = chart.time;
        }
        int n = (int)Math.round(1440.0 * d);
        int n2 = (int)Math.round(960.0 * d);
        BufferedImage bufferedImage = new BufferedImage(n, n2, 1);
        Graphics2D graphics2D = bufferedImage.createGraphics();
        graphics2D.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics2D.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        graphics2D.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        graphics2D.scale(d, d);
        chartPanel.paint(graphics2D);
        graphics2D.dispose();
        File file2 = file.getAbsoluteFile().getParentFile();
        if (file2 != null && !file2.exists() && !file2.mkdirs()) {
            throw new IOException("无法创建目录: " + file2);
        }
        ImageIO.write((RenderedImage)bufferedImage, "png", file);
    }

    static LocalDateTime parseDateTime(String string) {
        String string2 = string.trim().replace(' ', 'T');
        try {
            if (string2.length() == 10) {
                return LocalDate.parse(string2).atTime(12, 0);
            }
            if (string2.length() == 16) {
                return LocalDateTime.parse(string2, DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"));
            }
            return LocalDateTime.parse(string2);
        }
        catch (DateTimeParseException dateTimeParseException) {
            throw new IllegalArgumentException("时间格式应为 yyyy-MM-dd HH:mm: " + string, dateTimeParseException);
        }
    }

    static LocalDateTime parseFlexibleDateTime(String string) {
        String string2 = string.trim().replace('.', '-').replace('/', '-');
        if (string2.isEmpty()) {
            throw new IllegalArgumentException("empty datetime");
        }
        String[] stringArray = string2.split("[ T]+");
        String[] stringArray2 = stringArray[0].split("-");
        if (stringArray2.length != 3) {
            throw new IllegalArgumentException("date format");
        }
        int n = Integer.parseInt(stringArray2[0].trim());
        int n2 = Integer.parseInt(stringArray2[1].trim());
        int n3 = Integer.parseInt(stringArray2[2].trim());
        LocalDate localDate = LocalDate.of(n, n2, n3);
        if (stringArray.length == 1) {
            return localDate.atTime(12, 0);
        }
        String[] stringArray3 = stringArray[1].split(":");
        if (stringArray3.length < 2) {
            throw new IllegalArgumentException("time format");
        }
        int n4 = Integer.parseInt(stringArray3[0].trim());
        int n5 = Integer.parseInt(stringArray3[1].trim());
        return localDate.atTime(n4, n5);
    }

    static int[] parseCast(String string) {
        String string2 = string.trim();
        ArrayList<Integer> arrayList = new ArrayList<Integer>();
        if (string2.contains(",") || string2.contains(" ") || string2.contains("-")) {
            for (String string3 : string2.split("[,\uff0c\\s-]+")) {
                if (string3.isBlank()) continue;
                arrayList.add(Integer.parseInt(string3.trim()));
            }
        } else {
            for (int i = 0; i < string2.length(); ++i) {
                char c = string2.charAt(i);
                if (!Character.isDigit(c)) continue;
                arrayList.add(c - 48);
            }
        }
        if (arrayList.size() != 6) {
            throw new IllegalArgumentException("--cast 需要 6 个爻值（初爻到上爻）: " + string);
        }
        int[] objectArray = new int[6];
        for (int i = 0; i < 6; ++i) {
            int n = (Integer)arrayList.get(i);
            if (n < 6 || n > 9) {
                throw new IllegalArgumentException("爻值只能是 6/7/8/9: " + n);
            }
            objectArray[i] = n;
        }
        return objectArray;
    }

    /** 用神参数解析：父/父母、兄/兄弟、子/子孙、财/妻财、官/官鬼、none/关。 */
    static int parseYong(String string) {
        String string2 = string.trim();
        if (string2.isEmpty() || string2.equals("none") || string2.equals("关")) {
            return -1;
        }
        String[] stringArray = {"父母", "兄弟", "子孙", "妻财", "官鬼"};
        for (int i = 0; i < stringArray.length; ++i) {
            if (stringArray[i].equals(string2) || stringArray[i].contains(string2)) {
                return i;
            }
        }
        try {
            int n = Integer.parseInt(string2);
            if (n >= 0 && n <= 4) {
                return n;
            }
        }
        catch (NumberFormatException numberFormatException) {
            // 落空视为未选
        }
        throw new IllegalArgumentException("--yong 只接受 父母/兄弟/子孙/妻财/官鬼 或 none: " + string);
    }

    /** 先天八卦数（乾1 兑2 离3 震4 巽5 坎6 艮7 坤8）→ 内部三爻位图。 */
    static final int[] NATIVE_TO_BITS = new int[]{7, 3, 5, 1, 6, 2, 4, 0};

    /** 由上下卦（先天数 1..8）与动爻位（1..6）生成六爻值。 */
    static int[] valuesOfTrigrams(int n, int n2, int n3) {
        int n4 = LiuYaoApp.NATIVE_TO_BITS[Math.floorMod(n - 1, 8)];
        int n5 = LiuYaoApp.NATIVE_TO_BITS[Math.floorMod(n2 - 1, 8)];
        int[] nArray = new int[6];
        for (int i = 0; i < 3; ++i) {
            nArray[i] = (n5 >> i & 1) == 1 ? 7 : 8;
        }
        for (int i = 0; i < 3; ++i) {
            nArray[3 + i] = (n4 >> i & 1) == 1 ? 7 : 8;
        }
        int n6 = Math.max(1, Math.min(6, n3));
        nArray[n6 - 1] = nArray[n6 - 1] == 7 ? 9 : 6;
        return nArray;
    }

    /** 时间起卦：年支数 + 月 + 日 取上卦，再加时支数 取下卦与动爻。 */
    static int[] timeCast(LocalDateTime localDateTime) {
        LiuYaoCore.FourPillars fourPillars = LiuYaoCore.FourPillars.of(localDateTime);
        int n = fourPillars.year.branch + 1 + localDateTime.getMonthValue() + localDateTime.getDayOfMonth();
        int n2 = n + fourPillars.hour.branch + 1;
        int n3 = n % 8 == 0 ? 8 : n % 8;
        int n4 = n2 % 8 == 0 ? 8 : n2 % 8;
        int n5 = n2 % 6 == 0 ? 6 : n2 % 6;
        return LiuYaoApp.valuesOfTrigrams(n3, n4, n5);
    }

    /** 摇一爻：三枚铜钱，正面数 0..3 → 6/7/8/9。 */
    static int tossOne() {
        int n = 0;
        for (int i = 0; i < 3; ++i) {
            if (ThreadLocalRandom.current().nextBoolean()) {
                ++n;
            }
        }
        return 6 + n;
    }

    /** 电脑排盘：一次摇满六爻。 */
    static int[] tossAll() {
        int[] nArray = new int[6];
        for (int i = 0; i < 6; ++i) {
            nArray[i] = LiuYaoApp.tossOne();
        }
        return nArray;
    }

    /** 卦名起卦：本卦与变卦逐爻比对，不同者为动爻（老阴/老阳）。 */
    static int[] valuesOfHexagrams(int ben, int bian) {
        int target = bian >= 0 ? bian : ben;
        int[] nArray = new int[6];
        for (int i = 0; i < 6; ++i) {
            boolean bl = (ben >> i & 1) == 1;
            boolean bl2 = (target >> i & 1) == 1;
            if (bl != bl2) {
                nArray[i] = bl ? 9 : 6;
            } else {
                nArray[i] = bl ? 7 : 8;
            }
        }
        return nArray;
    }
    /** 数字起卦：两数取上下卦，第三数（或两数之和）取动爻。 */
    static int[] numberCast(int n, int n2, int n3) {
        int n4 = Math.floorMod(n, 8) == 0 ? 8 : Math.floorMod(n, 8);
        int n5 = Math.floorMod(n2, 8) == 0 ? 8 : Math.floorMod(n2, 8);
        int n6 = Math.floorMod(n3, 6) == 0 ? 6 : Math.floorMod(n3, 6);
        return LiuYaoApp.valuesOfTrigrams(n4, n5, n6);
    }

    /** 单数起卦：上卦取数，下卦取时辰，动爻取两数之和。 */
    static int[] singleNumberCast(int n, int hourNum) {
        int up = Math.floorMod(n, 8) == 0 ? 8 : Math.floorMod(n, 8);
        int low = Math.floorMod(hourNum, 8) == 0 ? 8 : Math.floorMod(hourNum, 8);
        int moving = Math.floorMod(n + hourNum, 6) == 0 ? 6 : Math.floorMod(n + hourNum, 6);
        return LiuYaoApp.valuesOfTrigrams(up, low, moving);
    }

    /** 六亲下标 → 该六亲所在的第一个爻位（0 表示不上卦）。 */
    static int yongPosOf(LiuYaoCore.Chart chart, int rel) {
        if (rel < 0) {
            return 0;
        }
        for (int i = 0; i < 6; i++) {
            if (LiuYaoAux.relationIndex(chart.rows.get(i).relation) == rel) {
                return i + 1;
            }
        }
        return 0;
    }

    static class Options {
        String renderPath;
        LocalDateTime time;
        int[] cast;
        double scale = 2.0;
        boolean text;
        boolean detail;
        boolean noNotes;
        boolean record;
        String exportPath;
        String question;
        String yong;
        int yongRel = -1;
        boolean help;
        String openFile;

        Options() {
        }

        static Options parse(String[] stringArray) {
            Options options = new Options();
            block17: for (int i = 0; i < stringArray.length; ++i) {
                String string;
                switch (string = stringArray[i]) {
                    case "--render": {
                        options.renderPath = Options.require(stringArray, ++i, "--render");
                        continue block17;
                    }
                    case "--datetime": {
                        options.time = LiuYaoApp.parseDateTime(Options.require(stringArray, ++i, "--datetime"));
                        continue block17;
                    }
                    case "--cast": {
                        options.cast = LiuYaoApp.parseCast(Options.require(stringArray, ++i, "--cast"));
                        continue block17;
                    }
                    case "--scale": {
                        options.scale = Double.parseDouble(Options.require(stringArray, ++i, "--scale"));
                        continue block17;
                    }
                    case "--text": {
                        options.text = true;
                        continue block17;
                    }
                    case "--detail": {
                        options.detail = true;
                        continue block17;
                    }

                    case "--no-notes": {
                        options.noNotes = true;
                        continue block17;
                    }
                    case "--record": {
                        options.record = true;
                        continue block17;
                    }
                    case "--export": {
                        options.exportPath = Options.require(stringArray, ++i, "--export");
                        continue block17;
                    }
                    case "--question": {
                        options.question = Options.require(stringArray, ++i, "--question");
                        continue block17;
                    }
                    case "--yong": {
                        options.yong = Options.require(stringArray, ++i, "--yong");
                        options.yongRel = LiuYaoApp.parseYong(options.yong);
                        continue block17;
                    }
                    case "-h": 
                    case "--help": {
                        options.help = true;
                        continue block17;
                    }
                    default: {
                        if (!string.startsWith("-") && new java.io.File(string).isFile()) {
                            options.openFile = string;
                            continue block17;
                        }
                        throw new IllegalArgumentException("未知参数: " + string + "（用 --help 查看用法）");
                    }
                }
            }
            if (options.scale < 0.5 || options.scale > 4.0) {
                throw new IllegalArgumentException("--scale 建议在 0.5 到 4.0 之间");
            }
            return options;
        }

        private static String require(String[] stringArray, int n, String string) {
            if (n >= stringArray.length) {
                throw new IllegalArgumentException(string + " 缺少参数");
            }
            return stringArray[n];
        }
    }

    static class ChartPanel
    extends JPanel {
        private static final long serialVersionUID = 1L;
        static final Color PAPER = new Color(244, 238, 226);
        static final Color PAPER_LIGHT = new Color(251, 247, 238);
        static final Color CARD = new Color(255, 253, 248, 238);
        static final Color INK = new Color(42, 37, 31);
        static final Color MUTED = new Color(128, 116, 99);
        static final Color FAINT = new Color(169, 155, 135);
        static final Color CINNABAR = new Color(178, 58, 47);
        static final Color CINNABAR_DARK = new Color(141, 43, 36);
        static final Color GOLD = new Color(168, 130, 70);
        static final Color BORDER = new Color(223, 209, 187);
        static final Color[] ELEMENT_COLORS = new Color[]{new Color(63, 111, 78), new Color(178, 58, 47), new Color(168, 116, 44), new Color(125, 107, 56), new Color(47, 95, 122)};
        static final Color[] SHEN_COLORS = new Color[]{new Color(63, 111, 94), new Color(178, 58, 47), new Color(140, 106, 58), new Color(110, 75, 94), new Color(110, 106, 99), new Color(47, 79, 106)};
        static final int PICKER_X = 340;
        static final int PICKER_Y = 200;
        static final int PICKER_W = 760;
        static final int PICKER_H = 530;
        static final int PICKER_INPUT_X = 462;
        static final int PICKER_INPUT_Y = 288;
        static final int PICKER_INPUT_W = 300;
        static final int PICKER_INPUT_H = 38;
        static final int WHEEL_LEFT = 392;
        static final int WHEEL_TOP = 372;
        static final int WHEEL_COL_W = 120;
        static final int WHEEL_COL_GAP = 14;
        static final int WHEEL_H = 232;
        static final int WHEEL_CENTER = 488;
        static final int WHEEL_ROW = 46;
        static final DateTimeFormatter PICKER_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        private static final String BODY_FAMILY;
        private static final String DISPLAY_FAMILY;
        private LiuYaoCore.Chart chart;
        private boolean sample;
        private boolean showFu;
        private boolean showKong;
        private boolean showPo;
        private boolean showDayClash;
        private boolean showTomb;
        private String hovered;
        private String toast = "";
        private long toastUntil;
        private final Map<String, Rectangle> hotspots = new LinkedHashMap<String, Rectangle>();
        private final Map<String, Rectangle> overlayHotspots = new LinkedHashMap<String, Rectangle>();
        private boolean pickerOpen;
        private LocalDateTime pickerTime;
        private String pickerError = "";
        private final JTextField pickerInput;
        private boolean updatingPickerInput;
        private int dragColumn = -1;
        private int dragLastY;
        private int dragAccum;
        // 弹层滚动条（更新日志=1 详解=2 历史=3）
        private int sbKind = 0;
        private int sbX;
        private int sbTrackY;
        private int sbTrackH;
        private int sbThumbY;
        private int sbThumbH;
        private int sbMaxScroll = 0;
        private int sbPage = 1;
        private boolean sbDragging = false;
        private int dragScrollOverlay = 0;
        private int dragScrollLastY = 0;
        private int dragScrollAccum = 0;
        private int sbGrabOffset = 0;
        private int pressX;
        private int pressY;
        // ---- 断卦注解 / 弹层 / 起卦方式 ----
        private LiuYaoAux.Analysis analysis;
        private int yongPos;
        private boolean showNotes = true;
        private boolean showShenSha = false;
        private boolean showRiYueHai = false;
        private boolean showFuFanYin = true;
        private boolean chartLocked = true;
        private boolean showSanHe = true;
        private static final int SETTINGS_TOTAL = 14;
        private static final int SETTINGS_VISIBLE = 8;
        private int settingsScroll = 0;
        private int dictScroll = 0;
        private java.util.List<String> dictDrawn = null;
        private java.util.List<Boolean> dictBold = null;
        private java.util.List<Integer> dictRaw = null;
        private java.util.List<Integer> dictLevel = null;
        private final java.util.Set<Integer> dictCollapsed = new java.util.HashSet<Integer>();
        private int dictDetailIndex = -1;
        private int dictDetailScroll = 0;
        private int calYear = LocalDate.now().getYear();
        private int calMonth = LocalDate.now().getMonthValue();
        private LocalDate calSelected = LocalDate.now();
        private int overlay;
        private int detailPos = 1;
        private java.util.List<LiuYaoHistory.Entry> history;
        private int historyOffset;
        // ---- 起卦页（view=0）----
        private int view;
        private boolean male = true;
        private String question = "";
        private String hostName = "";
        private String hostGender = "";
        private String comment = "";
        private String commentSaved = "";
        private boolean yongFu = false;
        private boolean tombMonthOn = true;
        private int detailMode = 0;      // 0 同页（飞+伏一页，不可切换） · 1 不同页（可切换只看飞/伏）
        private int detailSide = 0;      // 不同页时：0 飞神 · 1 伏神
        private int pendingYongPos = 0;  // 编码起卦带入的用神位，进入盘面时生效
        private boolean autoUpdate = LiuYaoApp.loadAutoUpdatePref();
        private boolean onlineShaking;
        // 档案信息（简道云 表格2 必填项 / 表格1 完整列）
        private static final String[] CATEGORIES = new String[]{"学习", "工作", "爱情", "买卖", "职位", "求财",
                "天气", "关系", "运势", "疾病", "失物", "旅行", "官司", "子女", "大限", "其他"};
        private boolean daiZhan = false;
        private String guaShi = "";
        private String category = "";
        private String fee = "";
        private String contact = "";
        private String extra = "";
        private String verified = "未知";
        private boolean archiveReady = false;
        // 用户系统登录态（token 存 settings.properties）
        private String authToken = LiuYaoApp.loadSettings().getProperty("authToken", "").trim();
        private String authAccount = LiuYaoApp.loadSettings().getProperty("authAccount", "").trim();
        private String authEmail = "";
        private String authPhone = "";
        private String authAvatar = "";
        private java.awt.Image avatarImage = null;
        private boolean loggedIn = !this.authToken.isEmpty();
        private boolean chartOnly = true; // 未登录强制仅排盘；登录校验通过后再按偏好设置
        private int onlineAnimFrame;
        private javax.swing.Timer onlineTimer;
        private int[] coinFaces = new int[]{0, 0, 0};
        private java.util.List<java.awt.Image> shakeFrames;
        private java.util.List<String> changelog = null;
        private int changelogScroll = 0;
        private int changelogVisible = 10;
        private int detailScroll = 0;
        private boolean commentDirty = false;
        private javax.swing.JTextArea commentArea;
        private javax.swing.JScrollPane commentScroll;
        private final JTextField questionInput;
        private final JTextField chartQuestionInput;
        private final JTextField nameInput;
        private final JTextField codeInput;
        private boolean rendering;
        private String entryError = "";
        private LocalDateTime entryTime = LocalDateTime.now().withSecond(0).withNano(0);
        private int method;
        private int[] onlineValues;
        private int onlineCount;
        private int benBits = -1;
        private int bianBits = -1;
        private int namePickTarget;
        private static final int[] BIAN_MASK = {0, 1, 3, 7, 15, 31, 23, 16};
        private static final String[] METHODS = {"电脑排盘", "在线摇卦", "卦名起卦", "手工指定", "编码起卦"};
        private static final String[] METHOD_HINTS = {
            "点击下方按钮直接成卦",
            "点击下方按钮进行摇卦",
            "选好本卦与变卦，按下方按钮成卦",
            "起卦后逐爻点选 6 / 7 / 8 / 9",
            "输入 4 位卦象编码，可加用神位码 a–f"
        };

        private static String pick(Set<String> set, String ... stringArray) {
            for (String string : stringArray) {
                if (!set.contains(string)) continue;
                return string;
            }
            return "SansSerif";
        }

        private static Font body(float f) {
            return new Font(BODY_FAMILY, 0, 12).deriveFont(f);
        }

        private static Font bodyBold(float f) {
            return ChartPanel.body(f).deriveFont(1);
        }

        private static Font display(float f) {
            return new Font(DISPLAY_FAMILY, 0, 12).deriveFont(f);
        }

        static Image icon() {
            BufferedImage bufferedImage = new BufferedImage(64, 64, 2);
            Graphics2D graphics2D = bufferedImage.createGraphics();
            graphics2D.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics2D.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            graphics2D.setColor(CINNABAR);
            graphics2D.fillRoundRect(4, 4, 56, 56, 12, 12);
            graphics2D.setColor(new Color(255, 246, 236, 80));
            graphics2D.setStroke(new BasicStroke(1.0f));
            graphics2D.drawRoundRect(9, 9, 46, 46, 8, 8);
            graphics2D.setFont(ChartPanel.display(30.0f));
            graphics2D.setColor(new Color(255, 247, 237));
            FontMetrics fontMetrics = graphics2D.getFontMetrics();
            String string = "爻";
            graphics2D.drawString(string, (float)(64 - fontMetrics.stringWidth(string)) / 2.0f, (float)(64 - fontMetrics.getHeight()) / 2.0f + (float)fontMetrics.getAscent() - 1.0f);
            graphics2D.dispose();
            return bufferedImage;
        }

        ChartPanel(LiuYaoCore.Chart chart, boolean bl, boolean bl2, boolean bl3, boolean bl4, boolean bl5, boolean bl6) {
            this.chart = chart;
            this.sample = bl;
            this.showFu = bl2;
            this.showKong = bl3;
            this.showPo = bl4;
            this.showDayClash = bl5;
            this.showTomb = bl6;
            this.syncAuxFlags();
            this.analysis = new LiuYaoAux.Analysis(chart, this.yongPos, this.yongFu);
            this.setOpaque(true);
            this.setBackground(PAPER);
            this.setPreferredSize(new Dimension(1440, 960));
            this.setFocusable(true);
            this.setLayout(null);
            this.pickerInput = new JTextField();
            this.pickerInput.setOpaque(false);
            this.pickerInput.setForeground(INK);
            this.pickerInput.setCaretColor(CINNABAR);
            this.pickerInput.setSelectionColor(new Color(178, 58, 47, 55));
            this.pickerInput.setSelectedTextColor(INK);
            this.pickerInput.setFont(ChartPanel.body(15.0f));
            this.pickerInput.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
            this.pickerInput.setVisible(false);
            this.pickerInput.addActionListener(actionEvent -> this.applyPickerInput(true));
            this.questionInput = this.newEntryField();
            this.questionInput.addActionListener(actionEvent -> this.requestFocusInWindow());
            this.questionInput.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                @Override
                public void insertUpdate(javax.swing.event.DocumentEvent documentEvent) {
                    ChartPanel.this.repaint();
                }

                @Override
                public void removeUpdate(javax.swing.event.DocumentEvent documentEvent) {
                    ChartPanel.this.repaint();
                }

                @Override
                public void changedUpdate(javax.swing.event.DocumentEvent documentEvent) {
                    ChartPanel.this.repaint();
                }
            });
            ChartPanel.this.pickerInput.addFocusListener(new FocusAdapter(){

                @Override
                public void focusLost(FocusEvent focusEvent) {
                    if (pickerOpen) {
                        ChartPanel.this.applyPickerInput(false);
                    }
                }
            });
            this.chartQuestionInput = this.newEntryField();
            this.chartQuestionInput.addActionListener(actionEvent -> this.requestFocusInWindow());
            this.chartQuestionInput.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                @Override
                public void insertUpdate(javax.swing.event.DocumentEvent documentEvent) {
                    ChartPanel.this.syncQuestionFromChart();
                }

                @Override
                public void removeUpdate(javax.swing.event.DocumentEvent documentEvent) {
                    ChartPanel.this.syncQuestionFromChart();
                }

                @Override
                public void changedUpdate(javax.swing.event.DocumentEvent documentEvent) {
                    ChartPanel.this.syncQuestionFromChart();
                }
            });
            this.nameInput = this.newEntryField();
            this.nameInput.addActionListener(actionEvent -> this.requestFocusInWindow());
            this.nameInput.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                @Override
                public void insertUpdate(javax.swing.event.DocumentEvent documentEvent) {
                    ChartPanel.this.repaint();
                }

                @Override
                public void removeUpdate(javax.swing.event.DocumentEvent documentEvent) {
                    ChartPanel.this.repaint();
                }

                @Override
                public void changedUpdate(javax.swing.event.DocumentEvent documentEvent) {
                    ChartPanel.this.repaint();
                }
            });
            this.commentArea = new javax.swing.JTextArea();
            this.commentArea.setLineWrap(true);
            this.commentArea.setWrapStyleWord(true);
            this.commentArea.setFont(ChartPanel.body(13.5f));
            this.commentArea.setForeground(INK);
            this.commentArea.setBackground(new Color(255, 253, 248));
            this.commentArea.setCaretColor(CINNABAR);
            this.commentArea.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 10, 8, 10));
            this.commentArea.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                private void changed() {
                    if (ChartPanel.this.overlay == 7) {
                        String cur = ChartPanel.this.commentArea.getText();
                        ChartPanel.this.commentDirty = cur != null && !cur.trim().equals(ChartPanel.this.commentSaved.trim());
                    }
                }

                @Override
                public void insertUpdate(javax.swing.event.DocumentEvent documentEvent) {
                    changed();
                }

                @Override
                public void removeUpdate(javax.swing.event.DocumentEvent documentEvent) {
                    changed();
                }

                @Override
                public void changedUpdate(javax.swing.event.DocumentEvent documentEvent) {
                    changed();
                }
            });
            this.commentScroll = new javax.swing.JScrollPane(this.commentArea);
            this.commentScroll.setBorder(javax.swing.BorderFactory.createLineBorder(new Color(216, 199, 176)));
            this.commentScroll.setVisible(false);
            this.add(this.pickerInput);
            this.add(this.questionInput);
            this.add(this.chartQuestionInput);
            this.add(this.nameInput);
            this.codeInput = this.newEntryField();
            this.codeInput.addActionListener(actionEvent -> this.requestFocusInWindow());
            this.add(this.codeInput);
            this.add(this.commentScroll);
            ChartPanel.this.addComponentListener(new ComponentAdapter(){

                @Override
                public void componentResized(ComponentEvent componentEvent) {
                    ChartPanel.this.layoutPickerInput();
                    ChartPanel.this.layoutEntryInputs();
                }
            });
            ChartPanel.this.addMouseListener(new MouseAdapter(){

                @Override
                public void mouseClicked(MouseEvent mouseEvent) {
                    if (!SwingUtilities.isLeftMouseButton(mouseEvent)) {
                        return;
                    }
                    if (Math.abs(mouseEvent.getX() - pressX) > 4 || Math.abs(mouseEvent.getY() - pressY) > 4) {
                        return;
                    }
                    Point point = ChartPanel.this.designPoint(mouseEvent);
                    String string = ChartPanel.this.hit(point);
                    if (pickerOpen) {
                        if (string == null) {
                            if (!ChartPanel.this.pickerCardRect().contains(point)) {
                                ChartPanel.this.closePicker(false);
                            }
                            return;
                        }
                        if (string.startsWith("wheel")) {
                            ChartPanel.this.wheelClick(string, point);
                            return;
                        }
                        ChartPanel.this.handle(string);
                        return;
                    }
                    if (ChartPanel.this.overlay != 0) {
                        if (string == null) {
                            if (!ChartPanel.this.overlayCardRect().contains(point)) {
                                ChartPanel.this.closeOverlay();
                            }
                            return;
                        }
                        ChartPanel.this.handleOverlay(string);
                        return;
                    }
                    if (string != null) {
                        ChartPanel.this.handle(string);
                    }
                }

                @Override
                public void mousePressed(MouseEvent mouseEvent) {
                    pressX = mouseEvent.getX();
                    pressY = mouseEvent.getY();
                    if (ChartPanel.this.overlay != 0 && SwingUtilities.isLeftMouseButton(mouseEvent)) {
                        Point sp = ChartPanel.this.designPoint(mouseEvent);
                        if (ChartPanel.this.sbHitThumb(sp)) {
                            ChartPanel.this.sbDragging = true;
                            ChartPanel.this.sbGrabOffset = sp.y - ChartPanel.this.sbThumbY;
                            return;
                        }
                        if (ChartPanel.this.overlay == 8 || ChartPanel.this.overlay == 4 || ChartPanel.this.overlay == 3
                                || ChartPanel.this.overlay == 5 || ChartPanel.this.overlay == 9) {
                            ChartPanel.this.dragScrollOverlay = ChartPanel.this.overlay;
                            ChartPanel.this.dragScrollLastY = sp.y;
                            ChartPanel.this.dragScrollAccum = 0;
                        }
                    }
                    if (!pickerOpen || !SwingUtilities.isLeftMouseButton(mouseEvent)) {
                        return;
                    }
                    Point point = ChartPanel.this.designPoint(mouseEvent);
                    int n = ChartPanel.this.wheelColumnAt(point);
                    if (n >= 0) {
                        dragColumn = n;
                        dragLastY = point.y;
                        dragAccum = 0;
                    }
                }

                @Override
                public void mouseReleased(MouseEvent mouseEvent) {
                    dragColumn = -1;
                    dragAccum = 0;
                    ChartPanel.this.dragScrollOverlay = 0;
                    ChartPanel.this.dragScrollAccum = 0;
                    if (ChartPanel.this.sbDragging) {
                        ChartPanel.this.sbDragging = false;
                        ChartPanel.this.repaint();
                    }
                }

                @Override
                public void mouseExited(MouseEvent mouseEvent) {
                    hovered = null;
                    dragColumn = -1;
                    dragAccum = 0;
                    ChartPanel.this.dragScrollOverlay = 0;
                    ChartPanel.this.dragScrollAccum = 0;
                    ChartPanel.this.setCursor(Cursor.getDefaultCursor());
                    ChartPanel.this.repaint();
                }
            });
            ChartPanel.this.addMouseMotionListener(new MouseAdapter(){

                @Override
                public void mouseMoved(MouseEvent mouseEvent) {
                    String string = hovered;
                    hovered = ChartPanel.this.hit(ChartPanel.this.designPoint(mouseEvent));
                    if (hovered == null) {
                        ChartPanel.this.setCursor(Cursor.getDefaultCursor());
                    } else if (hovered.startsWith("wheel")) {
                        ChartPanel.this.setCursor(Cursor.getPredefinedCursor(8));
                    } else {
                        ChartPanel.this.setCursor(Cursor.getPredefinedCursor(12));
                    }
                    if (!Objects.equals(string, hovered)) {
                        ChartPanel.this.repaint();
                    }
                }

                @Override
                public void mouseDragged(MouseEvent mouseEvent) {
                    if (ChartPanel.this.sbDragging && ChartPanel.this.sbKind != 0) {
                        Point sp = ChartPanel.this.designPoint(mouseEvent);
                        int maxThumbY = ChartPanel.this.sbTrackY + ChartPanel.this.sbTrackH - ChartPanel.this.sbThumbH;
                        int ty = Math.max(ChartPanel.this.sbTrackY,
                                Math.min(maxThumbY, sp.y - ChartPanel.this.sbGrabOffset));
                        int range = Math.max(1, ChartPanel.this.sbTrackH - ChartPanel.this.sbThumbH);
                        int val = (int)Math.round((double)(ty - ChartPanel.this.sbTrackY)
                                * ChartPanel.this.sbMaxScroll / range);
                        ChartPanel.this.setScrollValue(val);
                        mouseEvent.consume();
                        return;
                    }
                    if (ChartPanel.this.dragScrollOverlay != 0) {
                        Point dp = ChartPanel.this.designPoint(mouseEvent);
                        ChartPanel.this.dragScrollAccum += dp.y - ChartPanel.this.dragScrollLastY;
                        ChartPanel.this.dragScrollLastY = dp.y;
                        int step = ChartPanel.this.dragScrollOverlay == 3 ? 56
                                : (ChartPanel.this.dragScrollOverlay == 5 ? 34 : 24);
                        while (ChartPanel.this.dragScrollAccum <= -step) {
                            ChartPanel.this.dragScrollBy(ChartPanel.this.dragScrollOverlay, 1);
                            ChartPanel.this.dragScrollAccum += step;
                        }
                        while (ChartPanel.this.dragScrollAccum >= step) {
                            ChartPanel.this.dragScrollBy(ChartPanel.this.dragScrollOverlay, -1);
                            ChartPanel.this.dragScrollAccum -= step;
                        }
                        mouseEvent.consume();
                        return;
                    }
                    if (!pickerOpen || dragColumn < 0) {
                        return;
                    }
                    Point point = ChartPanel.this.designPoint(mouseEvent);
                    int n = point.y - dragLastY;
                    dragLastY = point.y;
                    dragAccum += n;
                    int n2 = 16;
                    while (dragAccum >= n2) {
                        ChartPanel.this.adjustWheel(dragColumn, -1);
                        dragAccum -= n2;
                    }
                    while (dragAccum <= -n2) {
                        ChartPanel.this.adjustWheel(dragColumn, 1);
                        dragAccum += n2;
                    }
                }
            });
            this.addMouseWheelListener(mouseWheelEvent -> {
                if (this.overlay == 5) {
                    this.settingsScroll = Math.max(0, Math.min(Math.max(0, SETTINGS_TOTAL - SETTINGS_VISIBLE),
                            this.settingsScroll + mouseWheelEvent.getWheelRotation()));
                    this.repaint();
                    mouseWheelEvent.consume();
                    return;
                }
                if (this.overlay == 9) {
                    this.dictScroll = Math.max(0, this.dictScroll + mouseWheelEvent.getWheelRotation() * 2);
                    this.repaint();
                    mouseWheelEvent.consume();
                    return;
                }
                if (this.overlay == 8) {
                    this.changelogScroll = Math.max(0, this.changelogScroll + mouseWheelEvent.getWheelRotation() * 3);
                    this.repaint();
                    mouseWheelEvent.consume();
                    return;
                }
                if (this.overlay == 4) {
                    this.detailScroll = Math.max(0, this.detailScroll + mouseWheelEvent.getWheelRotation() * 2);
                    this.repaint();
                    mouseWheelEvent.consume();
                    return;
                }
                if (this.overlay == 3) {
                    int n = mouseWheelEvent.getWheelRotation();
                    this.historyOffset = Math.max(0, this.historyOffset + n);
                    if (this.history != null && this.historyOffset > Math.max(0, this.history.size() - 9)) {
                        this.historyOffset = Math.max(0, this.history.size() - 9);
                    }
                    this.repaint();
                    mouseWheelEvent.consume();
                    return;
                }
                if (!this.pickerOpen) {
                    return;
                }
                int n = this.wheelColumnAt(this.designPoint(mouseWheelEvent));
                if (n >= 0) {
                    this.adjustWheel(n, mouseWheelEvent.getWheelRotation());
                    mouseWheelEvent.consume();
                }
            });
            this.getInputMap(2).put(KeyStroke.getKeyStroke("ESCAPE"), "closePicker");
            ChartPanel.this.getActionMap().put("closePicker", new AbstractAction(){

                @Override
                public void actionPerformed(ActionEvent actionEvent) {
                    if (ChartPanel.this.pickerOpen) {
                        ChartPanel.this.closePicker(false);
                    } else if (ChartPanel.this.overlay != 0) {
                        ChartPanel.this.closeOverlay();
                    }
                }
            });
        }

        /** 通用拖动滚动：1=更新日志，2=详解，3=历史。dir 正数向下滚动。 */
        private void dragScrollBy(int kind, int dir) {
            if (kind == 8) {
                this.changelogScroll = Math.max(0, this.changelogScroll + dir);
            } else if (kind == 4) {
                this.detailScroll = Math.max(0, this.detailScroll + dir);
            } else if (kind == 3) {
                int total = this.history == null ? 0 : this.history.size();
                this.historyOffset = Math.max(0, Math.min(Math.max(0, total - 9), this.historyOffset + dir));
            } else if (kind == 5) {
                this.settingsScroll = Math.max(0, Math.min(Math.max(0, SETTINGS_TOTAL - SETTINGS_VISIBLE),
                        this.settingsScroll + dir));
            } else if (kind == 9) {
                this.dictScroll = Math.max(0, this.dictScroll + dir);
            }
            this.repaint();
        }

        private Point designPoint(MouseEvent mouseEvent) {
            double d = Math.min((double)this.getWidth() / 1440.0, (double)this.getHeight() / 960.0);
            double d2 = ((double)this.getWidth() - 1440.0 * d) / 2.0;
            double d3 = ((double)this.getHeight() - 960.0 * d) / 2.0;
            return new Point((int)Math.round(((double)mouseEvent.getX() - d2) / d), (int)Math.round(((double)mouseEvent.getY() - d3) / d));
        }

        private String hit(Point point) {
            Map<String, Rectangle> map = this.pickerOpen || this.overlay != 0 ? this.overlayHotspots : this.hotspots;
            for (Map.Entry<String, Rectangle> entry : map.entrySet()) {
                if (!entry.getValue().contains(point)) continue;
                return entry.getKey();
            }
            return null;
        }

        private void register(String string, int n, int n2, int n3, int n4) {
            this.hotspots.put(string, new Rectangle(n, n2, n3, n4));
        }

        private int overlayRegCount;

        private void registerOverlay(String string, int n, int n2, int n3, int n4) {
            ++this.overlayRegCount;
            this.overlayHotspots.put(string, new Rectangle(n, n2, n3, n4));
        }

        private void handle(String string) {
            switch (string) {
                case "date": 
                case "time": 
                case "picker": {
                    this.openPicker();
                    break;
                }
                case "today": {
                    this.setTime(LocalDateTime.of(LocalDate.now(), this.chart.time.toLocalTime()));
                    break;
                }
                case "now": {
                    this.setTime(LocalDateTime.now().withSecond(0).withNano(0));
                    break;
                }
                case "settings": {
                    this.openOverlay(5);
                    break;
                }
                case "dict": {
                    this.openOverlay(9);
                    break;
                }
                case "calendar": {
                    this.openOverlay(10);
                    break;
                }
                case "avatarMenu": {
                    if (this.loggedIn) {
                        this.showAccountDialog();
                    } else {
                        this.showAuthDialog(false);
                    }
                    break;
                }
                case "chartLock": {
                    if (this.chartLocked) {
                        this.chartLocked = false;
                        this.showToast("已解锁：点击任一爻修改爻象，改完再点锁定重排");
                    } else {
                        this.chartLocked = true;
                        this.setChart(LiuYaoCore.chart(this.chart.time, this.chart.values), false);
                        this.showToast("已锁定并重排");
                    }
                    this.repaint();
                    break;
                }
                case "comment": {
                    this.openComment();
                    break;
                }
                case "qbar": {
                    if (this.chartQuestionInput != null) {
                        this.chartQuestionInput.setVisible(true);
                        this.chartQuestionInput.requestFocusInWindow();
                    }
                    break;
                }
                case "entryTime": {
                    this.openPicker();
                    break;
                }
                case "entryNow": {
                    this.entryTime = LocalDateTime.now().withSecond(0).withNano(0);
                    this.repaint();
                    break;
                }
                case "backEntry": {
                    // 起新卦：停止摇卦、清空上一卦在入口页的所有输入与选择
                    this.stopShaking();
                    this.onlineValues = null;
                    this.onlineCount = 0;
                    this.coinFaces = new int[]{0, 0, 0};
                    this.benBits = -1;
                    this.bianBits = -1;
                    this.view = 0;
                    this.entryError = "";
                    if (this.questionInput != null) {
                        this.questionInput.setText("");
                    }
                    if (this.nameInput != null) {
                        this.nameInput.setText("");
                    }
                    if (this.codeInput != null) {
                        this.codeInput.setText("");
                    }
                    this.male = true;
                    this.archiveReady = false;
                    this.daiZhan = false;
                    this.guaShi = "";
                    this.category = "";
                    this.fee = "";
                    this.contact = "";
                    this.extra = "";
                    this.verified = "未知";
                    this.layoutEntryInputs();
                    this.repaint();
                    break;
                }
                case "startCast": {
                    this.startCast();
                    break;
                }
                case "export": {
                    this.openOverlay(2);
                    break;
                }
                case "editChart": {
                    this.editChartInfo();
                    break;
                }
                case "history": {
                    this.history = LiuYaoHistory.load();
                    this.historyOffset = 0;
                    this.openOverlay(3);
                    break;
                }
                case "save": {
                    this.save();
                    break;
                }
                case "fu": {
                    this.showFu = !this.showFu;
                    this.repaint();
                    break;
                }
                case "kong": {
                    this.showKong = !this.showKong;
                    this.repaint();
                    break;
                }
                case "po": {
                    this.showPo = !this.showPo;
                    this.repaint();
                    break;
                }
                case "day": {
                    this.showDayClash = !this.showDayClash;
                    this.repaint();
                    break;
                }
                case "tomb": {
                    this.showTomb = !this.showTomb;
                    this.repaint();
                    break;
                }
                case "note": {
                    this.showNotes = !this.showNotes;
                    this.repaint();
                    break;
                }
                case "pickerNow": {
                    this.setPickerTime(LocalDateTime.now().withSecond(0).withNano(0));
                    break;
                }
                case "pickerToday": {
                    this.setPickerTime(LocalDateTime.of(LocalDate.now(), this.pickerTime.toLocalTime()));
                    break;
                }
                case "pickerCancel": 
                case "pickerClose": {
                    this.closePicker(false);
                    break;
                }
                case "pickerOk": {
                    this.closePicker(true);
                    break;
                }
                default: {
                    if (string.startsWith("entryMethod")) {
                        this.stopShaking();
                        this.method = Integer.parseInt(string.substring(11));
                        this.entryError = "";
                        this.onlineValues = null;
                        this.onlineCount = 0;
                        this.coinFaces = new int[]{0, 0, 0};
                        this.layoutEntryInputs();
                        this.repaint();
                    } else if (string.equals("namePickBen")) {
                        this.namePickTarget = 0;
                        this.openOverlay(6);
                    } else if (string.equals("namePickBian")) {
                        this.namePickTarget = 1;
                        this.openOverlay(6);
                    } else if (string.startsWith("entrySex")) {
                        this.male = Integer.parseInt(string.substring(8)) == 0;
                        this.repaint();
                    } else if (string.startsWith("row")) {
                        int idx = Integer.parseInt(string.substring(3));
                        if (!this.chartLocked) {
                            this.editLineValue(idx);
                        } else {
                            this.detailPos = idx;
                            this.detailSide = (this.yongFu && this.yongPos == this.detailPos) ? 1 : 0;
                            this.detailScroll = 0;
                            this.openOverlay(4);
                        }
                    }
                    break;
                }
            }
        }

        // ══════════════════════════════════════════════════════════════════
        //  盘面刷新 / 用神
        // ══════════════════════════════════════════════════════════════════
        private void setChart(LiuYaoCore.Chart chart, boolean record) {
            this.chart = chart;
            this.syncAuxFlags();
            this.analysis = new LiuYaoAux.Analysis(chart, this.yongPos, this.yongFu);
            if (record) {
                LiuYaoHistory.Entry archive = new LiuYaoHistory.Entry();
                archive.daiZhan = this.daiZhan;
                archive.guaShi = this.guaShi == null ? "" : this.guaShi;
                archive.category = this.category == null ? "" : this.category;
                archive.fee = this.fee == null ? "" : this.fee;
                archive.contact = this.contact == null ? "" : this.contact;
                archive.extra = this.extra == null ? "" : this.extra;
                archive.verified = this.verified == null || this.verified.isEmpty() ? "未知" : this.verified;
                this.history = LiuYaoHistory.recordArchive(chart, this.history, this.question, this.hostName,
                        this.genderText(), this.yongPos, this.comment, archive);
            }
            this.repaint();
        }

        private void setYongPos(int n) {
            this.yongFu = false;
            this.yongPos = Math.max(0, Math.min(6, n));
            this.syncAuxFlags();
            this.analysis = new LiuYaoAux.Analysis(this.chart, this.yongPos, this.yongFu);
            this.repaint();
        }

        // ══════════════════════════════════════════════════════════════════
        //  弹层框架
        // ══════════════════════════════════════════════════════════════════
        private void openOverlay(int n) {
            if (this.pickerOpen || this.overlay == n) {
                return;
            }
            if (n == 5) {
                this.settingsScroll = 0;
            } else if (9 == n) {
                this.dictScroll = 0;
                this.dictDrawn = null;
                this.dictBold = null;
            } else if (n == 10) {
                LocalDate today = LocalDate.now();
                this.calSelected = today;
                this.calYear = today.getYear();
                this.calMonth = today.getMonthValue();
            }
            this.overlay = n;
            this.overlayHotspots.clear();
            this.layoutEntryInputs();
            this.repaint();
        }

        private void closeOverlay() {
            if (this.overlay == 0) {
                return;
            }
            this.overlay = 0;
            this.overlayHotspots.clear();
            // 隐藏覆盖在面板上的原生输入组件（解评文本域等），否则关闭后仍留在屏幕上
            if (this.commentScroll != null) {
                this.commentScroll.setVisible(false);
            }
            if (this.commentArea != null && this.overlay != 7) {
                String cur = this.commentArea.getText();
                if (cur != null) {
                    this.comment = cur.trim();
                    this.commentDirty = !this.comment.equals(this.commentSaved.trim());
                }
            }
            this.layoutEntryInputs();
            this.repaint();
            this.requestFocusInWindow();
        }

        private Rectangle overlayCardRect() {
            switch (this.overlay) {
                case 2: {
                    return new Rectangle(320, 176, 800, 580);
                }
                case 3: {
                    return new Rectangle(340, 168, 760, 584);
                }
                case 5: {
                    return new Rectangle(440, 130, 560, 660);
                }
                case 6: {
                    return new Rectangle(300, 56, 840, 848);
                }
                case 7: {
                    return new Rectangle(350, 190, 740, 520);
                }
                case 8: {
                    return new Rectangle(300, 120, 840, 700);
                }
                case 9: {
                    return new Rectangle(320, 60, 800, 820);
                }
                case 10: {
                    return new Rectangle(390, 120, 660, 700);
                }
                default: {
                    int n = Math.max(4, Math.min(22, this.detailLineCount()));
                    int n2 = Math.min(720, 132 + n * 24 + 62);
                    return new Rectangle(300, (960 - n2) / 2, 840, n2);
                }
            }
        }

        /** 详解弹层的内容行数（按字符宽度粗估，用于自适应卡片高度）。 */
        private int detailLineCount() {
            if (this.analysis == null) {
                return 8;
            }
            int n = Math.max(0, Math.min(5, this.detailPos - 1));
            int n2 = 0;
            for (String string : this.analysis.rows[n].detail) {
                n2 += Math.max(1, (int)Math.ceil(string.length() / 54.0));
            }
            return n2;
        }

        private void drawOverlay(Graphics2D graphics2D) {
            Rectangle rectangle = this.overlayCardRect();
            graphics2D.setColor(new Color(28, 21, 14, 108));
            graphics2D.fillRect(0, 0, 1440, 960);
            graphics2D.setColor(new Color(60, 42, 24, 40));
            graphics2D.fillRoundRect(rectangle.x, rectangle.y + 6, rectangle.width, rectangle.height, 20, 20);
            graphics2D.setColor(new Color(255, 253, 248));
            graphics2D.fillRoundRect(rectangle.x, rectangle.y, rectangle.width, rectangle.height, 20, 20);
            graphics2D.setColor(BORDER);
            graphics2D.setStroke(new BasicStroke(1.0f));
            graphics2D.drawRoundRect(rectangle.x, rectangle.y, rectangle.width, rectangle.height, 20, 20);
            switch (this.overlay) {
                case 2: {
                    this.drawExportOverlay(graphics2D, rectangle);
                    break;
                }
                case 3: {
                    this.drawHistoryOverlay(graphics2D, rectangle);
                    break;
                }
                case 5: {
                    this.drawSettingsOverlay(graphics2D, rectangle);
                    break;
                }
                case 6: {
                    this.drawHexagramPicker(graphics2D, rectangle);
                    break;
                }
                case 7: {
                    this.drawCommentOverlay(graphics2D, rectangle);
                    break;
                }
                case 8: {
                    this.drawChangelogOverlay(graphics2D, rectangle);
                    break;
                }
                case 9: {
                    this.drawDictionaryOverlay(graphics2D, rectangle);
                    break;
                }
                case 10: {
                    this.drawCalendarOverlay(graphics2D, rectangle);
                    break;
                }
                default: {
                    this.drawDetailOverlay(graphics2D, rectangle);
                    break;
                }
            }
            int n = rectangle.x + rectangle.width - 34;
            int n2 = rectangle.y + 34;
            graphics2D.setColor(new Color(178, 58, 47, 10));
            graphics2D.fillOval(n - 16, n2 - 16, 32, 32);
            graphics2D.setColor(new Color(178, 58, 47, 70));
            graphics2D.setStroke(new BasicStroke(1.0f));
            graphics2D.drawOval(n - 16, n2 - 16, 32, 32);
            ChartPanel.textCenter(graphics2D, "×", n, n2 + 6, ChartPanel.body(17.0f), MUTED);
            this.registerOverlay("ovClose", n - 18, n2 - 18, 36, 36);
        }

        private void overlayTitle(Graphics2D graphics2D, Rectangle rectangle, String string, String string2) {
            graphics2D.setColor(CINNABAR);
            graphics2D.fillRect(rectangle.x + 36, rectangle.y + 26, 3, 30);
            ChartPanel.text(graphics2D, string, rectangle.x + 52, rectangle.y + 50, ChartPanel.display(26.0f), INK);
            if (string2 != null) {
                ChartPanel.text(graphics2D, string2, rectangle.x + 52, rectangle.y + 72, ChartPanel.body(10.0f), MUTED);
            }
            graphics2D.setColor(new Color(223, 209, 187, 150));
            graphics2D.fillRect(rectangle.x + 36, rectangle.y + 88, rectangle.width - 72, 1);
        }

        private void overlayButton(Graphics2D graphics2D, String string, int n, int n2, int n3, int n4, String string2, String string3, boolean bl) {
            this.registerOverlay(string, n, n2, n3, n4);
            boolean bl2 = string.equals(this.hovered);
            if (bl) {
                graphics2D.setColor(new Color(141, 43, 36, 30));
                graphics2D.fillRoundRect(n + 1, n2 + 3, n3, n4, 12, 12);
                graphics2D.setPaint(new GradientPaint(n, n2, bl2 ? new Color(201, 85, 70) : new Color(185, 66, 55), n, n2 + n4, CINNABAR_DARK));
                graphics2D.fillRoundRect(n, n2, n3, n4, 12, 12);
                graphics2D.setColor(new Color(255, 246, 236, 50));
                graphics2D.setStroke(new BasicStroke(1.0f));
                graphics2D.drawRoundRect(n + 1, n2 + 1, n3 - 2, n4 - 2, 11, 11);
                if (string3 == null) {
                    ChartPanel.textCenter(graphics2D, string2, (float)n + (float)n3 / 2.0f, n2 + n4 / 2 + 6, ChartPanel.display(16.0f), new Color(255, 248, 238));
                } else {
                    ChartPanel.text(graphics2D, string2, n + 20.0f, n2 + 30.0f, ChartPanel.display(17.0f), new Color(255, 248, 238));
                    ChartPanel.text(graphics2D, string3, n + 20.0f, n2 + 50.0f, ChartPanel.body(11.0f), new Color(255, 244, 232, 180));
                }
            } else if (string3 == null) {
                graphics2D.setColor(bl2 ? new Color(243, 231, 213) : new Color(255, 252, 245, 160));
                graphics2D.fillRoundRect(n, n2, n3, n4, 12, 12);
                graphics2D.setColor(new Color(212, 194, 169));
                graphics2D.setStroke(new BasicStroke(1.0f));
                graphics2D.drawRoundRect(n, n2, n3, n4, 12, 12);
                ChartPanel.textCenter(graphics2D, string2, (float)n + (float)n3 / 2.0f, n2 + n4 / 2 + 5, ChartPanel.body(12.0f), bl2 ? CINNABAR : INK);
            } else {
                graphics2D.setColor(bl2 ? new Color(247, 238, 224) : new Color(255, 252, 245, 160));
                graphics2D.fillRoundRect(n, n2, n3, n4, 12, 12);
                graphics2D.setColor(bl2 ? new Color(178, 58, 47, 140) : new Color(212, 194, 169));
                graphics2D.setStroke(new BasicStroke(1.0f));
                graphics2D.drawRoundRect(n, n2, n3, n4, 12, 12);
                ChartPanel.text(graphics2D, string2, n + 20.0f, n2 + 30.0f, ChartPanel.display(17.0f), bl2 ? CINNABAR : INK);
                ChartPanel.text(graphics2D, string3, n + 20.0f, n2 + 50.0f, ChartPanel.body(11.0f), MUTED);
            }
        }

        // ── 起卦方式 ────────────────────────────────────────────────────
        private void drawMethodOverlay(Graphics2D graphics2D, Rectangle rectangle) {
            this.overlayTitle(graphics2D, rectangle, "起卦方式", "四法择一 · 心诚则灵");
            int n = rectangle.x + 44;
            int n2 = rectangle.y + 108;
            int n3 = 280;
            int n4 = 92;
            this.overlayButton(graphics2D, "mToss", n, n2, n3, n4, "铜钱摇卦", "三枚铜钱 · 六次成卦 · 带动画", true);
            this.overlayButton(graphics2D, "mTime", n + n3 + 32, n2, n3, n4, "时间起卦", "以年月日时之数取卦（公历）", false);
            this.overlayButton(graphics2D, "mNumber", n, n2 + n4 + 24, n3, n4, "数字起卦", "输入两个数或三个数取卦", false);
            this.overlayButton(graphics2D, "mManual", n + n3 + 32, n2 + n4 + 24, n3, n4, "手动排卦", "逐爻点选 6/7/8/9", false);
        }

        // ── 保存导出 ────────────────────────────────────────────────────
        /** 保存与分享：一张卡里先列出卦主/性别/占问/卦象，再给各种导出方式。 */
        private void drawExportOverlay(Graphics2D graphics2D, Rectangle rectangle) {
            String bian = this.chart.hasMoving ? (" → " + this.chart.bian.name) : "";
            this.overlayTitle(graphics2D, rectangle, "保存与分享", this.chart.ben.name + bian);

            int n = rectangle.x + 44;
            int n2 = rectangle.width - 88;

            // ── 盘面信息 ────────────────────────────────────────────────
            int y = rectangle.y + 100;
            String[] labels = {"卦主", "占问", "起卦", "卦象"};
            String[] values = {
                    (this.hostName == null || this.hostName.isEmpty() ? "未填写" : this.hostName)
                            + " · " + this.genderText(),
                    (this.question == null || this.question.isEmpty() ? "未填写" : this.question),
                    this.chart.time.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) + "　干支 "
                            + this.chart.pillars.year.text() + " " + this.chart.pillars.month.text() + " "
                            + this.chart.pillars.day.text() + " " + this.chart.pillars.hour.text(),
                    this.chart.ben.name + "（" + this.chart.ben.palaceName() + "宫）" + bian};
            for (int i = 0; i < labels.length; i++) {
                int ly = y + i * 34;
                ChartPanel.spacedText(graphics2D, labels[i], n, ly, ChartPanel.body(11.0f), MUTED, 1.2f);
                ChartPanel.text(graphics2D, this.ellipsis(graphics2D, values[i], (float) (n2 - 70),
                        ChartPanel.body(13.0f)), n + 62, ly, ChartPanel.body(13.0f), INK);
            }

            graphics2D.setColor(new Color(223, 209, 187, 150));
            graphics2D.fillRect(rectangle.x + 36, y + 132, rectangle.width - 72, 1);

            // ── 导出方式 ────────────────────────────────────────────────
            int by = y + 152;
            int bw = (n2 - 28) / 2;
            int bh = 62;
            this.overlayButton(graphics2D, "expPng", n, by, bw, bh, "保存 PNG 图片", "2 倍高清盘面图，可直接发", true);
            this.overlayButton(graphics2D, "expTxt", n + bw + 28, by, bw, bh, "导出 TXT 文本", "纯文字盘，含卦主/占问", false);
            this.overlayButton(graphics2D, "expMd", n, by + bh + 10, bw, bh, "导出 Markdown", "表格排版，便于存档", false);
            this.overlayButton(graphics2D, "expHtml", n + bw + 28, by + bh + 10, bw, bh, "导出 HTML 网页", "打开即可看的页面", false);
            this.overlayButton(graphics2D, "expCopy", n, by + (bh + 10) * 2, bw, bh, "复制文字盘", "复制到剪贴板，随处粘贴", false);
            this.overlayButton(graphics2D, "expPrint", n + bw + 28, by + (bh + 10) * 2, bw, bh, "打印", "按 A4 缩放打印当前盘", false);

            this.overlayButton(graphics2D, "expAiPrompt", n, by + (bh + 10) * 3, bw, bh, "复制 AI 提示词", "整盘提示词，可直接发给 AI", false);
            this.overlayButton(graphics2D, "expAiJson", n + bw + 28, by + (bh + 10) * 3, bw, bh, "导出 AI 数据 JSON", "机器可读数据，便于接入服务", false);
            ChartPanel.text(graphics2D, "以上任一格式都会带上卦主姓名、性别、占问与卦象；AI 按钮为接入大模型预留",
                    (float) (rectangle.x + 44), (float) (by + (bh + 10) * 3 + bh + 24), ChartPanel.body(10.5f), FAINT);
        }

        // ── 解评 ────────────────────────────────────────────────────────
        private void drawCommentOverlay(Graphics2D graphics2D, Rectangle rectangle) {
            this.overlayTitle(graphics2D, rectangle, "解评卦", this.chart.ben.name
                    + (this.chart.hasMoving ? " → " + this.chart.bian.name : ""));
            ChartPanel.text(graphics2D, "解评内容会随保存一并写入文字盘 / Markdown / HTML，并记入历史。",
                    (float)(rectangle.x + 44), (float)(rectangle.y + 84), ChartPanel.body(10.5f), FAINT);
            this.overlayButton(graphics2D, "cmtSave", rectangle.x + 44, rectangle.y + rectangle.height - 62, 132, 40,
                    "保存解评", null, true);
            ChartPanel.text(graphics2D, this.commentDirty ? "有未保存的修改" : "已保存",
                    (float)(rectangle.x + 190), (float)(rectangle.y + rectangle.height - 37), ChartPanel.body(10.5f),
                    this.commentDirty ? CINNABAR : FAINT);
            this.overlayButton(graphics2D, "cmtClose", rectangle.x + rectangle.width - 160,
                    rectangle.y + rectangle.height - 62, 116, 40, "关闭", null, false);
        }

        /** 打开解评窗口。 */
        private void openComment() {
            if (this.commentArea == null) {
                return;
            }
            this.commentArea.setText(this.comment == null ? "" : this.comment);
            this.comment = this.comment == null ? "" : this.comment;
            this.commentDirty = !this.comment.trim().equals(this.commentSaved.trim());
            this.openOverlay(7);
            this.layoutEntryInputs();
            this.commentArea.requestFocusInWindow();
        }

        /** 保存解评。 */
        private void saveComment() {
            this.comment = this.commentArea.getText() == null ? "" : this.commentArea.getText().trim();
            this.commentSaved = this.comment;
            this.commentDirty = false;
            this.syncHistoryComment();
            this.closeOverlay();
            this.showToast("解评已保存");
        }

        /** 把当前解评写回历史记录中对应的那一条（按时间+爻值匹配），保证重新载入时是自己的解评。 */
        private void syncHistoryComment() {
            if (this.history == null || this.chart == null) {
                return;
            }
            long millis = this.chart.time.atZone(LiuYaoCore.ZONE).toInstant().toEpochMilli();
            for (LiuYaoHistory.Entry e : this.history) {
                if (e.millis == millis && java.util.Arrays.equals(e.values, this.chart.values)) {
                    e.comment = this.comment == null ? "" : this.comment;
                    e.yong = LiuYaoCore.yongCode(this.yongPos);
                    LiuYaoHistory.save(this.history);
                    break;
                }
            }
        }

        /** 有未保存解评时询问：0 返回 · 1 保存并退出（.md）· 2 关闭应用。 */
        private int askUnsavedComment() {
           this.comment = this.commentArea == null ? this.comment
                    : (this.commentArea.getText() == null ? "" : this.commentArea.getText().trim());
            int value = this.msgAsk("未保存的解评", "解卦内容尚未保存，是否保存？",
                    new String[]{"返回", "保存并退出", "关闭应用"}, 1);
            return value < 0 ? 0 : value;
        }

        /** 保存为默认 .md（桌面）。 */
        private void saveDefaultMd() {
            try {
                this.comment = this.commentArea == null ? this.comment
                        : (this.commentArea.getText() == null ? "" : this.commentArea.getText().trim());
                java.io.File dir = new java.io.File(System.getProperty("user.home", "."), "Desktop");
                String base = this.recordBaseName();
                java.io.File file = new java.io.File(dir, "六爻排盘_" + base + "_"
                        + this.chart.time.format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm")) + ".md");
                String md = LiuYaoText.markdown(this.chart, this.analysis, this.question, this.hostName,
                        this.genderText(), this.comment);
                java.nio.file.Files.write(file.toPath(), md.getBytes(StandardCharsets.UTF_8));
                this.commentSaved = this.comment;
                this.commentDirty = false;
                this.syncHistoryComment();
                this.showToast("已保存：" + file.getName());
            } catch (Exception ex) {
                this.msgError("保存失败", "保存失败：" + ex.getMessage());
            }
        }

        /** 记录文件名前缀：卦主+性别+问+问题，如 张三男问10月运势。 */
        private String recordBaseName() {
            StringBuilder sb = new StringBuilder();
            sb.append(this.hostName == null || this.hostName.trim().isEmpty() ? "某某" : this.hostName.trim());
            sb.append(this.genderText());
            sb.append('问').append(this.question == null || this.question.trim().isEmpty() ? "未知" : this.question.trim());
            return sb.toString().replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
        }

        /** 新起一卦前的检查：返回 true 表示可以继续。 */
        private boolean confirmBeforeNewCast() {
            if (!this.commentDirty || this.comment == null || this.comment.trim().isEmpty()) {
                return true;
            }
            int r = this.askUnsavedComment();
            if (r == 0) {
                return false;
            }
            if (r == 1) {
                this.saveDefaultMd();
                return true;
            }
            System.exit(0);
            return false;
        }

        /** 关闭窗口前的检查。 */
        boolean confirmExit() {
            if (!this.commentDirty || this.comment == null || this.comment.trim().isEmpty()) {
                return true;
            }
            int r = this.askUnsavedComment();
            if (r == 0) {
                return false;
            }
            if (r == 1) {
                this.saveDefaultMd();
            }
            return true;
        }

        // ── 导入 / 导出编码 ────────────────────────────────────────────
        /** 一条导入记录。 */
        private static final class Rec {
            LocalDateTime time;
            String code;      // 含用神位码，如 5166c
            int[] values;     // 历史摘要格式解析出的六爻值
            String name = "";
            String gender = "";
            String question = "";
            String comment = "";
            String daiZhan = "";
            String category = "";
            String guaShi = "";
            String fee = "";
            String contact = "";
            String extra = "";
            String verified = "";
            boolean archive = false;
        }

        /** 卦名 → 64 卦 bits（找不到返回 -1）。 */
        private static int hexBitsByName(String name) {
            for (int upper = 0; upper < 8; upper++) {
                for (int lower = 0; lower < 8; lower++) {
                    if (LiuYaoCore.NAME_BY_BITS[upper][lower] != null
                            && LiuYaoCore.NAME_BY_BITS[upper][lower].equals(name)) {
                        return (upper << 3) | lower;
                    }
                }
            }
            return -1;
        }

        /** 动爻名（初九、六二、上六…）→ 0..5；非法返回 -1。 */
        private static int movingIndexOf(String label) {
            String s = label.trim();
            if (s.startsWith("初")) {
                return 0;
            }
            if (s.startsWith("上")) {
                return 5;
            }
            if (s.endsWith("二")) {
                return 1;
            }
            if (s.endsWith("三")) {
                return 2;
            }
            if (s.endsWith("四")) {
                return 3;
            }
            if (s.endsWith("五")) {
                return 4;
            }
            return -1;
        }

        private static final java.util.regex.Pattern HISTORY_LINE_PATTERN = java.util.regex.Pattern.compile(
                "^[-*]\\s*(\\d{4}[-/]\\d{1,2}[-/]\\d{1,2}[ T]\\d{1,2}:\\d{2})[\\s\\u3000]+([\\u4e00-\\u9fa5]{2,5})"
                        + "(?:[\\s\\u3000]*→[\\s\\u3000]*([\\u4e00-\\u9fa5]{2,5}))?[\\s\\u3000]+动[：:]\\s*([^\\s\\u3000]+)\\s*$");

        /** 解析历史导出 .md（- 时间　本卦 → 变卦　动：xx）。 */
        private static java.util.List<Rec> parseHistoryMd(String text, java.util.List<String> errors) {
            java.util.List<Rec> out = new java.util.ArrayList<>();
            for (String line : text.split("\\r?\\n")) {
                String s = line.trim();
                if (!s.startsWith("-") && !s.startsWith("*")) {
                    continue;
                }
                java.util.regex.Matcher m = HISTORY_LINE_PATTERN.matcher(s);
                if (!m.matches()) {
                    continue;
                }
                int bits = hexBitsByName(m.group(2));
                if (bits < 0) {
                    errors.add("未知卦名: " + m.group(2));
                    continue;
                }
                boolean[] moving = new boolean[6];
                String mov = m.group(4) == null ? "" : m.group(4).trim();
                if (!mov.isEmpty() && !"无".equals(mov)) {
                    for (String part : mov.split("[、,，]")) {
                        if (part.trim().isEmpty()) {
                            continue;
                        }
                        int idx = movingIndexOf(part);
                        if (idx < 0) {
                            errors.add("动爻格式不对: " + part);
                        } else {
                            moving[idx] = true;
                        }
                    }
                }
                int[] values = new int[6];
                for (int i = 0; i < 6; i++) {
                    boolean yang = ((bits >> i) & 1) == 1;
                    values[i] = moving[i] ? (yang ? 9 : 6) : (yang ? 7 : 8);
                }
                Rec r = new Rec();
                r.values = values;
                try {
                    r.time = LocalDateTime.parse(m.group(1).replace('/', '-').replace('T', ' '),
                            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
                } catch (Exception ex) {
                    errors.add("时间格式不对: " + m.group(1));
                    continue;
                }
                out.add(r);
            }
            return out;
        }

        private static final java.util.regex.Pattern LINE_PATTERN =
                java.util.regex.Pattern.compile("^(\\d{4}[-/]\\d{2}[-/]\\d{2}[ T]\\d{2}:\\d{2})\\s+(\\d{4}[a-fA-F]?)\\s*$");

        /** 解析 .txt：一行一卦「起卦时间 编码」。 */
        private static java.util.List<Rec> parseCodeLines(String text, java.util.List<String> errors) {
            java.util.List<Rec> out = new java.util.ArrayList<>();
            for (String line : text.split("\\r?\\n")) {
                String s = line.trim();
                if (s.isEmpty()) {
                    continue;
                }
                java.util.regex.Matcher m = LINE_PATTERN.matcher(s);
                if (!m.matches()) {
                    errors.add("格式不对: " + s);
                    continue;
                }
                if (LiuYaoCore.valuesOfChartCode(m.group(2)) == null) {
                    errors.add("编码非法: " + m.group(2));
                    continue;
                }
                Rec r = new Rec();
                r.code = m.group(2).toLowerCase(java.util.Locale.ROOT);
                try {
                    r.time = LocalDateTime.parse(m.group(1).replace('/', '-').replace('T', ' '),
                            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
                } catch (Exception ex) {
                    errors.add("时间格式不对: " + m.group(1));
                    continue;
                }
                out.add(r);
            }
            return out;
        }

        /** 解析导出文件里的【记录】块（校验码不符的丢弃）。 */
        private static java.util.List<Rec> parseRecordBlocks(String text, java.util.List<String> errors) {
            java.util.List<Rec> out = new java.util.ArrayList<>();
            String[] lines = text.split("\\r?\\n");
            int i = 0;
            while (i < lines.length) {
                if (!lines[i].trim().equals("【记录】")) {
                    i++;
                    continue;
                }
                i++;
                java.util.HashMap<String, String> map = new java.util.HashMap<>();
                while (i < lines.length) {
                    String s = lines[i].trim();
                    if (s.isEmpty() || s.startsWith("【") || s.startsWith("```")) {
                        break;
                    }
                    int p = s.indexOf('=');
                    if (p > 0) {
                        map.put(s.substring(0, p), s.substring(p + 1));
                    }
                    i++;
                }
                if (!map.containsKey("时间") || !map.containsKey("编码")) {
                    errors.add("记录块缺少时间/编码");
                    continue;
                }
                String want = map.get("校验");
                String got = LiuYaoText.checksum(map.get("时间"), map.get("编码"), map.get("卦主"),
                        map.get("性别"), map.get("占问"), map.get("解评"));
                if (want != null && !want.equalsIgnoreCase(got)) {
                    errors.add("校验码不符: " + map.get("时间"));
                    continue;
                }
                if (LiuYaoCore.valuesOfChartCode(map.get("编码")) == null) {
                    errors.add("编码非法: " + map.get("编码"));
                    continue;
                }
                Rec r = new Rec();
                r.code = map.get("编码").toLowerCase(java.util.Locale.ROOT);
                try {
                    r.time = LocalDateTime.parse(map.get("时间").replace('/', '-'),
                            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
                } catch (Exception ex) {
                    errors.add("时间格式不对: " + map.get("时间"));
                    continue;
                }
                r.name = map.getOrDefault("卦主", "");
                r.gender = map.getOrDefault("性别", "");
                r.question = map.getOrDefault("占问", "");
                r.comment = map.getOrDefault("解评", "");
                r.daiZhan = map.getOrDefault("是否代占", "");
                r.category = map.getOrDefault("大类", "");
                r.guaShi = map.getOrDefault("卦师", "");
                r.fee = map.getOrDefault("卦金", "");
                r.contact = map.getOrDefault("联系方式", "");
                r.extra = map.getOrDefault("其他补充", "");
                r.verified = map.getOrDefault("是否应验", "");
                r.archive = map.containsKey("是否代占") || map.containsKey("大类") || map.containsKey("卦师")
                        || map.containsKey("卦金") || map.containsKey("联系方式") || map.containsKey("其他补充")
                        || map.containsKey("是否应验");
                out.add(r);
            }
            return out;
        }

        private void importRecords() {
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle("导入记录（.xlsx / .txt / .md / .html）");
            chooser.setAcceptAllFileFilterUsed(false);
            chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(
                    "六爻记录文件 (*.xlsx, *.txt, *.md, *.html)", "xlsx", "txt", "md", "html", "htm"));
            if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
                return;
            }
            this.importFile(chooser.getSelectedFile(), false);
        }

        /** 文件关联 / 命令行打开：文本文件必须含校验码，否则拒绝。 */
        private void openExportedFile(java.io.File file) {
            if (file == null || !file.isFile()) {
                this.msgWarn("打开失败", "文件不存在。");
                return;
            }
            this.importFile(file, true);
        }

        /** 导入文件；requireChecksum=true 时文本文件必须含 校验=（用于文件关联打开）。 */
        private void importFile(java.io.File file, boolean requireChecksum) {
            String name = file.getName().toLowerCase(Locale.ROOT);
            if (name.endsWith(".xlsx")) {
                this.importXlsx(file);
                return;
            }
            try {
                String text = new String(java.nio.file.Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
                if (requireChecksum && !text.contains("校验=")) {
                    this.msgWarn("打开失败", "这个文件没有校验码，不是「六爻排盘」导出的记录：\n" + file.getName());
                    return;
                }
                java.util.List<String> errors = new java.util.ArrayList<>();
                java.util.List<Rec> recs = new java.util.ArrayList<>();
                if (text.contains("【记录】")) {
                    recs.addAll(parseRecordBlocks(text, errors));
                }
                if (recs.isEmpty()) {
                    recs.addAll(parseCodeLines(text, errors));
                }
                if (recs.isEmpty()) {
                    recs.addAll(parseHistoryMd(text, errors));
                }
                if (recs.isEmpty()) {
                    this.msgWarn("导入失败", "没有找到可导入的记录。" + (errors.isEmpty() ? ""
                            : "\n" + String.join("\n", errors.subList(0, Math.min(6, errors.size())))));
                    return;
                }
                if (recs.size() == 1) {
                    Rec r = recs.get(0);
                    int[] values = r.values != null ? r.values : LiuYaoCore.valuesOfChartCode(r.code);
                    if (values == null) {
                        this.msgWarn("导入失败", "记录格式不正确（缺少六爻数据）。");
                        return;
                    }
                    this.yongPos = values.length > 6 ? values[6] : 0;
                    this.question = r.question;
                    this.hostName = r.name;
                    this.male = !"女".equals(r.gender);
                    this.hostGender = r.gender == null ? "" : r.gender;
                    this.comment = r.comment;
                    this.commentSaved = r.comment;
                    this.commentDirty = false;
                    this.view = 1;
                    this.chartLocked = true;
                    this.daiZhan = false;
                    this.guaShi = "";
                    this.category = "";
                    this.fee = "";
                    this.contact = "";
                    this.extra = "";
                    this.verified = "未知";
                    if (r.archive) {
                        this.daiZhan = "是".equals(r.daiZhan) || "true".equalsIgnoreCase(r.daiZhan);
                        this.guaShi = r.guaShi == null ? "" : r.guaShi;
                        this.category = r.category == null ? "" : r.category;
                        this.fee = r.fee == null ? "" : r.fee;
                        this.contact = r.contact == null ? "" : r.contact;
                        this.extra = r.extra == null ? "" : r.extra;
                        this.verified = r.verified == null || r.verified.isEmpty() ? "未知" : r.verified;
                        this.archiveReady = true;
                    }
                    this.setChart(LiuYaoCore.chart(r.time,
                            new int[]{values[0], values[1], values[2], values[3], values[4], values[5]}), false);
                    this.sample = false;
                    this.closeOverlay();
                    this.layoutEntryInputs();
                    this.showToast("已导入并打开");
                    return;
                }
                if (this.history == null) {
                    this.history = LiuYaoHistory.load();
                }
                int added = 0;
                for (Rec r : recs) {
                    int[] values = r.values != null ? r.values : LiuYaoCore.valuesOfChartCode(r.code);
                    if (values == null) {
                        continue;
                    }
                    int yp = values.length > 6 ? values[6] : 0;
                    LiuYaoCore.Chart c = LiuYaoCore.chart(r.time,
                            new int[]{values[0], values[1], values[2], values[3], values[4], values[5]});
                    this.history = LiuYaoHistory.record(c, this.history, r.question, r.name, r.gender, yp, r.comment);
                    if (r.archive) {
                        long mm = r.time.atZone(LiuYaoCore.ZONE).toInstant().toEpochMilli();
                        for (LiuYaoHistory.Entry he : this.history) {
                            if (he.millis == mm && java.util.Arrays.equals(he.values, c.values)) {
                                he.daiZhan = "是".equals(r.daiZhan) || "true".equalsIgnoreCase(r.daiZhan);
                                he.category = r.category == null ? "" : r.category;
                                he.guaShi = r.guaShi == null ? "" : r.guaShi;
                                he.fee = r.fee == null ? "" : r.fee;
                                he.contact = r.contact == null ? "" : r.contact;
                                he.extra = r.extra == null ? "" : r.extra;
                                he.verified = r.verified == null || r.verified.isEmpty() ? "未知" : r.verified;
                                break;
                            }
                        }
                    }
                    added++;
                }
                LiuYaoHistory.save(this.history);
                this.showToast("已导入 " + added + " 条到历史记录");
                this.repaint();
            } catch (Exception ex) {
                this.msgError("导入失败", "导入失败：" + ex.getMessage());
            }
        }
        /** 导入简道云 / 本应用导出的 xlsx（表格1 列），自动合并 姓+名。 */
        private void importXlsx(java.io.File file) {
            try {
                java.util.List<LiuYaoHistory.Entry> imported = LiuYaoSheets.readEntries(file);
                if (imported.isEmpty()) {
                    this.msgWarn("导入失败", "xlsx 里没有可导入的记录（需要第一行为表头，含 占卜时间 等列）。");
                    return;
                }
                if (this.history == null) {
                    this.history = LiuYaoHistory.load();
                }
                int added = 0;
                int updated = 0;
                for (LiuYaoHistory.Entry e : imported) {
                    LiuYaoHistory.Entry found = null;
                    for (LiuYaoHistory.Entry old : this.history) {
                        if (e.dataId != null && !e.dataId.isEmpty() && e.dataId.equals(old.dataId)) {
                            found = old;
                            break;
                        }
                        if (e.millis == old.millis && java.util.Arrays.equals(e.values, old.values)
                                && (e.question == null ? "" : e.question).equals(old.question == null ? "" : old.question)) {
                            found = old;
                            break;
                        }
                    }
                    if (found != null) {
                        copyEntry(e, found);
                        updated++;
                    } else {
                        this.history.add(e);
                        added++;
                    }
                }
                this.history.sort((a, b) -> Long.compare(b.millis, a.millis));
                LiuYaoHistory.save(this.history);
                if (imported.size() == 1 && imported.get(0).values != null) {
                    this.loadHistoryEntry(imported.get(0));
                    this.closeOverlay();
                    this.showToast("已导入并打开");
                } else {
                    this.showToast("已导入 " + added + " 条，更新 " + updated + " 条");
                    this.historyOffset = 0;
                    this.repaint();
                }
            } catch (Exception ex) {
                this.msgError("导入失败", "导入失败：" + ex.getMessage());
            }
        }

        private static void copyEntry(LiuYaoHistory.Entry from, LiuYaoHistory.Entry to) {
            to.millis = from.millis;
            to.datetime = from.datetime;
            to.values = from.values;
            to.gua = from.gua;
            to.bian = from.bian;
            to.moving = from.moving;
            to.question = from.question;
            to.name = from.name;
            to.gender = from.gender;
            to.comment = from.comment;
            to.code = from.code;
            to.daiZhan = from.daiZhan;
            to.guaShi = from.guaShi;
            to.category = from.category;
            to.fee = from.fee;
            to.contact = from.contact;
            to.extra = from.extra;
            to.verified = from.verified;
            to.dataId = from.dataId;
            to.serial = from.serial;
        }

        /** 导出 「问卜记录档案总表」xlsx（表格1 的 18 列，可直接上传简道云）。 */
        private void exportSheet() {
            if (this.chartOnly) {
                this.msgWarn("仅排盘", "已开启仅排盘模式，禁止表格形式导出（可导出 Markdown / 编码）。");
                return;
            }
            java.util.List<LiuYaoHistory.Entry> list = this.history == null ? LiuYaoHistory.load() : this.history;
            if (list == null || list.isEmpty()) {
                this.msgWarn("导出表格", "历史记录为空，没有可导出的记录。");
                return;
            }
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle("导出简道云表格（.xlsx）");
            chooser.setSelectedFile(new java.io.File("问卜记录档案总表_"
                    + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")) + ".xlsx"));
            if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
                return;
            }
            java.io.File file = chooser.getSelectedFile();
            if (!file.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".xlsx")) {
                file = new java.io.File(file.getParentFile(), file.getName() + ".xlsx");
            }
            try {
                LiuYaoSheets.write(file, list);
                this.msgInfo("导出成功", "已导出 " + list.size() + " 条：\\n" + file.getAbsolutePath()
                        + "\\n列顺序与「问卜记录档案总表」一致（保密级别统一公开，更新时间自动填当前时间）。");
            } catch (Exception ex) {
                this.msgError("导出失败", "导出失败：" + ex.getMessage());
            }
        }

        /** 把一条历史记录载入盘面。 */
        private void loadHistoryEntry(LiuYaoHistory.Entry entry) {
            if (entry == null) {
                return;
            }
            if (entry.values == null || entry.values.length != 6) {
                this.msgWarn("载入失败", "该记录缺少六爻数据（卦象未知），无法重新排盘。");
                return;
            }
            this.yongPos = LiuYaoCore.yongPosOfCode(entry.yong == null ? "" : entry.yong);
            if (this.yongPos == 0 && entry.code != null && entry.code.length() > 4) {
                this.yongPos = LiuYaoCore.yongPosOfCode(entry.code.substring(4));
            }
            this.question = entry.question == null ? "" : entry.question;
            this.hostName = entry.name == null ? "" : entry.name;
            this.male = !"\u5973".equals(entry.gender);
            this.hostGender = entry.gender == null ? "" : entry.gender;
            this.comment = entry.comment == null ? "" : entry.comment;
            this.commentSaved = this.comment;
            this.commentDirty = false;
            if (this.commentArea != null) {
                this.commentArea.setText(this.comment);
            }
            this.daiZhan = entry.daiZhan;
            this.guaShi = entry.guaShi == null ? "" : entry.guaShi;
            this.category = entry.category == null ? "" : entry.category;
            this.fee = entry.fee == null ? "" : entry.fee;
            this.contact = entry.contact == null ? "" : entry.contact;
            this.extra = entry.extra == null ? "" : entry.extra;
            this.verified = entry.verified == null || entry.verified.isEmpty() ? "未知" : entry.verified;
            this.archiveReady = true;
            this.view = 1;
            this.chartLocked = true;
            this.setChart(LiuYaoCore.chart(entry.time(), entry.values), false);
            this.sample = false;
            if (this.chartQuestionInput != null) {
                this.chartQuestionInput.setText(this.question);
            }
            this.layoutEntryInputs();
        }

        private void exportCodes() {
            if (this.history == null || this.history.isEmpty()) {
                this.msgInfo("导出编码", "历史记录为空，没有可导出的编码。");
                return;
            }
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle("导出编码（.txt）");
            chooser.setSelectedFile(new java.io.File("六爻编码_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm")) + ".txt"));
            if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
                return;
            }
            java.io.File file = chooser.getSelectedFile();
            if (!file.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".txt")) {
                file = new java.io.File(file.getParentFile(), file.getName() + ".txt");
            }
            StringBuilder sb = new StringBuilder();
            sb.append("# 六爻排盘 编码导出　格式：起卦时间 编码（末位 a-f 为用神位码）\n");
            for (LiuYaoHistory.Entry e : this.history) {
                String code = (e.code != null && e.code.length() >= 4) ? e.code
                        : LiuYaoCore.chartCode(LiuYaoCore.chart(e.time(), e.values));
                sb.append(e.datetime).append(' ').append(code)
                        .append(e.yong == null ? "" : e.yong).append('\n');
            }
            try {
                java.nio.file.Files.write(file.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
                this.msgInfo("导出成功", "已导出：" + file.getAbsolutePath());
            } catch (Exception ex) {
                this.msgError("导出失败", "导出失败：" + ex.getMessage());
            }
        }

        // ── 检查更新 ────────────────────────────────────────────────────
        /** 检查 GitHub Releases 是否有新版本；manual=false 为启动时静默检查（失败不打扰）。 */
        private void checkUpdate(boolean manual) {
            if (manual) {
                this.showToast("正在检查更新…");
            }
            Thread t = new Thread(() -> {
                LiuYaoUpdate.Release rel = null;
                String error = null;
                try {
                    rel = LiuYaoUpdate.latest();
                } catch (Exception ex) {
                    error = ex.getMessage() == null ? ex.toString() : ex.getMessage();
                }
                final LiuYaoUpdate.Release found = rel;
                final String err = error;
                javax.swing.SwingUtilities.invokeLater(() -> {
                    if (found == null) {
                        if (manual) {
                            ChartPanel.this.msgWarn("检查更新", "检查更新失败：" + err + "\\n仓库：" + LiuYaoUpdate.repo());
                        }
                        return;
                    }
                    if (LiuYaoUpdate.isNewer(found.tag, VERSION)) {
                        ChartPanel.this.showUpdateDialog(found);
                    } else if (manual) {
                        ChartPanel.this.msgInfo("检查更新", "当前已是最新版本（" + VERSION + "）");
                    }
                });
            }, "liuyao-update");
            t.setDaemon(true);
            t.start();
        }

        // ── 新版提示窗口 ────────────────────────────────────────────────
        /** 新版提示（仿 Readest 样式）：图标 + 文案 + 可滚动更新日志 + 下载进度 + 应用内下载安装。 */
        private void showUpdateDialog(final LiuYaoUpdate.Release found) {
            java.awt.Window owner = javax.swing.SwingUtilities.getWindowAncestor(this);
            final javax.swing.JDialog dialog = new javax.swing.JDialog(owner, "发现新版本",
                    java.awt.Dialog.ModalityType.APPLICATION_MODAL);
            dialog.setUndecorated(true);
            dialog.setBackground(new java.awt.Color(0, 0, 0, 0));
            final Color paper = new Color(251, 247, 238);
            final Color cardBg = new Color(255, 253, 248);

            javax.swing.JPanel card = new javax.swing.JPanel() {
                @Override
                protected void paintComponent(java.awt.Graphics graphics) {
                    java.awt.Graphics2D g2 = (java.awt.Graphics2D) graphics.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(paper);
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 18, 18);
                    g2.setColor(new Color(216, 199, 176));
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 18, 18);
                    g2.dispose();
                }
            };
            card.setOpaque(false);
            card.setLayout(new javax.swing.BoxLayout(card, javax.swing.BoxLayout.Y_AXIS));
            card.setBorder(javax.swing.BorderFactory.createEmptyBorder(22, 30, 20, 30));

            // 标题行：关闭按钮
            javax.swing.JPanel top = new javax.swing.JPanel(new java.awt.BorderLayout());
            top.setOpaque(false);
            top.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
            javax.swing.JLabel close = new javax.swing.JLabel("×");
            close.setFont(ChartPanel.body(18.0f));
            close.setForeground(MUTED);
            close.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
            close.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseClicked(java.awt.event.MouseEvent e) {
                    dialog.dispose();
                }
            });
            top.add(close, java.awt.BorderLayout.EAST);
            card.add(top);

            // 图标
            javax.swing.JLabel iconLabel = new javax.swing.JLabel();
            try {
                java.awt.Image icon = ChartPanel.icon();
                if (icon != null) {
                    iconLabel.setIcon(new javax.swing.ImageIcon(icon.getScaledInstance(76, 76, java.awt.Image.SCALE_SMOOTH)));
                }
            } catch (Exception ignored) { }
            iconLabel.setAlignmentX(java.awt.Component.CENTER_ALIGNMENT);
            card.add(javax.swing.Box.createVerticalStrut(2));
            card.add(iconLabel);

            // 标题 / 版本 / 提示
            javax.swing.JLabel title = new javax.swing.JLabel("有新版本的 六爻排盘 可更新！");
            title.setFont(ChartPanel.display(21.0f));
            title.setForeground(INK);
            title.setAlignmentX(java.awt.Component.CENTER_ALIGNMENT);
            card.add(javax.swing.Box.createVerticalStrut(10));
            card.add(title);

            javax.swing.JLabel ver = new javax.swing.JLabel("六爻排盘 " + found.tag.substring(Math.max(0, found.tag.length() > 0 ? found.tag.indexOf('v') + 1 : 0))
                    + " 可更新（已安装版本 " + VERSION + "）。");
            ver.setFont(ChartPanel.body(13.5f));
            ver.setForeground(INK);
            javax.swing.JPanel verRow = new javax.swing.JPanel(new java.awt.BorderLayout());
            verRow.setOpaque(false);
            verRow.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
            verRow.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, 32));
            ver.setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 2, 0, 0));
            verRow.add(ver, java.awt.BorderLayout.WEST);
            card.add(verRow);

            javax.swing.JLabel prompt = new javax.swing.JLabel("立即下载并安装？");
            prompt.setFont(ChartPanel.body(13.5f));
            prompt.setForeground(INK);
            javax.swing.JPanel promptRow = new javax.swing.JPanel(new java.awt.BorderLayout());
            promptRow.setOpaque(false);
            promptRow.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
            promptRow.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, 30));
            prompt.setBorder(javax.swing.BorderFactory.createEmptyBorder(6, 2, 0, 0));
            promptRow.add(prompt, java.awt.BorderLayout.WEST);
            card.add(promptRow);

            // 更新日志（可上下滚动）
            javax.swing.JLabel notesTitle = new javax.swing.JLabel("更新日志");
            notesTitle.setFont(ChartPanel.body(13.5f));
            notesTitle.setForeground(INK);
            javax.swing.JPanel notesTitleRow = new javax.swing.JPanel(new java.awt.BorderLayout());
            notesTitleRow.setOpaque(false);
            notesTitleRow.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
            notesTitleRow.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, 34));
            notesTitle.setBorder(javax.swing.BorderFactory.createEmptyBorder(14, 2, 6, 0));
            notesTitleRow.add(notesTitle, java.awt.BorderLayout.WEST);
            card.add(notesTitleRow);

            String notes = found.notes == null ? "" : found.notes.trim();
            notes = notes.replace("\r", "");
            // 简单清洗 markdown：去掉标题井号、粗体/行内代码符号，列表用「· 」
            StringBuilder clean = new StringBuilder();
            for (String line : notes.split("\n")) {
                String l = line.replaceAll("^#{1,6}\\s*", "");
                l = l.replace("**", "").replace("`", "");
                if (l.startsWith("- ")) {
                    l = "· " + l.substring(2);
                }
                clean.append(l).append('\n');
            }
            notes = clean.toString().trim();
            if (notes.isEmpty()) {
                notes = "（本版本暂无更新说明）";
            }
            javax.swing.JTextArea notesArea = new javax.swing.JTextArea(notes);
            notesArea.setEditable(false);
            notesArea.setLineWrap(true);
            notesArea.setWrapStyleWord(false);
            notesArea.setFont(ChartPanel.body(12.5f));
            notesArea.setForeground(new Color(58, 50, 38));
            notesArea.setBackground(cardBg);
            notesArea.setBorder(javax.swing.BorderFactory.createEmptyBorder(10, 12, 10, 12));
            notesArea.setCaretPosition(0);
            javax.swing.JScrollPane notesScroll = new javax.swing.JScrollPane(notesArea);
            notesScroll.setBorder(javax.swing.BorderFactory.createLineBorder(new Color(224, 210, 190)));
            notesScroll.getViewport().setBackground(cardBg);
            notesScroll.setPreferredSize(new java.awt.Dimension(460, 170));
            notesScroll.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, 170));
            notesScroll.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
            notesScroll.getVerticalScrollBar().setUnitIncrement(18);
            notesScroll.setVerticalScrollBarPolicy(javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS);
            card.add(notesScroll);

            // 进度
            final javax.swing.JProgressBar bar = new javax.swing.JProgressBar(0, 100);
            bar.setValue(0);
            bar.setStringPainted(false);
            bar.setForeground(CINNABAR);
            bar.setBackground(new Color(236, 226, 210));
            bar.setBorderPainted(false);
            bar.setMaximumSize(new java.awt.Dimension(460, 10));
            bar.setPreferredSize(new java.awt.Dimension(460, 10));
            bar.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
            bar.setVisible(false);
            final javax.swing.JLabel status = new javax.swing.JLabel("正在下载 0 MB / 0 MB");
            status.setFont(ChartPanel.body(11.5f));
            status.setForeground(MUTED);
            status.setAlignmentX(java.awt.Component.CENTER_ALIGNMENT);
            status.setVisible(false);
            card.add(javax.swing.Box.createVerticalStrut(12));
            card.add(bar);
            card.add(status);

            // 按钮
            javax.swing.JPanel btns = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 10, 0));
            btns.setOpaque(false);
            btns.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
            final PaperButton laterBtn = new PaperButton("稍后", false);
            final PaperButton installBtn = new PaperButton("下载并安装", true);
            laterBtn.addActionListener(e -> dialog.dispose());
            installBtn.addActionListener(e -> {
                LiuYaoUpdate.Release.Asset installer = null;
                for (LiuYaoUpdate.Release.Asset asset : found.assets) {
                    String nm = asset.name.toLowerCase(java.util.Locale.ROOT);
                    if (nm.endsWith(".exe") && (installer == null || nm.contains("installer") || nm.contains("setup"))) {
                        installer = asset;
                    }
                }
                if (installer == null) {
                    ChartPanel.this.msgInfo("更新", "该版本未提供安装器附件，已为你打开下载页。");
                    LiuYaoUpdate.openUrl(found.url);
                    dialog.dispose();
                    return;
                }
                laterBtn.setEnabled(false);
                installBtn.setEnabled(false);
                bar.setVisible(true);
                status.setVisible(true);
                status.setText("正在下载 0 MB / 0 MB");
                final String url = installer.url;
                final String digest = installer.digest == null ? "" : installer.digest;
                final String fallback = "liuyao-setup-" + found.tag.replaceAll("[^0-9.]", "") + ".exe";
                Thread worker = new Thread(() -> {
                    try {
                        java.io.File file = LiuYaoUpdate.download(url,
                                new java.io.File(System.getProperty("java.io.tmpdir"), "liuyao-update"),
                                fallback, (got, total) -> javax.swing.SwingUtilities.invokeLater(() -> {
                                    if (total > 0) {
                                        bar.setValue((int) Math.min(100, got * 100 / total));
                                        status.setText(String.format(java.util.Locale.ROOT, "正在下载 %.1f MB / %.1f MB",
                                                got / 1048576.0, total / 1048576.0));
                                    } else {
                                        bar.setIndeterminate(true);
                                        status.setText(String.format(java.util.Locale.ROOT, "正在下载 %.1f MB", got / 1048576.0));
                                    }
                                }), digest);
                        javax.swing.SwingUtilities.invokeLater(() -> {
                            bar.setIndeterminate(false);
                            bar.setValue(100);
                            status.setText("下载完成，正在启动安装程序…");
                            try {
                                // 不带 /silent：打开安装向导，仍可选择安装位置 / 桌面快捷方式 / 安装日志
                                new ProcessBuilder(file.getAbsolutePath()).start();
                            } catch (Exception ex) {
                                status.setText("启动安装程序失败：" + ex.getMessage());
                                installBtn.setEnabled(true);
                                laterBtn.setEnabled(true);
                                return;
                            }
                            dialog.dispose();
                            ChartPanel.this.showToast("已启动安装程序（可选择桌面快捷方式 / 安装日志）");
                        });
                    } catch (Exception ex) {
                        javax.swing.SwingUtilities.invokeLater(() -> {
                            bar.setIndeterminate(false);
                            bar.setVisible(false);
                            status.setText("下载失败：" + ex.getMessage() + "；可稍后重试或到发布页手动下载。");
                            installBtn.setEnabled(true);
                            laterBtn.setEnabled(true);
                        });
                    }
                }, "liuyao-download");
                worker.setDaemon(true);
                worker.start();
            });
            btns.add(laterBtn);
            btns.add(installBtn);
            card.add(javax.swing.Box.createVerticalStrut(12));
            card.add(btns);

            dialog.setContentPane(card);
            dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(),
                    javax.swing.KeyStroke.getKeyStroke("ESCAPE"), javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
            dialog.pack();
            dialog.setLocationRelativeTo(owner == null ? this : owner);
            dialog.setVisible(true);
        }

        // ── 更新日志 ────────────────────────────────────────────────────
        /** 读取随程序打包的「更新日志.txt」。 */
        private void loadChangelog() {
            if (this.changelog != null) {
                return;
            }
            java.util.List<String> out = new java.util.ArrayList<String>();
            try {
                java.io.File base = null;
                try {
                    java.io.File code = new java.io.File(ChartPanel.class.getProtectionDomain()
                            .getCodeSource().getLocation().toURI());
                    java.io.File dir = code.isFile() ? code.getParentFile() : code;
                    base = (dir != null && "app".equals(dir.getName()) && dir.getParentFile() != null)
                            ? dir.getParentFile() : dir;
                } catch (Exception ignored) { }
                java.io.File[] candidates = new java.io.File[]{
                        new java.io.File(LiuYaoHistory.home(), "更新日志.txt"),
                        base == null ? null : new java.io.File(base, "更新日志.txt"),
                        base == null ? null : new java.io.File(new java.io.File(base, "docs"), "更新日志.txt"),
                        new java.io.File("更新日志.txt"),
                        new java.io.File("docs/更新日志.txt")
                };
                for (java.io.File f : candidates) {
                    if (f != null && f.isFile()) {
                        out.addAll(java.nio.file.Files.readAllLines(f.toPath(), StandardCharsets.UTF_8));
                        break;
                    }
                }
            } catch (Exception ignored) { }
            if (out.isEmpty()) {
                out.add("更新日志");
                out.add("");
                out.add("未找到随程序打包的「更新日志.txt」文件。");
            }
            this.changelog = out;
        }

        private void openChangelog() {
            this.changelog = null;
            this.loadChangelog();
            this.changelogScroll = 0;
            this.openOverlay(8);
        }

        private void drawChangelogOverlay(Graphics2D graphics2D, Rectangle rectangle) {
            this.loadChangelog();
            this.overlayTitle(graphics2D, rectangle, "更新日志", "历次修改记录");
            float f = rectangle.x + 44;
            float f2 = rectangle.y + 112;
            float f3 = rectangle.width - 88;
            java.util.List<String> wrapped = new java.util.ArrayList<String>();
            for (String line : this.changelog) {
                if (line.trim().isEmpty()) {
                    wrapped.add("");
                } else if (line.startsWith("【v")) {
                    wrapped.add(line);
                } else {
                    boolean first = true;
                    for (String s : ChartPanel.wrap(graphics2D, line, f3 - 14.0f,
                            line.startsWith("  ") ? ChartPanel.body(12.0f) : ChartPanel.body(12.5f))) {
                        wrapped.add(first ? s : "    " + s.trim());
                        first = false;
                    }
                }
            }
            int lineH = 22;
            int visible = Math.max(1, (int)((rectangle.height - 112 - 88) / lineH));
            int maxScroll = Math.max(0, wrapped.size() - visible);
            if (this.changelogScroll > maxScroll) this.changelogScroll = maxScroll;
            if (this.changelogScroll < 0) this.changelogScroll = 0;
            for (int i = this.changelogScroll; i < wrapped.size(); i++) {
                if (f2 > rectangle.y + rectangle.height - 78) break;
                String s = wrapped.get(i);
                if (s.startsWith("【v")) {
                    ChartPanel.text(graphics2D, s, f, f2, ChartPanel.bodyBold(13.0f), CINNABAR);
                } else if (s.startsWith("====")) {
                    // 分隔线不画
                } else {
                    ChartPanel.text(graphics2D, s, f, f2, ChartPanel.body(12.0f), s.startsWith("  ") ? MUTED : INK);
                }
                f2 += lineH;
            }

            this.changelogVisible = visible;
            this.drawOverlayScrollBar(graphics2D, 1, rectangle.x + rectangle.width - 34, rectangle.y + 112,
                    rectangle.height - 112 - 86, wrapped.size(), visible, this.changelogScroll);            this.overlayButton(graphics2D, "chgClose", rectangle.x + rectangle.width - 160,
                    rectangle.y + rectangle.height - 64, 116, 40, "关闭", null, true);
        }

        // ── 历史记录 ────────────────────────────────────────────────────
        private void drawHistoryOverlay(Graphics2D graphics2D, Rectangle rectangle) {
            java.util.List<LiuYaoHistory.Entry> list = this.history == null ? java.util.Collections.emptyList() : this.history;
            this.overlayTitle(graphics2D, rectangle, "历史记录", "共 " + list.size() + " 盘 · 点击任一条载入");
            int n = rectangle.x + 36;
            int n2 = rectangle.y + 100;
            int n3 = rectangle.width - 72 - 22;
            int n4 = 44;
            int n5 = 9;
            if (this.historyOffset > Math.max(0, list.size() - n5)) {
                this.historyOffset = Math.max(0, list.size() - n5);
            }
            if (this.historyOffset < 0) {
                this.historyOffset = 0;
            }
            for (int i = 0; i < n5; i++) {
                int n6 = this.historyOffset + i;
                int n7 = n2 + i * n4;
                if (n6 < list.size()) {
                    LiuYaoHistory.Entry entry = list.get(n6);
                    String string = "his" + i;
                    this.registerOverlay(string, n, n7, n3 - 58, n4 - 4);
                    if (string.equals(this.hovered)) {
                        graphics2D.setColor(new Color(243, 231, 213));
                        graphics2D.fillRoundRect(n, n7, n3, n4 - 4, 9, 9);
                    } else if (i % 2 == 0) {
                        graphics2D.setColor(new Color(252, 248, 240, 150));
                        graphics2D.fillRoundRect(n, n7, n3, n4 - 4, 9, 9);
                    }
                    ChartPanel.text(graphics2D, entry.datetime, n + 16.0f, n7 + 26.0f, ChartPanel.body(11.0f), MUTED);
                    ChartPanel.text(graphics2D, this.ellipsis(graphics2D, entry.recordName(), 176.0f, ChartPanel.bodyBold(13.0f)), n + 142.0f, n7 + 26.0f, ChartPanel.bodyBold(13.0f), INK);
                    ChartPanel.text(graphics2D, entry.gua, n + 330.0f, n7 + 26.0f, ChartPanel.body(12.0f), MUTED);
                    if (entry.bian != null && !entry.bian.isEmpty()) {
                        ChartPanel.text(graphics2D, "→ " + entry.bian, n + 268.0f, n7 + 26.0f, ChartPanel.body(12.0f), MUTED);
                    }
                    ChartPanel.text(graphics2D, "动：" + (entry.moving == null || entry.moving.isEmpty() ? "无" : entry.moving), n + 470.0f, n7 + 26.0f, ChartPanel.body(10.0f), entry.moving != null && !entry.moving.isEmpty() && !"无".equals(entry.moving) ? CINNABAR : FAINT);
                    // 每行右侧「修改」按钮（图一红框位置）
                    int editX = n + n3 - 52;
                    int editY = n7 + 6;
                    String editId = "hisEditBtn" + i;
                    this.registerOverlay(editId, editX, editY, 48, 28);
                    boolean editHot = editId.equals(this.hovered);
                    graphics2D.setColor(editHot ? new Color(243, 231, 213) : new Color(255, 252, 245, 170));
                    graphics2D.fillRoundRect(editX, editY, 48, 28, 8, 8);
                    graphics2D.setColor(new Color(212, 194, 169));
                    graphics2D.setStroke(new BasicStroke(1.0f));
                    graphics2D.drawRoundRect(editX, editY, 48, 28, 8, 8);
                    ChartPanel.textCenter(graphics2D, "修改", editX + 24, editY + 19, ChartPanel.body(11.0f), editHot ? CINNABAR : MUTED);
                }
            }
            if (list.isEmpty()) {
                ChartPanel.textCenter(graphics2D, "暂无记录 · 摇一卦即自动存档", (float)(n + n3 / 2), n2 + 120, ChartPanel.body(12.0f), FAINT);
            }
            this.drawOverlayScrollBar(graphics2D, 3, rectangle.x + rectangle.width - 34, n2, n5 * n4 - 4,
                    list.size(), n5, this.historyOffset);
            graphics2D.setColor(new Color(223, 209, 187, 150));
            graphics2D.fillRect(rectangle.x + 36, rectangle.y + 512, rectangle.width - 72, 1);
            String string = list.isEmpty() ? "" : "第 " + (this.historyOffset + 1) + "–" + Math.min(list.size(), this.historyOffset + n5) + " 条 / 共 " + list.size();
            ChartPanel.text(graphics2D, string, rectangle.x + 40.0f, rectangle.y + 540.0f, ChartPanel.body(11.0f), FAINT);
            this.overlayButton(graphics2D, "impFile", rectangle.x + 36, rectangle.y + 546, 96, 38, "导入", null, false);
            this.overlayButton(graphics2D, "hisExport", rectangle.x + 140, rectangle.y + 546, 96, 38, "导出", null, false);
            this.overlayButton(graphics2D, "hisClear", rectangle.x + 244, rectangle.y + 546, 84, 38, "清空", null, false);
            this.overlayButton(graphics2D, "hisClose", rectangle.x + rectangle.width - 152, rectangle.y + 546, 116, 38, "关闭", null, false);
        }

        /** 顶部通用小按钮（辞典 / 万年历）。 */
        private void drawHeaderButton(Graphics2D g, String id, int x, int y, int w, int h, String text) {
            this.register(id, x, y, w, h);
            boolean hov = id.equals(this.hovered);
            g.setColor(hov ? new Color(178, 58, 47, 26) : new Color(255, 252, 245, 130));
            g.fillRoundRect(x, y, w, h, 9, 9);
            g.setColor(hov ? new Color(178, 58, 47, 170) : new Color(212, 194, 169));
            g.setStroke(new BasicStroke(1.0f));
            g.drawRoundRect(x, y, w, h, 9, 9);
            ChartPanel.textCenter(g, text, x + w / 2.0f, y + 24, ChartPanel.body(12.0f), hov ? CINNABAR : INK);
        }

        private void overlaySmallButton(Graphics2D g, String id, int x, int y, int w, int h, String label) {
            this.registerOverlay(id, x, y, w, h);
            boolean hov = id.equals(this.hovered);
            g.setColor(hov ? new Color(178, 58, 47, 26) : new Color(255, 252, 245, 160));
            g.fillRoundRect(x, y, w, h, 8, 8);
            g.setColor(hov ? new Color(178, 58, 47, 170) : new Color(212, 194, 169));
            g.setStroke(new BasicStroke(1.0f));
            g.drawRoundRect(x, y, w, h, 8, 8);
            ChartPanel.textCenter(g, label, x + w / 2.0f, y + h / 2 + 4.0f, ChartPanel.body(11.0f), hov ? CINNABAR : INK);
        }

        // ── 辞典 ──────────────────────────────────────────────────────
        private void drawDictionaryOverlay(Graphics2D graphics2D, Rectangle rectangle) {
            java.util.List<String> raw = this.dictionaryContent();
            if (this.dictDetailIndex >= 0 && this.dictDetailIndex < raw.size()) {
                this.drawDictionaryDetail(graphics2D, rectangle, raw, this.dictDetailIndex);
                return;
            }
            this.overlayTitle(graphics2D, rectangle, "辞典", "纳甲 · 六爻术语解释（点条目查看详解）");
            java.util.List<String> wrapped = new java.util.ArrayList<String>();
            java.util.List<Integer> levels = new java.util.ArrayList<Integer>();
            java.util.List<Integer> raws = new java.util.ArrayList<Integer>();
            int currentL1 = -1;
            for (int i = 0; i < raw.size(); i++) {
                String s = raw.get(i);
                int bar = s.indexOf('|');
                int level = Integer.parseInt(s.substring(0, bar));
                String text = s.substring(bar + 1);
                if (level == 1) {
                    currentL1 = i;
                    boolean collapsed = this.dictCollapsed.contains(Integer.valueOf(i));
                    wrapped.add((collapsed ? "＋ " : "－ ") + "【" + text + "】");
                    levels.add(Integer.valueOf(1));
                    raws.add(Integer.valueOf(i));
                } else if (level == 2) {
                    if (currentL1 >= 0 && this.dictCollapsed.contains(Integer.valueOf(currentL1))) {
                        continue;
                    }
                    wrapped.add("    · " + text);
                    levels.add(Integer.valueOf(2));
                    raws.add(Integer.valueOf(i));
                }
            }
            int lineH = 24;
            int listTop = rectangle.y + 112;
            int visible = Math.max(1, (rectangle.height - 112 - 24) / lineH);
            int maxScroll = Math.max(0, wrapped.size() - visible);
            this.dictScroll = Math.max(0, Math.min(maxScroll, this.dictScroll));
            for (int r = 0; r < visible; r++) {
                int idx = this.dictScroll + r;
                if (idx >= wrapped.size()) {
                    break;
                }
                int lvl = levels.get(idx).intValue();
                int rawIdx = raws.get(idx).intValue();
                String hoverId = (lvl == 1 ? "dictT" : "dictD") + rawIdx;
                boolean hov = hoverId.equals(this.hovered);
                float tx = rectangle.x + 44.0f + (lvl == 1 ? 0 : 18);
                float ty = listTop + r * lineH + 16;
                Font font = lvl == 1 ? ChartPanel.bodyBold(14.0f) : ChartPanel.bodyBold(12.5f);
                Color color = lvl == 1 ? CINNABAR : (hov ? CINNABAR : INK);
                ChartPanel.text(graphics2D, wrapped.get(idx), tx, ty, font, color);
                this.registerOverlay(hoverId, rectangle.x + 38, listTop + r * lineH, rectangle.width - 86, lineH);
            }
            this.drawOverlayScrollBar(graphics2D, 5, rectangle.x + rectangle.width - 34, listTop,
                    visible * lineH - 4, wrapped.size(), visible, this.dictScroll);
        }

        /** 辞典条目详解页（三级内容）。 */
        private void drawDictionaryDetail(Graphics2D graphics2D, Rectangle rectangle, java.util.List<String> raw, int itemIndex) {
            String s = raw.get(itemIndex);
            int bar = s.indexOf('|');
            String itemText = s.substring(bar + 1);
            String parentText = "";
            for (int i = itemIndex - 1; i >= 0; i--) {
                String p = raw.get(i);
                if (p.startsWith("1|")) {
                    parentText = p.substring(2);
                    break;
                }
            }
            this.overlayTitle(graphics2D, rectangle, itemText, "辞典 · " + parentText);
            int width = rectangle.width - 112;
            java.util.List<String> wrapped = new java.util.ArrayList<String>();
            for (int i = itemIndex + 1; i < raw.size(); i++) {
                String line = raw.get(i);
                if (line.startsWith("1|") || line.startsWith("2|")) {
                    break;
                }
                if (!line.startsWith("3|")) {
                    continue;
                }
                String text = line.substring(2);
                java.util.List<String> wl = ChartPanel.wrap(graphics2D, (wrapped.isEmpty() ? "· " : "· ") + text,
                        (float) width, ChartPanel.body(12.0f));
                wrapped.addAll(wl);
            }
            this.dictDrawn = wrapped;
            int lineH = 24;
            int listTop = rectangle.y + 112;
            int visible = Math.max(1, (rectangle.height - 112 - 76) / lineH);
            int maxScroll = Math.max(0, wrapped.size() - visible);
            this.dictDetailScroll = Math.max(0, Math.min(maxScroll, this.dictDetailScroll));
            for (int r = 0; r < visible; r++) {
                int idx = this.dictDetailScroll + r;
                if (idx >= wrapped.size()) {
                    break;
                }
                ChartPanel.text(graphics2D, wrapped.get(idx), rectangle.x + 44, listTop + r * lineH + 16,
                        ChartPanel.body(12.0f), INK);
            }
            this.drawOverlayScrollBar(graphics2D, 6, rectangle.x + rectangle.width - 34, listTop,
                    visible * lineH - 4, wrapped.size(), visible, this.dictDetailScroll);
            this.overlaySmallButton(graphics2D, "dictBack", rectangle.x + 40, rectangle.y + rectangle.height - 54,
                    110, 34, "‹ 返回列表");
        }
        private java.util.List<String> dictionaryContent() {
            java.util.List<String> out = new java.util.ArrayList<String>();
            out.add("1|象");
            out.add("2|纳甲");
            out.add("3|将八经卦配以天干地支作为装卦基础；内卦（初、二、三爻）与外卦（四、五、上爻）纳支不同，六爻排盘依此定纳甲。");
            out.add("2|八宫纳甲表");
            out.add("3|乾：内卦 甲子、甲寅、甲辰；外卦 壬午、壬申、壬戌");
            out.add("3|坤：内卦 乙未、乙巳、乙卯；外卦 癸丑、癸亥、癸酉");
            out.add("3|震：内卦 庚子、庚寅、庚辰；外卦 庚午、庚申、庚戌");
            out.add("3|巽：内卦 辛丑、辛亥、辛酉；外卦 辛未、辛巳、辛卯");
            out.add("3|坎：内卦 戊寅、戊辰、戊午；外卦 戊申、戊戌、戊子");
            out.add("3|离：内卦 己卯、己丑、己亥；外卦 己酉、己未、己巳");
            out.add("3|艮：内卦 丙辰、丙午、丙申；外卦 丙戌、丙子、丙寅");
            out.add("3|兑：内卦 丁巳、丁卯、丁丑；外卦 丁亥、丁酉、丁未");
            out.add("2|六爻爻象");
            out.add("3|6=老阴（动）、7=少阳（静）、8=少阴（静）、9=老阳（动）；自初爻向上装卦，老阴变阳、老阳变阴。");
            out.add("2|六亲");
            out.add("3|以本宫五行为“我”：生我者父母，同我者兄弟，我生者子孙，我克者妻财，克我者官鬼。");
            out.add("2|六神");
            out.add("3|青龙（木）、朱雀（火）、勾陈（土）、螣蛇（土）、白虎（金）、玄武（水），按日干起六神。");
            out.add("2|世应");
            out.add("3|世爻代表自己/主方，应爻代表所问之人或事；世应生克与旺衰为断卦要点。");
            out.add("2|伏神·飞神");
            out.add("3|用神不上卦时取本宫首卦对应之爻为伏神，伏神之上为飞神；分飞生伏、伏生飞、飞克伏、伏克飞、比和。");
            out.add("2|动爻·变爻");
            out.add("3|动爻为事之发端，变爻为事之趋向；变爻可与本爻论化进、化退、回头生克、化空、化墓、化冲、化合。");
            out.add("2|反吟·伏吟");
            out.add("3|卦变反吟：乾↔巽、坎↔离、震↔兑、艮↔坤；卦变伏吟：乾↔震。爻变相冲为爻反吟，变同支为伏吟。");
            out.add("2|变卦卦宫");
            out.add("3|变卦自有卦宫与五行；本应用六亲以本卦（本宫）五行来定，变卦卦宫在标题下方仅作参考。");
            out.add("2|六十四卦与八宫");
            out.add("3|上下两个经卦相重成六十四卦；每卦分属八宫，各有本宫、一世至五世、游魂、归魂。");
            out.add("1|理");
            out.add("2|用神·原神·忌神·仇神");
            out.add("3|用神为所占之事；生用神者为原神；克用神者为忌神；生忌神者为仇神。");
            out.add("2|旺相休囚死");
            out.add("3|以月建五行为准：同我旺，月生我相，我生月休，我克月囚，月克我死。");
            out.add("2|日辰生克");
            out.add("3|日辰对爻：同支为临日，同五行为比和，生我日生，克我日克，我克日耗；我生日泄不单独标注。");
            out.add("2|月建生克");
            out.add("3|月建为当月节令五行：同支为临月，同五行为比和，月生、月克、月耗；月破为与月建相冲；另有月合、月刑、月害（需开启“日月害”）。");
            out.add("2|六合");
            out.add("3|子丑、寅亥、卯戌、辰酉、巳申、午未相合。");
            out.add("2|三合局");
            out.add("3|申子辰合水、亥卯未合木、寅午戌合火、巳酉丑合金；动爻与日、月凑齐三支可论三合局。");
            out.add("2|六冲");
            out.add("3|子午、丑未、寅申、卯酉、辰戌、巳亥相冲。");
            out.add("2|相刑");
            out.add("3|子卯相刑；寅巳申三刑；丑戌未三刑；辰午酉亥自刑。");
            out.add("2|六害");
            out.add("3|子未、丑午、寅巳、卯辰、申亥、酉戌相害。");
            out.add("2|月破·日破·暗动");
            out.add("3|与月建相冲为月破，与日辰相冲为日破；旺相静爻被日冲为暗动。");
            out.add("2|旬空");
            out.add("3|按日柱定旬空（甲子旬空戌亥、甲戌旬空申酉……），出空、填实之期方可论用。");
            out.add("2|入墓");
            out.add("3|木墓未、火墓戌、土墓辰、金墓丑、水墓辰；日辰为墓为日墓，月建为墓为月墓（可在设置中关闭“月墓成立”）。");
            out.add("2|化进·化退");
            out.add("3|寅化卯、巳化午、申化酉、亥化子、丑化辰、辰化未、未化戌、戌化丑为化进；反向为化退。");
            out.add("2|回头生克·化空墓冲合");
            out.add("3|动爻变出之爻生本爻为回头生、克本爻为回头克；变爻旬空为化空，临墓为化墓，与本爻相冲为化冲，相合为化合。");
            out.add("2|六冲卦·六合卦");
            out.add("3|六冲卦多主散，六合卦多主合；仍以用神旺衰、动静生克定吉凶。");
            out.add("2|神煞");
            out.add("3|常见有天乙贵人、驿马、桃花、文昌、羊刃、劫煞、亡神、禄神、华盖等；仅作辅助参考。");
            return out;
        }
        // ── 万年历 ────────────────────────────────────────────────────
        private void calShift(int months) {
            java.time.YearMonth ym = java.time.YearMonth.of(this.calYear, this.calMonth).plusMonths(months);
            int y = ym.getYear();
            if (y < 1900) {
                y = 1900;
                ym = java.time.YearMonth.of(1900, 1);
            } else if (y > 2100) {
                y = 2100;
                ym = java.time.YearMonth.of(2100, 12);
            }
            this.calYear = ym.getYear();
            this.calMonth = ym.getMonthValue();
            this.calAdjustSelected();
        }

        private void calAdjustSelected() {
            int day = this.calSelected == null ? 1 : this.calSelected.getDayOfMonth();
            int len = java.time.YearMonth.of(this.calYear, this.calMonth).lengthOfMonth();
            this.calSelected = LocalDate.of(this.calYear, this.calMonth, Math.max(1, Math.min(len, day)));
        }

        private void drawCalendarOverlay(Graphics2D graphics2D, Rectangle rectangle) {
            this.sbKind = 0;
            this.overlayTitle(graphics2D, rectangle, "万年历", "查日子 · 农历 · 干支 · 建除宜忌");
            int x = rectangle.x + 40;
            int y = rectangle.y + 96;
            int innerW = rectangle.width - 80;
            this.overlaySmallButton(graphics2D, "calPrevY", x, y, 54, 28, "‹ 年");
            this.overlaySmallButton(graphics2D, "calPrevM", x + 60, y, 54, 28, "‹ 月");
            this.overlaySmallButton(graphics2D, "calNextM", x + innerW - 114, y, 54, 28, "月 ›");
            this.overlaySmallButton(graphics2D, "calNextY", x + innerW - 54, y, 54, 28, "年 ›");
            ChartPanel.textCenter(graphics2D, this.calYear + "年" + this.calMonth + "月", x + innerW / 2.0f, y + 20,
                    ChartPanel.display(20.0f), INK);
            String[] wk = {"日", "一", "二", "三", "四", "五", "六"};
            int cw = innerW / 7;
            int weekY = y + 44;
            for (int i = 0; i < 7; i++) {
                ChartPanel.textCenter(graphics2D, wk[i], x + i * cw + cw / 2.0f, weekY, ChartPanel.bodyBold(11.0f),
                        (i == 0 || i == 6) ? CINNABAR : MUTED);
            }
            int gridY = y + 54;
            int cellH = 56;
            LocalDate first = LocalDate.of(this.calYear, this.calMonth, 1);
            int offset = first.getDayOfWeek().getValue() % 7;
            int days = java.time.YearMonth.of(this.calYear, this.calMonth).lengthOfMonth();
            LocalDate today = LocalDate.now();
            for (int d = 1; d <= days; d++) {
                LocalDate date = LocalDate.of(this.calYear, this.calMonth, d);
                int cellIndex = offset + d - 1;
                int col = cellIndex % 7;
                int row = cellIndex / 7;
                int cx = x + col * cw;
                int cy = gridY + row * cellH;
                boolean sel = date.equals(this.calSelected);
                boolean isToday = date.equals(today);
                this.registerOverlay("calD" + date.format(DateTimeFormatter.BASIC_ISO_DATE), cx, cy, cw - 4, cellH - 4);
                if (sel) {
                    graphics2D.setColor(new Color(178, 58, 47, 18));
                    graphics2D.fillRoundRect(cx, cy, cw - 4, cellH - 4, 8, 8);
                    graphics2D.setColor(new Color(178, 58, 47, 180));
                    graphics2D.setStroke(new BasicStroke(1.5f));
                } else if (isToday) {
                    graphics2D.setColor(new Color(168, 130, 70, 16));
                    graphics2D.fillRoundRect(cx, cy, cw - 4, cellH - 4, 8, 8);
                    graphics2D.setColor(new Color(168, 130, 70, 160));
                    graphics2D.setStroke(new BasicStroke(1.0f));
                } else {
                    graphics2D.setStroke(new BasicStroke(1.0f));
                }
                if (sel || isToday) {
                    graphics2D.drawRoundRect(cx, cy, cw - 4, cellH - 4, 8, 8);
                }
                boolean weekend = col == 0 || col == 6;
                ChartPanel.textCenter(graphics2D, String.valueOf(d), cx + (cw - 4) / 2.0f, cy + 19,
                        ChartPanel.display(15.0f).deriveFont(1), weekend ? CINNABAR : INK);
                LiuYaoCalendar.Lunar lunar = LiuYaoCalendar.solarToLunar(date);
                ChartPanel.textCenter(graphics2D, lunar.term != null ? lunar.term : lunar.dayName,
                        cx + (cw - 4) / 2.0f, cy + 35, ChartPanel.bodyBold(9.0f), lunar.term != null ? GOLD : MUTED);
                LiuYaoCore.FourPillars dayPillars = LiuYaoCore.FourPillars.of(date.atTime(12, 0));
                ChartPanel.textCenter(graphics2D, dayPillars.day.text(), cx + (cw - 4) / 2.0f, cy + 50,
                        ChartPanel.bodyBold(8.8f), MUTED);
            }
            LocalDate sel = this.calSelected == null ? LocalDate.now() : this.calSelected;
            LiuYaoCalendar.Lunar sl = LiuYaoCalendar.solarToLunar(sel);
            LiuYaoCore.FourPillars sp = LiuYaoCore.FourPillars.of(sel.atTime(12, 0));
            int jc = LiuYaoCalendar.jianchuIndex(sp.month.branch, sp.day.branch);
            String wd = "星期" + wk[sel.getDayOfWeek().getValue() % 7];
            int dy = gridY + 6 * cellH + 26;
            ChartPanel.text(graphics2D, sel.getYear() + "年" + sel.getMonthValue() + "月" + sel.getDayOfMonth() + "日 "
                    + wd + " · 农历 " + sl.monthName + sl.dayName, x, dy, ChartPanel.bodyBold(12.5f), INK);
            dy += 26;
            ChartPanel.text(graphics2D, "干支 " + sp.year.text() + "年 " + sp.month.text() + "月 " + sp.day.text()
                    + "日 · 生肖" + LiuYaoCalendar.ANIMALS[sp.year.branch % 12], x, dy, ChartPanel.bodyBold(11.0f), MUTED);
            dy += 24;
            ChartPanel.text(graphics2D, "建除 " + LiuYaoCalendar.JIANCHU[jc] + "日（"
                    + (LiuYaoCalendar.isHuangDao(jc) ? "黄道日" : "黑道日") + "） · 冲"
                    + LiuYaoCalendar.chongAnimal(sp.day.branch) + " · 煞" + LiuYaoCalendar.shaFang(sp.day.branch),
                    x, dy, ChartPanel.bodyBold(11.0f), MUTED);
            dy += 26;
            for (String line : ChartPanel.wrap(graphics2D, "宜：" + LiuYaoCalendar.JIANCHU_YI[jc],
                    (float) innerW, ChartPanel.bodyBold(11.0f))) {
                ChartPanel.text(graphics2D, line, x, dy, ChartPanel.bodyBold(11.0f), new Color(63, 111, 78));
                dy += 20;
            }
            for (String line : ChartPanel.wrap(graphics2D, "忌：" + LiuYaoCalendar.JIANCHU_JI[jc],
                    (float) innerW, ChartPanel.bodyBold(11.0f))) {
                ChartPanel.text(graphics2D, line, x, dy, ChartPanel.bodyBold(11.0f), CINNABAR);
                dy += 20;
            }
            int by = rectangle.y + rectangle.height - 60;
            this.overlayButton(graphics2D, "calUse", x, by, 110, 38, "用此日", null, true);
            this.overlayButton(graphics2D, "calToday", x + 126, by, 88, 38, "今天", null, false);
            this.overlayButton(graphics2D, "calClose", rectangle.x + rectangle.width - 150, by, 110, 38, "关闭", null, false);
        }
        // ── 设置（显示设置移到顶部入口）──────────────────────────────────
        private void drawSettingsOverlay(Graphics2D graphics2D, Rectangle rectangle) {
            this.overlayTitle(graphics2D, rectangle, "设置", "显示与标注");
            int n = rectangle.x + 40;
            int w = rectangle.width - 80;
            int listTop = rectangle.y + 110;
            String[] ids = {"setFu", "setKong", "setDay", "setPo", "setTomb", "setNote", "setTombMonth",
                    "setShenSha", "setRiYueHai", "setFuFanYin", "setSanHe", "setDetailMode", "setAutoUpdate", "setChartOnly"};
            String[] labels = {"显示伏神", "标注旬空", "标注日冲", "标注月破", "标注入墓", "断卦注解", "月墓成立",
                    "显示神煞", "日月害", "伏反吟（卦变）", "三合局",
                    "详解：" + (this.detailMode == 0 ? "飞伏同页" : "飞伏分页"),
                    "启动时自动检查更新", "仅排盘（不填档案 / 不强制姓名问题 / 禁止表格导出）"};
            boolean[] states = {this.showFu, this.showKong, this.showDayClash, this.showPo, this.showTomb, this.showNotes,
                    this.tombMonthOn, this.showShenSha, this.showRiYueHai, this.showFuFanYin, this.showSanHe,
                    this.detailMode == 0, this.autoUpdate, this.chartOnly};
            int total = ids.length;
            this.settingsScroll = Math.max(0, Math.min(Math.max(0, total - SETTINGS_VISIBLE), this.settingsScroll));
            for (int r = 0; r < SETTINGS_VISIBLE; r++) {
                int idx = this.settingsScroll + r;
                if (idx >= total) {
                    break;
                }
                this.overlaySwitch(graphics2D, ids[idx], n, listTop + r * 34, w, labels[idx], states[idx]);
            }
            this.drawOverlayScrollBar(graphics2D, 4, rectangle.x + rectangle.width - 34, listTop,
                    SETTINGS_VISIBLE * 34 - 4, total, SETTINGS_VISIBLE, this.settingsScroll);
            int n3 = rectangle.y + 410;
            ChartPanel.text(graphics2D, "日冲：旺为暗动，衰为日破", n, n3, ChartPanel.body(11.0f), FAINT);
            ChartPanel.text(graphics2D, "入墓：日墓 / 月墓", n, n3 + 20, ChartPanel.body(11.0f), FAINT);
            ChartPanel.text(graphics2D, "注解：日月刑冲合害 · 旺衰 · 动变", n, n3 + 40, ChartPanel.body(11.0f), FAINT);
            ChartPanel.text(graphics2D, "点击任一爻行可看逐爻详断", n, n3 + 60, ChartPanel.body(11.0f), FAINT);
            this.overlayButton(graphics2D, "feedbackDlg", rectangle.x + 40, rectangle.y + rectangle.height - 96, 104, 40, "Bug & 建议", null, false);
            this.overlayButton(graphics2D, "openChangelog", rectangle.x + 152, rectangle.y + rectangle.height - 96, 104, 40, "更新日志", null, false);
            this.overlayButton(graphics2D, "checkUpdate", rectangle.x + 264, rectangle.y + rectangle.height - 96, 104, 40, "检查更新", null, false);
            this.overlayButton(graphics2D, "setClose", rectangle.x + rectangle.width - 160, rectangle.y + rectangle.height - 96, 116, 40, "关闭", null, true);
            int ay = rectangle.y + rectangle.height - 26;
            boolean hq = "copyQQ".equals(this.hovered);
            ChartPanel.text(graphics2D, "QQ：3226960965（点击复制）", n, ay, ChartPanel.body(11.0f), hq ? CINNABAR : MUTED);
            this.registerOverlay("copyQQ", n - 4, ay - 16, 196, 24);
            boolean hm = "copyMail".equals(this.hovered);
            ChartPanel.text(graphics2D, "邮箱：whc666x@gmail.com（点击复制）", n + 205, ay, ChartPanel.body(11.0f), hm ? CINNABAR : MUTED);
            this.registerOverlay("copyMail", n + 201, ay - 16, 290, 24);
        }
        /** 竖列开关行（左文字 + 右滑动开关）。 */
        private void overlaySwitch(Graphics2D graphics2D, String id, int x, int y, int w, String label, boolean on) {
            int h = 32;
            this.registerOverlay(id, x, y, w, h);
            boolean hov = id.equals(this.hovered);
            if (hov) {
                graphics2D.setColor(new Color(178, 58, 47, 10));
                graphics2D.fillRoundRect(x, y, w, h, 8, 8);
            }
            ChartPanel.text(graphics2D, label, x + 8, y + 21, ChartPanel.body(12.5f), INK);
            int sw = 46;
            int sh = 24;
            int sx = x + w - sw - 6;
            int sy = y + (h - sh) / 2;
            graphics2D.setColor(on ? CINNABAR : new Color(214, 205, 190));
            graphics2D.fillRoundRect(sx, sy, sw, sh, sh, sh);
            int knob = sh - 4;
            int kx = on ? sx + sw - knob - 2 : sx + 2;
            graphics2D.setColor(new Color(255, 253, 248));
            graphics2D.fillOval(kx, sy + 2, knob, knob);
        }
        private void overlayToggle(Graphics2D graphics2D, String string, int n, int n2, int n3, String string2, boolean bl) {
            int n4 = 32;
            this.registerOverlay(string, n, n2, n3, n4);
            boolean bl2 = string.equals(this.hovered);
            if (bl2) {
                graphics2D.setColor(new Color(168, 130, 70, 10));
                graphics2D.fillRoundRect(n, n2, n3, n4, 8, 8);
            }
            int n5 = n + 8;
            int n6 = n2 + 7;
            if (bl) {
                graphics2D.setColor(CINNABAR);
                graphics2D.fillRoundRect(n5, n6, 18, 18, 5, 5);
                graphics2D.setColor(new Color(255, 248, 238));
                graphics2D.setStroke(new BasicStroke(2.0f, 1, 1));
                graphics2D.drawLine(n5 + 4, n6 + 9, n5 + 8, n6 + 13);
                graphics2D.drawLine(n5 + 8, n6 + 13, n5 + 14, n6 + 5);
            } else {
                graphics2D.setColor(new Color(255, 252, 245));
                graphics2D.fillRoundRect(n5, n6, 18, 18, 5, 5);
                graphics2D.setColor(new Color(201, 184, 161));
                graphics2D.setStroke(new BasicStroke(1.0f));
                graphics2D.drawRoundRect(n5, n6, 18, 18, 5, 5);
            }
            ChartPanel.text(graphics2D, string2, n + 36, n2 + 21, ChartPanel.body(12.0f), bl ? INK : MUTED);
        }

        // ── 卦名选择（八宫 64 卦）──────────────────────────────────────
        private void drawHexagramPicker(Graphics2D graphics2D, Rectangle rectangle) {
            String string = this.namePickTarget == 0 ? "选择本卦" : "选择变卦";
            this.overlayTitle(graphics2D, rectangle, string, "按八宫排列 · 点卦名选取");
            int n = rectangle.x + 24;
            int n2 = rectangle.y + 100;
            for (int p = 0; p < 8; ++p) {
                int n3 = n + p % 2 * 398;
                int n4 = n2 + p / 2 * 180;
                graphics2D.setColor(new Color(251, 246, 235, 200));
                graphics2D.fillRoundRect(n3, n4, 386, 172, 12, 12);
                graphics2D.setColor(new Color(223, 209, 187, 160));
                graphics2D.setStroke(new BasicStroke(1.0f));
                graphics2D.drawRoundRect(n3, n4, 386, 172, 12, 12);
                ChartPanel.text(graphics2D, LiuYaoCore.PALACE_NAME[p] + "宫", n3 + 16.0f, n4 + 24.0f, ChartPanel.bodyBold(12.0f), CINNABAR);
                int n5 = LiuYaoCore.PALACE_TRIGRAM[p];
                int n6 = n5 | n5 << 3;
                for (int s = 0; s < 8; ++s) {
                    int n7 = n6 ^ LiuYaoApp.BIAN_MASK[s];
                    String string2 = LiuYaoCore.NAME_BY_BITS[n7 >> 3 & 7][n7 & 7];
                    int n8 = n3 + 10 + s % 2 * 186;
                    int n9 = n4 + 32 + s / 2 * 33;
                    int n10 = this.namePickTarget == 0 ? this.benBits : this.bianBits;
                    boolean bl = n10 == n7;
                    String string3 = "hx" + p + "_" + s;
                    this.registerOverlay(string3, n8, n9, 178, 30);
                    boolean bl2 = string3.equals(this.hovered);
                    graphics2D.setColor(bl ? new Color(178, 58, 47, 26) : (bl2 ? new Color(243, 231, 213) : new Color(255, 253, 248, 200)));
                    graphics2D.fillRoundRect(n8, n9, 178, 30, 8, 8);
                    graphics2D.setColor(bl ? new Color(178, 58, 47, 150) : new Color(216, 199, 176));
                    graphics2D.setStroke(new BasicStroke(1.0f));
                    graphics2D.drawRoundRect(n8, n9, 178, 30, 8, 8);
                    ChartPanel.textCenter(graphics2D, string2, (float)n8 + 89.0f, n9 + 19, ChartPanel.body(11.5f), bl ? CINNABAR : (bl2 ? CINNABAR : INK));
                }
            }
            if (this.namePickTarget == 1) {
                this.overlayButton(graphics2D, "hxNone", rectangle.x + rectangle.width / 2 - 90, rectangle.y + rectangle.height - 56, 180, 38, "无变卦（静卦）", null, false);
            }
        }
        // ── 爻位详解 ────────────────────────────────────────────────────
        /** 飞神详解行（含可选的「神煞」行，受设置控制）。 */
        private java.util.List<String> detailFeiLines(int n) {
            java.util.List<String> out = new java.util.ArrayList<String>(this.analysis.rows[n - 1].detail);
            if (this.showShenSha) {
                java.util.List<String> sha = this.analysis.rows[n - 1].shenSha;
                String line = "神煞：" + (sha.isEmpty() ? "无" : String.join("、", sha));
                int at = -1;
                for (int i = 0; i < out.size(); i++) {
                    if (out.get(i).startsWith("日辰：")) {
                        at = i;
                        break;
                    }
                }
                if (at >= 0) {
                    out.add(at + 1, line);
                } else {
                    out.add(line);
                }
            }
            return out;
        }

        /** 伏神的详解行。 */
        private java.util.List<String> fuDetailLines(LiuYaoCore.Row row) {
            java.util.List<String> out = new java.util.ArrayList<String>();
            if (row.fuShen.isEmpty()) {
                return out;
            }
            LiuYaoCore.FuShen fu = row.fuShen.get(0);
            out.add("伏神　" + fu.relation + "　" + fu.naJia + fu.elementName);
            out.add("飞神　" + row.relation + "　" + row.naJia.textWithElement());
            int monthElem = this.chart.pillars.month.element();
            int dayElem = this.chart.pillars.day.element();
            out.add("伏神旺衰：月建" + this.chart.pillars.month.text() + "（" + LiuYaoCore.WUXING[monthElem] + "）→ "
                    + LiuYaoAux.wangShuai(monthElem, fu.element) + "　" + LiuYaoAux.dayAction(dayElem, fu.element));
            if (this.yongFu && this.yongPos == row.position) {
                out.add("伏神为用神：以伏神为用，飞神影响减弱。");
            }
            return out;
        }

        /** 图片风格下拉框（自绘：纸色圆角、细边框、朱红焦点、右侧箭头；弹出列表同样着色）。 */
        private static final class PaperCombo extends javax.swing.JComboBox<String> {
            private static final long serialVersionUID = 1L;

            PaperCombo(String[] items) {
                super(items);
                this.setUI(new javax.swing.plaf.basic.BasicComboBoxUI() {
                    @Override
                    protected javax.swing.JButton createArrowButton() {
                        javax.swing.JButton b = new javax.swing.JButton();
                        b.setVisible(false);
                        b.setPreferredSize(new java.awt.Dimension(0, 0));
                        b.setMaximumSize(new java.awt.Dimension(0, 0));
                        return b;
                    }

                    @Override
                    public void paintCurrentValue(java.awt.Graphics g, java.awt.Rectangle bounds, boolean hasFocus) {
                    }

                    @Override
                    public void paintCurrentValueBackground(java.awt.Graphics g, java.awt.Rectangle bounds, boolean hasFocus) {
                    }
                });
                this.setFont(ChartPanel.body(13.0f));
                this.setForeground(INK);
                this.setOpaque(false);
                this.setFocusable(true);
                this.setBorder(javax.swing.BorderFactory.createEmptyBorder(6, 10, 6, 30));
                this.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, 38));
                this.setPreferredSize(new java.awt.Dimension(300, 38));
                this.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
                this.setRenderer(new javax.swing.DefaultListCellRenderer() {
                    private static final long serialVersionUID = 1L;

                    @Override
                    public java.awt.Component getListCellRendererComponent(javax.swing.JList<?> list, Object value,
                            int index, boolean isSelected, boolean cellHasFocus) {
                        java.awt.Component c = super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                        javax.swing.JLabel l = (javax.swing.JLabel) c;
                        l.setFont(ChartPanel.body(13.5f));
                        l.setForeground(isSelected ? new java.awt.Color(255, 250, 240) : INK);
                        l.setBackground(isSelected ? CINNABAR : new java.awt.Color(255, 253, 248));
                        l.setBorder(javax.swing.BorderFactory.createEmptyBorder(6, 10, 6, 10));
                        return l;
                    }
                });
            }

            @Override
            public void paint(java.awt.Graphics g) {
                // 完全自绘，绕过系统 LAF 的默认下拉框绘制
                paintComponent(g);
            }

            @Override
            protected void paintComponent(java.awt.Graphics graphics) {
                java.awt.Graphics2D g2 = (java.awt.Graphics2D) graphics.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setColor(new java.awt.Color(255, 253, 248));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                g2.setColor(this.isFocusOwner() ? new java.awt.Color(178, 58, 47, 170) : new java.awt.Color(216, 199, 176));
                g2.setStroke(new java.awt.BasicStroke(this.isFocusOwner() ? 1.4f : 1.0f));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
                String text = this.getSelectedItem() == null ? "" : String.valueOf(this.getSelectedItem());
                g2.setFont(this.getFont());
                g2.setColor(INK);
                java.awt.FontMetrics fm = g2.getFontMetrics();
                String draw = text;
                int avail = getWidth() - 46;
                if (avail > 0 && fm.stringWidth(draw) > avail) {
                    while (draw.length() > 1 && fm.stringWidth(draw + "…") > avail) {
                        draw = draw.substring(0, draw.length() - 1);
                    }
                    draw = draw + "…";
                }
                int ty = (getHeight() + fm.getAscent() - fm.getDescent()) / 2;
                g2.drawString(draw, 12, ty);
                int cx = getWidth() - 20;
                int cy = getHeight() / 2;
                g2.setStroke(new java.awt.BasicStroke(1.6f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
                g2.setColor(MUTED);
                g2.drawLine(cx - 5, cy - 3, cx, cy + 3);
                g2.drawLine(cx, cy + 3, cx + 5, cy - 3);
                g2.dispose();
            }
        }

        /** 带框内提示文字的输入框（必填 / 非必填 等）。 */
        private static final class HintField extends javax.swing.JTextField {
            private static final long serialVersionUID = 1L;
            private final String hint;

            HintField(String value, String hint) {
                super(value == null ? "" : value);
                this.hint = hint == null ? "" : hint;
                this.setFont(ChartPanel.body(13.0f));
                this.setBackground(new java.awt.Color(255, 253, 248));
                this.setForeground(INK);
                this.setCaretColor(CINNABAR);
                this.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                        javax.swing.BorderFactory.createLineBorder(new java.awt.Color(212, 194, 169)),
                        javax.swing.BorderFactory.createEmptyBorder(6, 10, 6, 10)));
            }

            @Override
            protected void paintComponent(java.awt.Graphics graphics) {
                super.paintComponent(graphics);
                if (this.hint.isEmpty() || (this.getText() != null && !this.getText().isEmpty())) {
                    return;
                }
                java.awt.Graphics2D g2 = (java.awt.Graphics2D) graphics.create();
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setColor(FAINT);
                g2.setFont(ChartPanel.body(12.0f));
                java.awt.FontMetrics fm = g2.getFontMetrics();
                g2.drawString(this.hint, this.getInsets().left + 2,
                        (this.getHeight() + fm.getAscent() - fm.getDescent()) / 2);
                g2.dispose();
            }
        }

        /** 宣纸风格按钮（自绘，避免 Windows LAF 忽略背景色）。 */
        private static final class PaperButton extends javax.swing.JButton {
            private static final long serialVersionUID = 1L;
            private boolean primary;

            void setPrimary(boolean value) {
                if (this.primary != value) {
                    this.primary = value;
                    this.setForeground(value ? new Color(255, 250, 240) : INK);
                    this.repaint();
                }
            }

            PaperButton(String text, boolean primary) {
                super(text);
                this.primary = primary;
                this.setFont(ChartPanel.body(13.0f));
                this.setForeground(primary ? new Color(255, 250, 240) : INK);
                this.setFocusPainted(false);
                this.setContentAreaFilled(false);
                this.setBorderPainted(false);
                this.setOpaque(false);
                this.setBorder(javax.swing.BorderFactory.createEmptyBorder(9, 22, 9, 22));
                this.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
                this.setRolloverEnabled(true);
            }

            @Override
            protected void paintComponent(java.awt.Graphics graphics) {
                java.awt.Graphics2D g2 = (java.awt.Graphics2D) graphics.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                if (this.primary) {
                    g2.setColor(this.getModel().isRollover() ? CINNABAR_DARK : CINNABAR);
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                } else {
                    g2.setColor(new Color(255, 253, 248));
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                    g2.setColor(new Color(212, 194, 169));
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                }
                g2.dispose();
                super.paintComponent(graphics);
            }
        }

        /** 画弹层滚动条并登记拖动/翻页区域；total/visible/scroll 用调用方自己的单位。 */
        private void drawOverlayScrollBar(Graphics2D g, int kind, int x, int trackY, int trackH, int total, int visible, int scroll) {
            if (total <= visible || trackH <= 0) {
                if (this.sbKind == kind) {
                    this.sbKind = 0;
                }
                return;
            }
            int maxScroll = Math.max(1, total - visible);
            int thumbH = Math.max(36, (int)((long)trackH * visible / Math.max(1, total)));
            int thumbY = trackY + (int)((long)(trackH - thumbH) * Math.min(Math.max(0, scroll), maxScroll) / maxScroll);
            this.sbKind = kind;
            this.sbX = x;
            this.sbTrackY = trackY;
            this.sbTrackH = trackH;
            this.sbThumbY = thumbY;
            this.sbThumbH = thumbH;
            this.sbMaxScroll = maxScroll;
            this.sbPage = Math.max(1, visible / 2);
            g.setColor(new Color(232, 221, 204));
            g.fillRoundRect(x, trackY, 8, trackH, 8, 8);
            g.setColor(this.sbDragging ? new Color(141, 43, 36) : new Color(178, 58, 47, 150));
            g.fillRoundRect(x, thumbY, 8, thumbH, 8, 8);
            if (thumbY > trackY) {
                this.registerOverlay("sbUp", x - 6, trackY, 22, thumbY - trackY);
            }
            if (thumbY + thumbH < trackY + trackH) {
                this.registerOverlay("sbDown", x - 6, thumbY + thumbH, 22, trackY + trackH - thumbY - thumbH);
            }
            this.registerOverlay("sbThumb", x - 6, thumbY - 2, 22, thumbH + 4);
        }

        private int sbOverlayForKind(int kind) {
            return kind == 1 ? 8 : (kind == 2 ? 4 : (kind == 3 ? 3 : (kind == 4 ? 5 : ((kind == 5 || kind == 6) ? 9 : -1))));
        }

        private int scrollValue() {
            switch (this.sbKind) {
                case 1:
                    return this.changelogScroll;
                case 2:
                    return this.detailScroll;
                case 3:
                    return this.historyOffset;
                case 4:
                    return this.settingsScroll;
                case 5:
                    return this.dictScroll;
                default:
                    return 0;
            }
        }

        private void setScrollValue(int v) {
            int value = Math.max(0, Math.min(this.sbMaxScroll, v));
            switch (this.sbKind) {
                case 1:
                    if (this.changelogScroll != value) {
                        this.changelogScroll = value;
                        this.repaint();
                    }
                    break;
                case 2:
                    if (this.detailScroll != value) {
                        this.detailScroll = value;
                        this.repaint();
                    }
                    break;
                case 3:
                    if (this.historyOffset != value) {
                        this.historyOffset = value;
                        this.repaint();
                    }
                    break;
                case 4:
                    if (this.settingsScroll != value) {
                        this.settingsScroll = value;
                        this.repaint();
                    }
                    break;
                case 5:
                    if (this.dictScroll != value) {
                        this.dictScroll = value;
                        this.repaint();
                    }
                    break;
                default:
                    break;
            }
        }

        /** 鼠标是否落在当前弹层滚动条滑块上（拖动用）。 */
        private boolean sbHitThumb(java.awt.Point point) {
            if (this.sbKind == 0 || this.overlay != this.sbOverlayForKind(this.sbKind)) {
                return false;
            }
            return point.x >= this.sbX - 6 && point.x <= this.sbX + 18
                    && point.y >= this.sbThumbY - 2 && point.y <= this.sbThumbY + this.sbThumbH + 2;
        }

        /** 应用风格弹窗：统一替代系统 JOptionPane。返回所选按钮下标（关闭/ESC 为 -1）。 */
        private int msgDialog(String title, String message, int kind, String[] options, int primaryIndex) {
            final int[] result = new int[]{-1};
            java.awt.Window owner = javax.swing.SwingUtilities.getWindowAncestor(this);
            final javax.swing.JDialog dialog = new javax.swing.JDialog(owner, title,
                    java.awt.Dialog.ModalityType.APPLICATION_MODAL);
            dialog.setUndecorated(true);
            dialog.setBackground(new java.awt.Color(0, 0, 0, 0));
            final Color paper = new Color(255, 253, 248);
            javax.swing.JPanel card = new javax.swing.JPanel(new java.awt.BorderLayout(0, 12)) {
                @Override
                protected void paintComponent(java.awt.Graphics graphics) {
                    java.awt.Graphics2D g2 = (java.awt.Graphics2D) graphics.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(paper);
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 18, 18);
                    g2.setColor(BORDER);
                    g2.setStroke(new BasicStroke(1.0f));
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 18, 18);
                    g2.dispose();
                }
            };
            card.setOpaque(false);
            card.setBorder(javax.swing.BorderFactory.createEmptyBorder(20, 26, 18, 26));

            javax.swing.JPanel head = new javax.swing.JPanel(new java.awt.BorderLayout());
            head.setOpaque(false);
            javax.swing.JLabel titleLabel = new javax.swing.JLabel(title);
            titleLabel.setFont(ChartPanel.display(19.0f));
            titleLabel.setForeground(INK);
            titleLabel.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                    javax.swing.BorderFactory.createMatteBorder(0, 4, 0, 0, CINNABAR),
                    javax.swing.BorderFactory.createEmptyBorder(0, 10, 0, 0)));
            head.add(titleLabel, java.awt.BorderLayout.WEST);
            javax.swing.JLabel closeLabel = new javax.swing.JLabel("×");
            closeLabel.setFont(ChartPanel.body(18.0f));
            closeLabel.setForeground(MUTED);
            closeLabel.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
            closeLabel.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseClicked(java.awt.event.MouseEvent mouseEvent) {
                    dialog.dispose();
                }
            });
            head.add(closeLabel, java.awt.BorderLayout.EAST);

            String color = kind == 2 ? "#B23A2F" : (kind == 1 ? "#A88246" : "#2A251F");
            String html = "<html><body style='width:360px;font-family:Microsoft YaHei UI;font-size:13px;color:" + color + "'>"
                    + escHtml(message).replace("\n", "<br>") + "</body></html>";
            javax.swing.JLabel body = new javax.swing.JLabel(html);
            body.setVerticalAlignment(javax.swing.SwingConstants.TOP);
            body.setBorder(javax.swing.BorderFactory.createEmptyBorder(2, 12, 2, 8));

            javax.swing.JPanel buttons = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 10, 0));
            buttons.setOpaque(false);
            javax.swing.JButton defaultBtn = null;
            for (int i = 0; i < options.length; i++) {
                final int idx = i;
                final javax.swing.JButton button = new PaperButton(options[i], i == primaryIndex);
                if (i == primaryIndex) {
                    defaultBtn = button;
                }
                button.addActionListener(actionEvent -> {
                    result[0] = idx;
                    dialog.dispose();
                });
                buttons.add(button);
            }
            card.add(head, java.awt.BorderLayout.NORTH);
            card.add(body, java.awt.BorderLayout.CENTER);
            card.add(buttons, java.awt.BorderLayout.SOUTH);
            dialog.setContentPane(card);
            if (defaultBtn != null) {
                dialog.getRootPane().setDefaultButton(defaultBtn);
            }
            dialog.getRootPane().registerKeyboardAction(actionEvent -> dialog.dispose(),
                    javax.swing.KeyStroke.getKeyStroke("ESCAPE"), javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
            dialog.pack();
            dialog.setLocationRelativeTo(owner == null ? this : owner);
            dialog.setVisible(true);
            return result[0];
        }

        private String escHtml(String s) {
            if (s == null) {
                return "";
            }
            return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        }

        private void msgInfo(String title, String message) {
            this.msgDialog(title, message, 0, new String[]{"确定"}, 0);
        }

        private void msgWarn(String title, String message) {
            this.msgDialog(title, message, 1, new String[]{"确定"}, 0);
        }

        private void msgError(String title, String message) {
            this.msgDialog(title, message, 2, new String[]{"确定"}, 0);
        }

        private int msgAsk(String title, String message, String[] options, int primaryIndex) {
            return this.msgDialog(title, message, 0, options, primaryIndex);
        }

        private void drawDetailOverlay(Graphics2D graphics2D, Rectangle rectangle) {
            int n = Math.max(1, Math.min(6, this.detailPos));
            LiuYaoCore.Row row = this.chart.rows.get(n - 1);
            this.overlayTitle(graphics2D, rectangle, "第 " + LiuYaoAux.Li(n) + " 爻 详解",
                    this.chart.ben.name + " · " + row.shen + " · " + row.relation + " · " + row.naJia.textWithElement()
                            + " · " + (row.yang ? "阳" : "阴") + (row.moving ? "动" : "静"));
            float f = rectangle.x + 44;
            float f2 = rectangle.y + 124;
            float f3 = rectangle.width - 88;

            // 内容：飞神 / 伏神 按设置拼接；伏神为用神时优先展示伏神
            java.util.List<String> fei = this.detailFeiLines(n);
            java.util.List<String> fu = this.fuDetailLines(row);
            java.util.List<String> lines = new java.util.ArrayList<String>();
            if (this.detailMode == 1) {
                // 不同页：一次只显示一种
                if (this.detailSide == 1) {
                    if (fu.isEmpty()) {
                        lines.add("此爻无伏神。");
                    } else {
                        lines.addAll(fu);
                    }
                } else {
                    lines.addAll(fei);
                }
            } else if (fu.isEmpty()) {
                lines.addAll(fei);
            } else if (this.yongFu && this.yongPos == n) {
                lines.addAll(fu);
                lines.add("──────── 飞神 ────────");
                lines.addAll(fei);
            } else {
                lines.addAll(fei);
                lines.add("──────── 伏神 ────────");
                lines.addAll(fu);
            }

            // 先做自动换行，再按 detailScroll 裁剪
            java.util.List<String> wrapped = new java.util.ArrayList<String>();
            java.util.List<Boolean> dot = new java.util.ArrayList<Boolean>();
            for (String string : lines) {
                if (string.startsWith("────────")) {
                    wrapped.add(string);
                    dot.add(Boolean.FALSE);
                } else {
                    for (String string2 : ChartPanel.wrap(graphics2D, string, f3 - 14.0f, ChartPanel.body(12.5f))) {
                        wrapped.add(string2);
                        dot.add(Boolean.TRUE);
                    }
                }
            }
            int visible = Math.max(1, (int)((rectangle.height - 124 - 84) / 28.0f));
            int maxScroll = Math.max(0, wrapped.size() - visible);
            if (this.detailScroll > maxScroll) {
                this.detailScroll = maxScroll;
            }
            if (this.detailScroll < 0) {
                this.detailScroll = 0;
            }
            for (int i = this.detailScroll; i < wrapped.size(); i++) {
                if (f2 > (float)(rectangle.y + rectangle.height - 84)) {
                    break;
                }
                if (dot.get(i)) {
                    graphics2D.setColor(new Color(178, 58, 47, 90));
                    graphics2D.fillOval((int)f, (int)f2 - 6, 4, 4);
                }
                boolean divider = !dot.get(i);
                ChartPanel.text(graphics2D, wrapped.get(i), f + 12.0f, f2, ChartPanel.body(12.5f),
                        divider ? new Color(168, 130, 70) : INK);
                f2 += 24.0f;
            }
            this.drawOverlayScrollBar(graphics2D, 2, rectangle.x + rectangle.width - 34, rectangle.y + 112,
                    rectangle.height - 112 - 88, wrapped.size(), visible, this.detailScroll);

            boolean bl = this.yongPos == n;
            this.overlayButton(graphics2D, "detYong", rectangle.x + 44, rectangle.y + rectangle.height - 64, 132, 40,
                    bl && !this.yongFu ? "取消用神" : "定为用神", null, true);
            boolean hasFu = !this.chart.rows.get(n - 1).fuShen.isEmpty();
            if (hasFu) {
                boolean fuOn = this.yongPos == n && this.yongFu;
                this.overlayButton(graphics2D, "detFuYong", rectangle.x + 184, rectangle.y + rectangle.height - 64, 132, 40,
                        fuOn ? "取消伏神用神" : "伏神为用神", null, false);
            }
            String string3 = this.yongPos == 0 ? "当前未定用神" : "当前用神：第 " + LiuYaoAux.Li(this.yongPos) + " 爻";
            ChartPanel.text(graphics2D, string3, rectangle.x + 336.0f, rectangle.y + rectangle.height - 76.0f, ChartPanel.body(9.5f), MUTED);
            if (this.detailMode == 1) {
                this.overlayButton(graphics2D, "detSide", rectangle.x + 326, rectangle.y + rectangle.height - 64, 130, 40,
                        this.detailSide == 1 ? "看飞神" : "看伏神", null, false);
            }
            this.overlayButton(graphics2D, "detClose", rectangle.x + rectangle.width - 160, rectangle.y + rectangle.height - 96, 116, 40, "关闭", null, false);
        }

        // ══════════════════════════════════════════════════════════════════
        //  弹层点击
        // ══════════════════════════════════════════════════════════════════
        private void handleOverlay(String string) {
            // 任何以 Close 结尾的命中区域都视为关闭（右上角 ×、各弹层底部关闭键）
            if (string.endsWith("Close")) {
                this.closeOverlay();
                return;
            }
            switch (string) {
                case "ovClose": 
                case "detClose": {
                    this.closeOverlay();
                    return;
                }
                case "setFu": {
                    this.showFu = !this.showFu;
                    this.repaint();
                    return;
                }
                case "setKong": {
                    this.showKong = !this.showKong;
                    this.repaint();
                    return;
                }
                case "setDay": {
                    this.showDayClash = !this.showDayClash;
                    this.repaint();
                    return;
                }
                case "setPo": {
                    this.showPo = !this.showPo;
                    this.repaint();
                    return;
                }
                case "setTomb": {
                    this.showTomb = !this.showTomb;
                    this.repaint();
                    return;
                }
                case "setNote": {
                    this.showNotes = !this.showNotes;
                    this.repaint();
                    return;
                }
                case "setTombMonth": {
                    this.tombMonthOn = !this.tombMonthOn;
                    this.rebuildAnalysis();
                    this.repaint();
                    return;
                }
                case "setRiYueHai": {
                    this.showRiYueHai = !this.showRiYueHai;
                    this.rebuildAnalysis();
                    this.repaint();
                    return;
                }
                case "setFuFanYin": {
                    this.showFuFanYin = !this.showFuFanYin;
                    this.rebuildAnalysis();
                    this.repaint();
                    return;
                }
                case "setSanHe": {
                    this.showSanHe = !this.showSanHe;
                    this.rebuildAnalysis();
                    this.repaint();
                    return;
                }
                case "openChangelog": {
                    this.openChangelog();
                    return;
                }
                case "sbUp": {
                    this.setScrollValue(this.scrollValue() - this.sbPage);
                    return;
                }
                case "sbDown": {
                    this.setScrollValue(this.scrollValue() + this.sbPage);
                    return;
                }
                case "sbThumb": {
                    return;
                }
                case "chgDown": {
                    this.changelogScroll = this.changelogScroll + Math.max(1, this.changelogVisible / 2);
                    this.repaint();
                    return;
                }
                case "checkUpdate": {
                    this.checkUpdate(true);
                    return;
                }
                case "setAutoUpdate": {
                    this.autoUpdate = !this.autoUpdate;
                    LiuYaoApp.saveAutoUpdatePref(this.autoUpdate);
                    this.repaint();
                    return;
                }
                case "setShenSha": {
                    this.showShenSha = !this.showShenSha;
                    this.repaint();
                    return;
                }
                case "chartLock": {
                    if (this.chartLocked) {
                        this.chartLocked = false;
                        this.showToast("已解锁：点击任一爻修改爻象，改完再点锁定重排");
                    } else {
                        this.chartLocked = true;
                        this.setChart(LiuYaoCore.chart(this.chart.time, this.chart.values), false);
                        this.showToast("已锁定并重排");
                    }
                    this.repaint();
                    return;
                }
                case "setChartOnly": {
                    if (!this.loggedIn) {
                        this.msgWarn("需要登录", "未登录只能使用仅排盘。请先登录 / 注册后再关闭仅排盘。");
                        return;
                    }
                    this.chartOnly = !this.chartOnly;
                    LiuYaoApp.saveChartOnlyPref(this.chartOnly);
                    this.repaint();
                    return;
                }
                case "avatarMenu": {
                    if (this.loggedIn) {
                        this.showAccountDialog();
                    } else {
                        this.showAuthDialog(false);
                    }
                    return;
                }
                case "feedbackDlg": {
                    this.showFeedbackDialog();
                    return;
                }
                case "copyQQ": {
                    this.copyToClipboard("3226960965", "已复制作者 QQ：3226960965");
                    return;
                }
                case "copyMail": {
                    this.copyToClipboard("whc666x@gmail.com", "已复制邮箱：whc666x@gmail.com");
                    return;
                }
                case "openAppDir": {
                    try {
                        java.awt.Desktop.getDesktop().open(this.appDir());
                    } catch (Exception ex) {
                        try {
                            new ProcessBuilder("explorer.exe", this.appDir().getAbsolutePath()).start();
                        } catch (Exception ignored) { }
                    }
                    return;
                }
                case "setDetailMode": {
                    this.detailMode = this.detailMode == 0 ? 1 : 0;
                    this.detailScroll = 0;
                    this.repaint();
                    return;
                }
                case "cmtSave": {
                    this.saveComment();
                    return;
                }
                case "hxNone": {
                    this.bianBits = -1;
                    this.closeOverlay();
                    this.repaint();
                    return;
                }

                case "expPng": {
                    this.closeOverlay();
                    this.save();
                    return;
                }
                case "expTxt": {
                    this.closeOverlay();
                    this.exportText(0);
                    return;
                }
                case "expMd": {
                    this.closeOverlay();
                    this.exportText(1);
                    return;
                }
                case "expHtml": {
                    this.closeOverlay();
                    this.exportText(2);
                    return;
                }
                case "expCopy": {
                    this.closeOverlay();
                    this.copyText();
                    return;
                }
                case "expAiPrompt": {
                    this.closeOverlay();
                    this.copyAiPrompt();
                    return;
                }
                case "expAiJson": {
                    this.closeOverlay();
                    this.exportAiJson();
                    return;
                }
                case "aiPrompt": {
                    this.copyAiPrompt();
                    return;
                }
                case "setUser": {
                    this.askUser();
                    return;
                }
                case "expPrint": {
                    this.closeOverlay();
                    this.printChart();
                    return;
                }
                case "hisEdit": {
                    this.closeOverlay();
                    this.editChartInfo();
                    return;
                }
                case "editChart": {
                    this.editChartInfo();
                    return;
                }
                case "expTraining": {
                    this.exportTraining();
                    return;
                }
                case "hisExport": {
                    if (this.chartOnly) {
                        int r = this.msgAsk("导出", "仅排盘模式：不提供表格导出", new String[]{"Markdown (.md)", "编码 (.txt)", "取消"}, 0);
                        if (r == 0) {
                            this.exportHistory();
                        } else if (r == 1) {
                            this.exportCodes();
                        }
                    } else {
                        int r = this.msgAsk("导出", "选择导出格式", new String[]{"Markdown (.md)", "编码 (.txt)", "简道云表格 (.xlsx)", "取消"}, 0);
                        if (r == 0) {
                            this.exportHistory();
                        } else if (r == 1) {
                            this.exportCodes();
                        } else if (r == 2) {
                            this.exportSheet();
                        }
                    }
                    return;
                }
                case "hisAll": {
                    this.exportHistory();
                    return;
                }
                case "impFile": {
                    this.importRecords();
                    return;
                }
                case "expCodes": {
                    this.exportCodes();
                    return;
                }
                case "hisClear": {
                    this.history = new java.util.ArrayList<>();
                    LiuYaoHistory.save(this.history);
                    this.historyOffset = 0;
                    this.showToast("历史已清空");
                    return;
                }
                case "hisUp": {
                    this.historyOffset = Math.max(0, this.historyOffset - 1);
                    this.repaint();
                    return;
                }
                case "hisDown": {
                    this.historyOffset = Math.min(Math.max(0, (this.history == null ? 0 : this.history.size()) - 9), this.historyOffset + 1);
                    this.repaint();
                    return;
                }
                case "detYong": {
                    this.setYongPos(this.yongPos == this.detailPos && !this.yongFu ? 0 : this.detailPos);
                    this.repaint();
                    return;
                }
                case "detSide": {
                    this.detailSide = this.detailSide == 1 ? 0 : 1;
                    this.detailScroll = 0;
                    this.repaint();
                    return;
                }
                case "detFuYong": {
                    if (this.yongPos == this.detailPos && this.yongFu) {
                        this.yongPos = 0;
                        this.yongFu = false;
                    } else {
                        this.yongPos = this.detailPos;
                        this.yongFu = true;
                    }
                    this.syncAuxFlags();
            this.analysis = new LiuYaoAux.Analysis(this.chart, this.yongPos, this.yongFu);
                    this.repaint();
                    return;
                }
                case "calPrevY": {
                    this.calShift(-12);
                    this.repaint();
                    return;
                }
                case "calPrevM": {
                    this.calShift(-1);
                    this.repaint();
                    return;
                }
                case "calNextM": {
                    this.calShift(1);
                    this.repaint();
                    return;
                }
                case "calNextY": {
                    this.calShift(12);
                    this.repaint();
                    return;
                }
                case "calToday": {
                    LocalDate now = LocalDate.now();
                    this.calSelected = now;
                    this.calYear = now.getYear();
                    this.calMonth = now.getMonthValue();
                    this.repaint();
                    return;
                }
                case "calUse": {
                    if (this.calSelected != null) {
                        if (this.view == 0) {
                            this.entryTime = LocalDateTime.of(this.calSelected, this.entryTime.toLocalTime());
                        } else {
                            this.setChart(LiuYaoCore.chart(LocalDateTime.of(this.calSelected, this.chart.time.toLocalTime()),
                                    this.chart.values), false);
                        }
                        this.closeOverlay();
                        this.showToast("已设为 " + this.calSelected + " 的起卦时间");
                    }
                    return;
                }
                default: {
                    if (string.startsWith("calD")) {
                        try {
                            this.calSelected = LocalDate.parse(string.substring(4), DateTimeFormatter.BASIC_ISO_DATE);
                            this.calYear = this.calSelected.getYear();
                            this.calMonth = this.calSelected.getMonthValue();
                            this.repaint();
                        } catch (Exception ignored) { }
                        return;
                    }
                    if (string.startsWith("hx")) {
                        String[] stringArray = string.substring(2).split("_");
                        int n = Integer.parseInt(stringArray[0]);
                        int n2 = Integer.parseInt(stringArray[1]);
                        int n3 = LiuYaoCore.PALACE_TRIGRAM[n];
                        int n4 = n3 | n3 << 3;
                        int n5 = n4 ^ LiuYaoApp.BIAN_MASK[n2];
                        if (this.namePickTarget == 0) {
                            this.benBits = n5;
                        } else {
                            this.bianBits = n5;
                        }
                        this.closeOverlay();
                        this.repaint();
                        return;
                    }
                    if (string.startsWith("hisEditBtn")) {
                        int n = Integer.parseInt(string.substring(10));
                        int n2 = this.historyOffset + n;
                        if (this.history != null && n2 >= 0 && n2 < this.history.size()) {
                            this.editHistoryEntry(n2);
                        }
                    } else if (string.startsWith("his")) {
                        int n = Integer.parseInt(string.substring(3));
                        int n2 = this.historyOffset + n;
                        if (this.history != null && n2 >= 0 && n2 < this.history.size()) {
                            this.loadHistoryEntry(this.history.get(n2));
                            this.closeOverlay();
                            this.showToast("已载入 " + this.history.get(n2).datetime);
                        }
                    }
                }
            }
        }

        // ══════════════════════════════════════════════════════════════════
        //  起卦（四种方式）
        // ══════════════════════════════════════════════════════════════════
        private boolean startCast() {
            if (!this.confirmBeforeNewCast()) {
                return false;
            }
            this.question = this.questionInput.getText() == null ? "" : this.questionInput.getText().trim();
            this.hostName = this.nameInput.getText() == null ? "" : this.nameInput.getText().trim();
            this.hostGender = this.male ? "\u7537" : "\u5973";
            this.entryError = "";
            // 起卦前必填校验：问题、卦主姓名（强制中文），仅排盘模式下全部跳过
            if (!this.chartOnly) {
                if (this.question.isEmpty()) {
                    this.entryError = "请填写占卜问题（必填）";
                    this.repaint();
                    return false;
                }
                if (this.hostName.isEmpty()) {
                    this.entryError = "请填写卦主姓名（必填）";
                    this.repaint();
                    return false;
                }
                if (!this.hostName.matches("[\u4e00-\u9fa5]{2,5}")) {
                    this.entryError = "卦主姓名须为 2–5 个汉字（完整姓名）";
                    this.repaint();
                    return false;
                }
                // 起卦前收集档案信息（必填项）
                if (!this.archiveReady) {
                    if (!this.askArchive()) {
                        return false;
                    }
                    this.archiveReady = true;
                }
            } else {
                this.archiveReady = true;
            }
            if (this.method == 4) {
                String code = this.codeInput.getText() == null ? "" : this.codeInput.getText().trim();
                int[] values = LiuYaoCore.valuesOfChartCode(code);
                if (values == null) {
                    this.msgError("编码错误", "编码不正确：" + (code.isEmpty() ? "（空）" : code)
                            + "\\n应为 4 位数字（本卦码+变卦码），可加一位用神码 a–f。");
                    return false;
                }
                this.pendingYongPos = values[6];   // 编码里的用神位码，起卦后自动定为用神
                this.enterChart(this.entryTime, new int[]{values[0], values[1], values[2], values[3], values[4], values[5]});
                return true;
            }
            if (this.method == 3) {
                ManualDialog manualDialog = new ManualDialog(SwingUtilities.getWindowAncestor(this), new int[]{7, 7, 7, 7, 7, 7});
                int[] nArray = manualDialog.showDialog();
                if (nArray == null) {
                    return false;
                }
                this.enterChart(this.entryTime, nArray);
                return true;
            }
            if (this.method == 2) {
                if (this.benBits < 0) {
                    this.entryError = "请先选择本卦";
                    this.repaint();
                    return false;
                }
                this.enterChart(this.entryTime, LiuYaoApp.valuesOfHexagrams(this.benBits, this.bianBits));
                return true;
            }
            if (this.method == 1) {
                if (this.onlineShaking) {
                    // 停止：三枚铜钱各定正/背，正面数 0..3 → 6/7/8/9，得一爻
                    this.stopShaking();
                    if (this.onlineValues == null || this.onlineCount >= 6) {
                        this.onlineValues = new int[6];
                        this.onlineCount = 0;
                    }
                    int n = 0;
                    for (int i = 0; i < 3; i++) {
                        boolean face = java.util.concurrent.ThreadLocalRandom.current().nextBoolean();
                        this.coinFaces[i] = face ? 0 : 1;
                        if (face) {
                            n++;
                        }
                    }
                    this.onlineValues[this.onlineCount] = 6 + n;
                    ++this.onlineCount;
                    if (this.onlineCount >= 6) {
                        int[] nArray = this.onlineValues;
                        this.onlineValues = null;
                        this.onlineCount = 0;
                        this.enterChart(this.entryTime, nArray);
                    } else {
                        this.repaint();
                    }
                    return true;
                }
                if (this.onlineValues == null || this.onlineCount >= 6) {
                    this.onlineValues = new int[6];
                    this.onlineCount = 0;
                }
                this.startShaking();
                return true;
            }
            this.enterChart(this.entryTime, LiuYaoApp.tossAll());
            return true;
        }

        /** 成卦并切到盘面。 */
        private void enterChart(LocalDateTime localDateTime, int[] nArray) {
            LiuYaoCore.Chart chart = LiuYaoCore.chart(localDateTime, nArray);
            // 新卦：清空上一卦的解评（历史/导入载入不走这里，会带上原来的解评）
            this.comment = "";
            this.commentSaved = "";
            this.commentDirty = false;
            if (this.commentArea != null) {
                this.commentArea.setText("");
            }
            this.detailScroll = 0;
            this.stopShaking();
            this.benBits = -1;
            this.bianBits = -1;
            this.archiveReady = false;
            // 起新卦：入口页的 问题 / 性别 / 姓名 复位（本卦记录仍用上面已保存的 question/hostName/hostGender）
            if (this.questionInput != null) {
                this.questionInput.setText("");
            }
            if (this.nameInput != null) {
                this.nameInput.setText("");
            }
            if (this.codeInput != null) {
                this.codeInput.setText("");
            }
            this.male = true;
            this.yongPos = this.pendingYongPos;
            this.pendingYongPos = 0;
            this.yongFu = false;
            this.view = 1;
            this.chartLocked = true;
            this.entryError = "";
            this.onlineValues = null;
            this.onlineCount = 0;
            this.sample = false;
            if (this.chartQuestionInput != null && !this.question.equals(this.chartQuestionInput.getText())) {
                this.chartQuestionInput.setText(this.question);
            }
            this.layoutEntryInputs();
            this.setChart(chart, true);
            this.showToast("六爻已成");
        }

        // ══════════════════════════════════════════════════════════════════
        //  导出
        // ══════════════════════════════════════════════════════════════════
        private void exportText(int n) {
            String string = n == 0 ? "txt" : (n == 1 ? "md" : "html");
            String string2 = n == 0 ? "导出文字盘" : (n == 1 ? "导出 Markdown" : "导出 HTML");
            JFileChooser jFileChooser = new JFileChooser();
            jFileChooser.setDialogTitle(string2);
            jFileChooser.setSelectedFile(new File("六爻排盘_" + this.chart.time.format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm")) + "." + string));
            if (jFileChooser.showSaveDialog(this) != 0) {
                return;
            }
            File file = jFileChooser.getSelectedFile();
            if (!file.getName().toLowerCase(Locale.ROOT).endsWith("." + string)) {
                file = new File(file.getParentFile(), file.getName() + "." + string);
            }
            try {
                String string3 = n == 0
                        ? LiuYaoText.plain(this.chart, this.analysis, this.question, this.hostName, this.genderText(), this.comment)
                        : (n == 1
                        ? LiuYaoText.markdown(this.chart, this.analysis, this.question, this.hostName, this.genderText(), this.comment)
                        : LiuYaoText.html(this.chart, this.analysis, this.question, this.hostName, this.genderText(), this.comment));
                Files.write(file.toPath(), string3.getBytes(StandardCharsets.UTF_8));
                this.msgInfo("导出成功", "已导出：\n" + file.getAbsolutePath());
            }
            catch (IOException iOException) {
                this.msgError("导出失败", "导出失败：" + iOException.getMessage());
            }
        }

        private void exportHistory() {
            JFileChooser jFileChooser = new JFileChooser();
            jFileChooser.setDialogTitle("导出历史记录");
            jFileChooser.setSelectedFile(new File("六爻历史_" + LocalDate.now() + ".md"));
            if (jFileChooser.showSaveDialog(this) != 0) {
                return;
            }
            File file = jFileChooser.getSelectedFile();
            if (!file.getName().toLowerCase(Locale.ROOT).endsWith(".md")) {
                file = new File(file.getParentFile(), file.getName() + ".md");
            }
            try {
                java.util.List<LiuYaoHistory.Entry> list = this.history == null ? LiuYaoHistory.load() : this.history;
                Files.write(file.toPath(), LiuYaoText.markdownAll(list).getBytes(StandardCharsets.UTF_8));
                this.msgInfo("导出成功", "已导出 " + list.size() + " 条记录：\n" + file.getAbsolutePath());
            }
            catch (IOException iOException) {
                this.msgError("导出失败", "导出失败：" + iOException.getMessage());
            }
        }

        private void copyText() {
            try {
                Toolkit.getDefaultToolkit().getSystemClipboard()
                        .setContents(new StringSelection(LiuYaoText.plain(this.chart, this.analysis, this.question, this.hostName, this.genderText(), this.comment)), null);
                this.showToast("文字盘已复制到剪贴板");
            }
            catch (RuntimeException runtimeException) {
                this.showToast("复制失败：" + runtimeException.getMessage());
            }
        }

        /** 把界面选项同步到断卦辅助层。 */
        private void syncAuxFlags() {
            LiuYaoAux.showRiYueHai = this.showRiYueHai;
            LiuYaoAux.showFuFanYin = this.showFuFanYin;
            LiuYaoAux.tombMonthOn = this.tombMonthOn;
            LiuYaoAux.showSanHe = this.showSanHe;
        }

        private void rebuildAnalysis() {
            this.syncAuxFlags();
            if (this.chart != null) {
                this.syncAuxFlags();
            this.analysis = new LiuYaoAux.Analysis(this.chart, this.yongPos, this.yongFu);
            }
        }

        /** 应用所在目录（解压/安装目录，含 exe、app、runtime、server）。 */
        private java.io.File appDir() {
            String ap = System.getProperty("jpackage.app-path", "");
            if (!ap.isEmpty()) {
                java.io.File f = new java.io.File(ap).getAbsoluteFile();
                if (f.getParentFile() != null) {
                    return f.getParentFile();
                }
            }
            String override = System.getProperty("liuyao.appdir", "");
            if (!override.isEmpty()) {
                return new java.io.File(override).getAbsoluteFile();
            }
            return new java.io.File(System.getProperty("user.dir", ".")).getAbsoluteFile();
        }

        /** 把本程序加入 .md/.txt/.html/.xlsx 的「打开方式」列表（HKCU，不改默认）。 */
        private void registerOpenWith() {
            try {
                java.io.File exe = new java.io.File(this.appDir(), "六爻排盘.exe");
                if (!exe.isFile()) {
                    return;
                }
                String key = "HKCU\\Software\\Classes\\Applications\\六爻排盘.exe";
                String cmd = "\\\"" + exe.getAbsolutePath() + "\\\" \\\"%1\\\"";
                this.regAdd(key, "/ve", "/d", "六爻排盘", "/f");
                this.regAdd(key, "/v", "FriendlyAppName", "/d", "六爻排盘", "/f");
                for (String ext : new String[]{".md", ".txt", ".html", ".htm", ".xlsx"}) {
                    this.regAdd(key + "\\SupportedTypes", "/v", ext, "/d", "", "/f");
                }
                this.regAdd(key + "\\shell\\open\\command", "/ve", "/d", cmd, "/f");
            } catch (Exception ignored) { }
        }

        private void regAdd(String key, String... tail) {
            try {
                java.util.List<String> cmd = new java.util.ArrayList<>();
                cmd.add("reg");
                cmd.add("add");
                cmd.add(key);
                for (String s : tail) {
                    cmd.add(s);
                }
                ProcessBuilder pb = new ProcessBuilder(cmd);
                pb.redirectErrorStream(true);
                pb.redirectOutput(ProcessBuilder.Redirect.DISCARD);
                pb.start();
            } catch (Exception ignored) { }
        }

        /** 本地后端：服务器地址是本机且应用目录带 server/ 时，未运行则自动启动（供本地管理后台使用）。 */
        private void ensureLocalServer() {
            String url = LiuYaoAuth.serverUrl();
            boolean local = url.startsWith("http://127.0.0.1") || url.startsWith("http://localhost");
            if (!local) {
                return;
            }
            try {
                java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url + "/").openConnection();
                c.setConnectTimeout(700);
                c.setReadTimeout(700);
                c.getResponseCode();
                c.disconnect();
                return;
            } catch (Exception notRunning) {
                // 未运行 → 尝试用应用自带 server 启动
            }
            java.io.File base = this.appDir();
            java.io.File dir = new java.io.File(base, "server");
            java.io.File jar = new java.io.File(dir, "liuyao-server.jar");
            if (!jar.isFile()) {
                return;
            }
            String java = new java.io.File(base, "runtime\\bin\\javaw.exe").getAbsolutePath();
            if (!new java.io.File(java).isFile()) {
                java = new java.io.File(base, "runtime\\bin\\java.exe").getAbsolutePath();
            }
            if (!new java.io.File(java).isFile()) {
                java = "java";
            }
            try {
                ProcessBuilder pb = new ProcessBuilder(java, "-Dfile.encoding=UTF-8", "-jar", jar.getAbsolutePath());
                pb.directory(dir);
                pb.redirectErrorStream(true);
                pb.redirectOutput(new java.io.File(dir, "server.log"));
                pb.start();
            } catch (Exception ignored) { }
        }

        /** 头像绘制（裁剪为圆形；无图则用账号首字）。 */
        private void drawAvatar(Graphics2D g2, int x, int y, int size) {
            java.awt.Shape old = g2.getClip();
            g2.setClip(new java.awt.geom.Ellipse2D.Float(x, y, size, size));
            if (this.avatarImage != null) {
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g2.drawImage(this.avatarImage, x, y, size, size, null);
            } else {
                g2.setColor(CINNABAR);
                g2.fillOval(x, y, size, size);
                String ch = this.authAccount == null || this.authAccount.isEmpty() ? "?" : this.authAccount.substring(0, 1).toUpperCase();
                ChartPanel.textCenter(g2, ch, x + size / 2.0f, y + size / 2 + size / 5, ChartPanel.display(size * 0.45f), new Color(255, 246, 236));
            }
            g2.setClip(old);
            g2.setColor(new Color(255, 255, 255, 120));
            g2.setStroke(new BasicStroke(1.2f));
            g2.drawOval(x, y, size, size);
        }

        /** 应用服务器返回的 base64 头像（同时缓存到 records/avatar.png）；空则用本地缓存/默认首字。 */
        private void applyAvatar(String b64) {
            this.authAvatar = b64 == null ? "" : b64;
            try {
                java.io.File f = new java.io.File(LiuYaoHistory.home(), "avatar.png");
                if (!this.authAvatar.isEmpty()) {
                    byte[] bytes = java.util.Base64.getDecoder().decode(this.authAvatar);
                    java.nio.file.Files.write(f.toPath(), bytes);
                    java.awt.Image img = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(bytes));
                    if (img != null) {
                        this.avatarImage = img.getScaledInstance(128, 128, java.awt.Image.SCALE_SMOOTH);
                    }
                } else if (f.isFile()) {
                    java.awt.Image img = javax.imageio.ImageIO.read(f);
                    if (img != null) {
                        this.avatarImage = img.getScaledInstance(128, 128, java.awt.Image.SCALE_SMOOTH);
                    }
                }
            } catch (Exception ignored) { }
            this.repaint();
        }

        /** 账号弹窗：用户名、头像（可更换）、修改密码、退出登录。 */
        private void showAccountDialog() {
            java.awt.Window owner = javax.swing.SwingUtilities.getWindowAncestor(this);
            final javax.swing.JDialog dialog = new javax.swing.JDialog(owner, "账号", java.awt.Dialog.ModalityType.APPLICATION_MODAL);
            dialog.setUndecorated(true);
            dialog.setBackground(new java.awt.Color(0, 0, 0, 0));
            final javax.swing.JPanel card = new javax.swing.JPanel(new java.awt.BorderLayout(0, 12)) {
                @Override
                protected void paintComponent(java.awt.Graphics graphics) {
                    java.awt.Graphics2D g2 = (java.awt.Graphics2D) graphics.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(new Color(251, 247, 238));
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 18, 18);
                    g2.setColor(BORDER);
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 18, 18);
                    g2.dispose();
                }
            };
            card.setOpaque(false);
            card.setBorder(javax.swing.BorderFactory.createEmptyBorder(20, 26, 18, 26));
            javax.swing.JLabel titleLabel = new javax.swing.JLabel("账号");
            titleLabel.setFont(ChartPanel.display(19.0f));
            titleLabel.setForeground(INK);
            titleLabel.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                    javax.swing.BorderFactory.createMatteBorder(0, 4, 0, 0, CINNABAR),
                    javax.swing.BorderFactory.createEmptyBorder(0, 10, 0, 0)));
            card.add(titleLabel, java.awt.BorderLayout.NORTH);

            javax.swing.JComponent avatarComp = new javax.swing.JComponent() {
                @Override
                public java.awt.Dimension getPreferredSize() {
                    return new java.awt.Dimension(84, 84);
                }

                @Override
                public java.awt.Dimension getMaximumSize() {
                    return new java.awt.Dimension(84, 84);
                }

                @Override
                protected void paintComponent(java.awt.Graphics g) {
                    ChartPanel.this.drawAvatar((java.awt.Graphics2D) g, 0, 0, 84);
                }
            };
            avatarComp.setAlignmentX(java.awt.Component.CENTER_ALIGNMENT);
            String showName = this.authAccount == null || this.authAccount.isEmpty() ? this.authEmail : this.authAccount;
            javax.swing.JLabel accLabel = new javax.swing.JLabel("用户名：" + showName);
            accLabel.setFont(ChartPanel.body(13.5f));
            accLabel.setForeground(INK);
            accLabel.setAlignmentX(java.awt.Component.CENTER_ALIGNMENT);
            javax.swing.JLabel bindLabel = new javax.swing.JLabel("邮箱：" + (this.authEmail.isEmpty() ? "未绑定" : this.authEmail)
                    + "　手机：" + (this.authPhone.isEmpty() ? "未绑定" : this.authPhone));
            bindLabel.setFont(ChartPanel.body(11.0f));
            bindLabel.setForeground(MUTED);
            bindLabel.setAlignmentX(java.awt.Component.CENTER_ALIGNMENT);
            javax.swing.JPanel mid = new javax.swing.JPanel();
            mid.setOpaque(false);
            mid.setLayout(new javax.swing.BoxLayout(mid, javax.swing.BoxLayout.Y_AXIS));
            mid.add(javax.swing.Box.createVerticalStrut(6));
            mid.add(avatarComp);
            mid.add(javax.swing.Box.createVerticalStrut(10));
            mid.add(accLabel);
            mid.add(javax.swing.Box.createVerticalStrut(4));
            mid.add(bindLabel);
            card.add(mid, java.awt.BorderLayout.CENTER);

            javax.swing.JPanel btns = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.CENTER, 8, 0));
            btns.setOpaque(false);
            PaperButton avatarBtn = new PaperButton("更换头像", false);
            PaperButton pwBtn = new PaperButton("修改密码", false);
            PaperButton logoutBtn = new PaperButton("退出登录", false);
            PaperButton closeBtn = new PaperButton("关闭", true);
            avatarBtn.addActionListener(e -> {
                this.askChangeAvatar();
                avatarComp.repaint();
            });
            pwBtn.addActionListener(e -> this.showChangePasswordDialog());
            logoutBtn.addActionListener(e -> {
                dialog.dispose();
                this.doLogout();
            });
            closeBtn.addActionListener(e -> dialog.dispose());
            btns.add(avatarBtn);
            btns.add(pwBtn);
            btns.add(logoutBtn);
            btns.add(closeBtn);
            card.add(btns, java.awt.BorderLayout.SOUTH);

            dialog.setContentPane(card);
            dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(),
                    javax.swing.KeyStroke.getKeyStroke("ESCAPE"), javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
            dialog.pack();
            dialog.setLocationRelativeTo(owner);
            dialog.setVisible(true);
        }

        /** 选择图片作为头像并上传到服务器。 */
        private void askChangeAvatar() {
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle("选择头像图片");
            chooser.setAcceptAllFileFilterUsed(false);
            chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("图片 (*.png, *.jpg, *.jpeg)", "png", "jpg", "jpeg"));
            if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
                return;
            }
            try {
                java.awt.Image src = javax.imageio.ImageIO.read(chooser.getSelectedFile());
                if (src == null) {
                    this.msgError("头像", "无法读取图片，请换一张 PNG / JPG。");
                    return;
                }
                int size = 128;
                java.awt.image.BufferedImage out = new java.awt.image.BufferedImage(size, size, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D g2 = out.createGraphics();
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                int iw = src.getWidth(null);
                int ih = src.getHeight(null);
                int side = Math.min(iw, ih);
                g2.drawImage(src, 0, 0, size, size, (iw - side) / 2, (ih - side) / 2, (iw + side) / 2, (ih + side) / 2, null);
                g2.dispose();
                java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                javax.imageio.ImageIO.write(out, "png", bos);
                final String b64 = java.util.Base64.getEncoder().encodeToString(bos.toByteArray());
                Thread t = new Thread(() -> {
                    java.util.Map<String, String> r = LiuYaoAuth.setAvatar(this.authToken, b64);
                    javax.swing.SwingUtilities.invokeLater(() -> {
                        if ("true".equals(r.get("ok"))) {
                            this.applyAvatar(b64);
                            this.showToast("头像已更新");
                        } else {
                            this.msgError("头像", "上传失败：" + r.getOrDefault("error", ""));
                        }
                    });
                }, "liuyao-avatar");
                t.setDaemon(true);
                t.start();
            } catch (Exception ex) {
                this.msgError("头像", "处理图片失败：" + ex.getMessage());
            }
        }

        /** 修改密码弹窗。 */
        private void showChangePasswordDialog() {
            java.awt.Window owner = javax.swing.SwingUtilities.getWindowAncestor(this);
            final javax.swing.JDialog dialog = new javax.swing.JDialog(owner, "修改密码", java.awt.Dialog.ModalityType.APPLICATION_MODAL);
            dialog.setUndecorated(true);
            dialog.setBackground(new java.awt.Color(0, 0, 0, 0));
            final javax.swing.JPanel card = new javax.swing.JPanel(new java.awt.BorderLayout(0, 10)) {
                @Override
                protected void paintComponent(java.awt.Graphics graphics) {
                    java.awt.Graphics2D g2 = (java.awt.Graphics2D) graphics.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(new Color(251, 247, 238));
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 18, 18);
                    g2.setColor(BORDER);
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 18, 18);
                    g2.dispose();
                }
            };
            card.setOpaque(false);
            card.setBorder(javax.swing.BorderFactory.createEmptyBorder(20, 26, 18, 26));
            javax.swing.JLabel titleLabel = new javax.swing.JLabel("修改密码");
            titleLabel.setFont(ChartPanel.display(19.0f));
            titleLabel.setForeground(INK);
            titleLabel.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                    javax.swing.BorderFactory.createMatteBorder(0, 4, 0, 0, CINNABAR),
                    javax.swing.BorderFactory.createEmptyBorder(0, 10, 0, 0)));
            card.add(titleLabel, java.awt.BorderLayout.NORTH);
            javax.swing.JPanel form = new javax.swing.JPanel();
            form.setOpaque(false);
            form.setLayout(new javax.swing.BoxLayout(form, javax.swing.BoxLayout.Y_AXIS));
            final javax.swing.JPasswordField oldField = this.dialogPasswordField();
            final javax.swing.JPasswordField newField = this.dialogPasswordField();
            final javax.swing.JPasswordField confirmField = this.dialogPasswordField();
            final javax.swing.JLabel status = new javax.swing.JLabel(" ");
            status.setFont(ChartPanel.body(11.5f));
            status.setForeground(CINNABAR);
            status.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
            this.addFormRow(form, "原密码", oldField, 38);
            this.addFormRow(form, "新密码", newField, 38);
            this.addFormRow(form, "确认新密码", confirmField, 38);
            form.add(status);
            card.add(form, java.awt.BorderLayout.CENTER);
            javax.swing.JPanel btns = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 10, 0));
            btns.setOpaque(false);
            final PaperButton cancel = new PaperButton("取消", false);
            final PaperButton ok = new PaperButton("确定", true);
            cancel.addActionListener(e -> dialog.dispose());
            ok.addActionListener(e -> {
                String oldPw = new String(oldField.getPassword());
                String newPw = new String(newField.getPassword());
                String confirm = new String(confirmField.getPassword());
                if (newPw.length() < 6) {
                    status.setText("新密码至少 6 位");
                    return;
                }
                if (!newPw.equals(confirm)) {
                    status.setText("两次新密码不一致");
                    return;
                }
                ok.setEnabled(false);
                status.setText("正在修改…");
                Thread t = new Thread(() -> {
                    java.util.Map<String, String> r = LiuYaoAuth.changePassword(this.authToken, oldPw, newPw);
                    javax.swing.SwingUtilities.invokeLater(() -> {
                        ok.setEnabled(true);
                        if ("true".equals(r.get("ok"))) {
                            dialog.dispose();
                            this.msgInfo("修改密码", "密码已修改，下次请用新密码登录。");
                        } else {
                            status.setText(r.getOrDefault("error", "修改失败"));
                        }
                    });
                }, "liuyao-chpass");
                t.setDaemon(true);
                t.start();
            });
            btns.add(cancel);
            btns.add(ok);
            card.add(btns, java.awt.BorderLayout.SOUTH);
            dialog.setContentPane(card);
            dialog.getRootPane().setDefaultButton(ok);
            dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(),
                    javax.swing.KeyStroke.getKeyStroke("ESCAPE"), javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
            dialog.pack();
            dialog.setLocationRelativeTo(owner);
            dialog.setVisible(true);
        }

        /** 复制文本到剪贴板并提示。 */
        private void copyToClipboard(String text, String toast) {
            try {
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
                this.showToast(toast);
            } catch (RuntimeException runtimeException) {
                this.showToast("复制失败：" + runtimeException.getMessage());
            }
        }

        /** 启动时 token 校验结果。 */
        private void onAuthChecked(java.util.Map<String, String> r) {
            if ("true".equals(r.get("ok"))) {
                this.loggedIn = true;
                this.authAccount = r.getOrDefault("account", this.authAccount);
                this.authEmail = r.getOrDefault("email", "");
                this.authPhone = r.getOrDefault("phone", "");
                this.applyAvatar(r.get("avatar"));
                this.chartOnly = LiuYaoApp.loadChartOnlyPref();
            } else {
                this.loggedIn = false;
                this.authToken = "";
                this.authAccount = "";
                java.util.Properties p = LiuYaoApp.loadSettings();
                p.remove("authToken");
                p.remove("authAccount");
                LiuYaoApp.storeSettings(p);
                this.chartOnly = true;
                this.showToast("登录已失效，当前为仅排盘");
                if (!"true".equals(LiuYaoApp.loadSettings().getProperty("authPrompted", "false"))) {
                    javax.swing.SwingUtilities.invokeLater(() -> this.showAuthDialog(true));
                }
            }
            this.repaint();
        }

        /** 登录/注册成功后的状态更新。 */
        private void handleAuthOk(java.util.Map<String, String> r) {
            this.authToken = r.getOrDefault("token", "");
            this.authAccount = r.getOrDefault("account", "");
            this.authEmail = r.getOrDefault("email", "");
            this.authPhone = r.getOrDefault("phone", "");
            this.loggedIn = true;
            this.applyAvatar(r.get("avatar"));
            java.util.Properties p = LiuYaoApp.loadSettings();
            p.setProperty("authToken", this.authToken);
            p.setProperty("authAccount", this.authAccount);
            LiuYaoApp.storeSettings(p);
            this.chartOnly = LiuYaoApp.loadChartOnlyPref();
            this.archiveReady = false;
            this.repaint();
            this.showToast("已登录：" + this.authAccount);
        }

        private void doLogout() {
            final String token = this.authToken;
            this.authToken = "";
            this.authAccount = "";
            this.authEmail = "";
            this.authPhone = "";
            this.loggedIn = false;
            this.chartOnly = true;
            java.util.Properties p = LiuYaoApp.loadSettings();
            p.remove("authToken");
            p.remove("authAccount");
            LiuYaoApp.storeSettings(p);
            this.repaint();
            this.showToast("已退出登录，当前为仅排盘");
            if (!token.isEmpty()) {
                Thread t = new Thread(() -> LiuYaoAuth.logout(token), "liuyao-logout");
                t.setDaemon(true);
                t.start();
            }
        }

        private javax.swing.JPasswordField dialogPasswordField() {
            javax.swing.JPasswordField f = new javax.swing.JPasswordField();
            f.setFont(ChartPanel.body(13.0f));
            f.setBackground(new java.awt.Color(255, 253, 248));
            f.setForeground(INK);
            f.setCaretColor(CINNABAR);
            f.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                    javax.swing.BorderFactory.createLineBorder(new java.awt.Color(212, 194, 169)),
                    javax.swing.BorderFactory.createEmptyBorder(6, 10, 6, 10)));
            return f;
        }

        /** 登录 / 注册弹窗（邮箱或手机号 + 密码 + 验证码）。 */
        private void showAuthDialog(final boolean firstRun) {
            java.awt.Window owner = javax.swing.SwingUtilities.getWindowAncestor(this);
            final javax.swing.JDialog dialog = new javax.swing.JDialog(owner, "登录 / 注册", java.awt.Dialog.ModalityType.APPLICATION_MODAL);
            dialog.setUndecorated(true);
            dialog.setBackground(new java.awt.Color(0, 0, 0, 0));
            final javax.swing.JPanel card = new javax.swing.JPanel(new java.awt.BorderLayout(0, 10)) {
                @Override
                protected void paintComponent(java.awt.Graphics graphics) {
                    java.awt.Graphics2D g2 = (java.awt.Graphics2D) graphics.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(new Color(251, 247, 238));
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 18, 18);
                    g2.setColor(BORDER);
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 18, 18);
                    g2.dispose();
                }
            };
            card.setOpaque(false);
            card.setBorder(javax.swing.BorderFactory.createEmptyBorder(20, 26, 18, 26));
            javax.swing.JLabel titleLabel = new javax.swing.JLabel("登录 / 注册");
            titleLabel.setFont(ChartPanel.display(19.0f));
            titleLabel.setForeground(INK);
            titleLabel.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                    javax.swing.BorderFactory.createMatteBorder(0, 4, 0, 0, CINNABAR),
                    javax.swing.BorderFactory.createEmptyBorder(0, 10, 0, 0)));
            card.add(titleLabel, java.awt.BorderLayout.NORTH);

            javax.swing.JPanel form = new javax.swing.JPanel();
            form.setOpaque(false);
            form.setLayout(new javax.swing.BoxLayout(form, javax.swing.BoxLayout.Y_AXIS));
            final boolean[] isReg = new boolean[]{false};
            final PaperButton loginTab = new PaperButton("登录", true);
            final PaperButton regTab = new PaperButton("注册", false);
            javax.swing.JPanel tabs = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 8, 0));
            tabs.setOpaque(false);
            tabs.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
            tabs.add(loginTab);
            tabs.add(regTab);
            final javax.swing.JTextField accountField = this.hintField("", "邮箱或手机号");
            final javax.swing.JPasswordField passwordField = this.dialogPasswordField();
            final javax.swing.JTextField codeField = this.hintField("", "6 位验证码");
            final PaperButton sendBtn = new PaperButton("发送验证码", false);
            javax.swing.JPanel codeRow = new javax.swing.JPanel(new java.awt.BorderLayout(8, 0));
            codeRow.setOpaque(false);
            codeRow.add(codeField, java.awt.BorderLayout.CENTER);
            codeRow.add(sendBtn, java.awt.BorderLayout.EAST);
            final javax.swing.JPanel codeRowHolder = new javax.swing.JPanel(new java.awt.BorderLayout());
            codeRowHolder.setOpaque(false);
            codeRowHolder.add(codeRow, java.awt.BorderLayout.CENTER);
            final javax.swing.JLabel status = new javax.swing.JLabel(" ");
            status.setFont(ChartPanel.body(11.5f));
            status.setForeground(CINNABAR);
            status.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
            final PaperButton cancel = new PaperButton(firstRun ? "跳过（仅排盘）" : "取消", false);
            final PaperButton submit = new PaperButton("登录", true);
            final PaperButton serverBtn = new PaperButton("服务器", false);
            serverBtn.addActionListener(e -> {
                String u = this.inputDialog("服务器地址", "用户系统后端地址（例如 http://127.0.0.1:8787）", LiuYaoAuth.serverUrl());
                if (u != null && !u.trim().isEmpty()) {
                    LiuYaoAuth.setServerUrl(u.trim());
                    status.setText("服务器已设为：" + LiuYaoAuth.serverUrl());
                }
            });
            tabs.add(serverBtn);

            this.addFormRow(form, "账号", accountField, 38);
            this.addFormRow(form, "密码", passwordField, 38);
            this.addFormRow(form, "验证码", codeRowHolder, 38);
            form.add(tabs);
            form.add(javax.swing.Box.createVerticalStrut(6));
            form.add(status);
            card.add(form, java.awt.BorderLayout.CENTER);

            Runnable applyMode = () -> {
                codeRowHolder.setVisible(isReg[0]);
                submit.setText(isReg[0] ? "注册" : "登录");
                loginTab.setPrimary(!isReg[0]);
                regTab.setPrimary(isReg[0]);
                status.setText(" ");
                dialog.pack();
                dialog.setLocationRelativeTo(owner);
            };
            loginTab.addActionListener(e -> {
                isReg[0] = false;
                applyMode.run();
            });
            regTab.addActionListener(e -> {
                isReg[0] = true;
                applyMode.run();
            });
            codeRowHolder.setVisible(false);

            sendBtn.addActionListener(e -> {
                String acc = accountField.getText() == null ? "" : accountField.getText().trim();
                if (acc.isEmpty()) {
                    status.setText("请先填写邮箱或手机号");
                    return;
                }
                sendBtn.setEnabled(false);
                status.setText("正在发送验证码…");
                Thread t = new Thread(() -> {
                    java.util.Map<String, String> r = LiuYaoAuth.sendCode(acc);
                    javax.swing.SwingUtilities.invokeLater(() -> {
                        sendBtn.setEnabled(true);
                        if ("true".equals(r.get("ok"))) {
                            String tc = r.get("testCode");
                            if (tc != null && !tc.isEmpty()) {
                                codeField.setText(tc);
                                status.setText("测试模式：验证码已填入 " + tc);
                            } else {
                                status.setText(r.getOrDefault("message", "验证码已发送"));
                            }
                        } else {
                            status.setText("发送失败：" + r.getOrDefault("error", ""));
                        }
                    });
                }, "liuyao-send-code");
                t.setDaemon(true);
                t.start();
            });

            submit.addActionListener(e -> {
                String acc = accountField.getText() == null ? "" : accountField.getText().trim();
                String pw = new String(passwordField.getPassword());
                if (acc.isEmpty() || pw.isEmpty()) {
                    status.setText("请填写账号和密码");
                    return;
                }
                final boolean reg = isReg[0];
                submit.setEnabled(false);
                status.setText(reg ? "正在注册…" : "正在登录…");
                Thread t = new Thread(() -> {
                    java.util.Map<String, String> r = reg
                            ? LiuYaoAuth.register(acc, pw, codeField.getText() == null ? "" : codeField.getText().trim())
                            : LiuYaoAuth.login(acc, pw);
                    javax.swing.SwingUtilities.invokeLater(() -> {
                        submit.setEnabled(true);
                        if ("true".equals(r.get("ok"))) {
                            this.handleAuthOk(r);
                            dialog.dispose();
                        } else {
                            status.setText(r.getOrDefault("error", "操作失败"));
                        }
                    });
                }, "liuyao-auth");
                t.setDaemon(true);
                t.start();
            });
            cancel.addActionListener(e -> dialog.dispose());
            javax.swing.JPanel btns = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 10, 0));
            btns.setOpaque(false);
            btns.add(cancel);
            btns.add(submit);
            card.add(btns, java.awt.BorderLayout.SOUTH);

            dialog.setContentPane(card);
            dialog.getRootPane().setDefaultButton(submit);
            dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(),
                    javax.swing.KeyStroke.getKeyStroke("ESCAPE"), javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
            dialog.pack();
            dialog.setLocationRelativeTo(owner);
            dialog.setVisible(true);
            if (firstRun) {
                java.util.Properties p = LiuYaoApp.loadSettings();
                p.setProperty("authPrompted", "true");
                LiuYaoApp.storeSettings(p);
            }
        }

        /** 首次启动时的登录弹窗（之后不再自动弹）。 */
        private void showStartupAuth() {
            this.showAuthDialog(true);
        }

        /** Bug & 建议反馈弹窗（存后台 + 邮件通知作者）。 */
        private void showFeedbackDialog() {
            java.awt.Window owner = javax.swing.SwingUtilities.getWindowAncestor(this);
            final javax.swing.JDialog dialog = new javax.swing.JDialog(owner, "Bug & 建议", java.awt.Dialog.ModalityType.APPLICATION_MODAL);
            dialog.setUndecorated(true);
            dialog.setBackground(new java.awt.Color(0, 0, 0, 0));
            final javax.swing.JPanel card = new javax.swing.JPanel(new java.awt.BorderLayout(0, 10)) {
                @Override
                protected void paintComponent(java.awt.Graphics graphics) {
                    java.awt.Graphics2D g2 = (java.awt.Graphics2D) graphics.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(new Color(251, 247, 238));
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 18, 18);
                    g2.setColor(BORDER);
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 18, 18);
                    g2.dispose();
                }
            };
            card.setOpaque(false);
            card.setBorder(javax.swing.BorderFactory.createEmptyBorder(20, 26, 18, 26));
            javax.swing.JLabel titleLabel = new javax.swing.JLabel("Bug & 建议");
            titleLabel.setFont(ChartPanel.display(19.0f));
            titleLabel.setForeground(INK);
            titleLabel.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                    javax.swing.BorderFactory.createMatteBorder(0, 4, 0, 0, CINNABAR),
                    javax.swing.BorderFactory.createEmptyBorder(0, 10, 0, 0)));
            card.add(titleLabel, java.awt.BorderLayout.NORTH);

            javax.swing.JPanel form = new javax.swing.JPanel();
            form.setOpaque(false);
            form.setLayout(new javax.swing.BoxLayout(form, javax.swing.BoxLayout.Y_AXIS));
            final javax.swing.JTextArea area = new javax.swing.JTextArea();
            area.setFont(ChartPanel.body(13.0f));
            area.setForeground(INK);
            area.setBackground(new java.awt.Color(255, 253, 248));
            area.setLineWrap(true);
            area.setWrapStyleWord(false);
            area.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                    javax.swing.BorderFactory.createLineBorder(new java.awt.Color(212, 194, 169)),
                    javax.swing.BorderFactory.createEmptyBorder(8, 10, 8, 10)));
            javax.swing.JScrollPane scroll = new javax.swing.JScrollPane(area);
            scroll.setPreferredSize(new java.awt.Dimension(460, 160));
            scroll.setMaximumSize(new java.awt.Dimension(460, 160));
            scroll.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
            scroll.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(212, 194, 169)));
            final javax.swing.JTextField contactField = this.hintField("", "联系方式（选填，方便回复）");
            final javax.swing.JLabel status = new javax.swing.JLabel(" ");
            status.setFont(ChartPanel.body(11.5f));
            status.setForeground(CINNABAR);
            status.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
            form.add(scroll);
            form.add(javax.swing.Box.createVerticalStrut(8));
            this.addFormRow(form, "联系方式", contactField, 38);
            form.add(status);
            card.add(form, java.awt.BorderLayout.CENTER);

            javax.swing.JPanel btns = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 10, 0));
            btns.setOpaque(false);
            final PaperButton cancel = new PaperButton("取消", false);
            final PaperButton send = new PaperButton("发送", true);
            cancel.addActionListener(e -> dialog.dispose());
            send.addActionListener(e -> {
                String content = area.getText() == null ? "" : area.getText().trim();
                if (content.isEmpty()) {
                    status.setText("请填写反馈内容");
                    return;
                }
                send.setEnabled(false);
                status.setText("正在发送…");
                final String contact = contactField.getText() == null ? "" : contactField.getText().trim();
                Thread t = new Thread(() -> {
                    java.util.Map<String, String> r = LiuYaoAuth.feedback(this.authToken, content, contact);
                    javax.swing.SwingUtilities.invokeLater(() -> {
                        send.setEnabled(true);
                        if ("true".equals(r.get("ok"))) {
                            dialog.dispose();
                            this.msgInfo("感谢反馈", r.getOrDefault("message", "反馈已收到"));
                        } else {
                            status.setText("发送失败：" + r.getOrDefault("error", "") + "（也可发邮件到 whc666x@gmail.com）");
                        }
                    });
                }, "liuyao-feedback");
                t.setDaemon(true);
                t.start();
            });
            btns.add(cancel);
            btns.add(send);
            card.add(btns, java.awt.BorderLayout.SOUTH);
            dialog.setContentPane(card);
            dialog.getRootPane().setDefaultButton(send);
            dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(),
                    javax.swing.KeyStroke.getKeyStroke("ESCAPE"), javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
            dialog.pack();
            dialog.setLocationRelativeTo(owner);
            dialog.setVisible(true);
        }

        /** 复制 AI 提示词（整盘数据 + 输出要求）。 */
        private void copyAiPrompt() {
            if (!this.loggedIn) {
                this.msgWarn("需要登录", "登录后可使用 AI 提示词 / AI 数据导出。");
                return;
            }
            try {
                String text = LiuYaoAi.prompt(this.chart, this.analysis, this.question, this.hostName,
                        this.genderText(), this.comment, this.yongPos, this.yongFu);
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
                this.showToast("AI 提示词已复制到剪贴板（" + text.length() + " 字）");
            } catch (RuntimeException runtimeException) {
                this.showToast("复制失败：" + runtimeException.getMessage());
            }
        }

        /** 导出 AI 数据 JSON。 */
        private void exportAiJson() {
            if (!this.loggedIn) {
                this.msgWarn("需要登录", "登录后可使用 AI 提示词 / AI 数据导出。");
                return;
            }
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle("导出 AI 数据（.json）");
            chooser.setSelectedFile(new File("六爻排盘_" + this.chart.time.format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm")) + ".json"));
            if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
                return;
            }
            File file = chooser.getSelectedFile();
            if (!file.getName().toLowerCase(Locale.ROOT).endsWith(".json")) {
                file = new File(file.getParentFile(), file.getName() + ".json");
            }
            try {
                String json = LiuYaoAi.json(this.chart, this.analysis, this.question, this.hostName,
                        this.genderText(), this.comment, this.yongPos, this.yongFu);
                Files.write(file.toPath(), json.getBytes(StandardCharsets.UTF_8));
                this.msgInfo("导出成功", "已导出：\n" + file.getAbsolutePath());
            } catch (Exception ex) {
                this.msgError("导出失败", "导出失败：" + ex.getMessage());
            }
        }

        /** 导出历史记录为训练语料 JSONL（用户标识随每条记录写入）。 */
        private void exportTraining() {
            java.util.List<LiuYaoHistory.Entry> list = this.history == null ? LiuYaoHistory.load() : this.history;
            if (list == null || list.isEmpty()) {
                this.msgWarn("导出训练数据", "历史记录为空，没有可导出的数据。");
                return;
            }
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle("导出训练数据（.jsonl）");
            chooser.setSelectedFile(new File("LiuYao-training-" + DateTimeFormatter.ofPattern("yyyyMMdd_HHmm").format(java.time.LocalDateTime.now()) + ".jsonl"));
            if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
                return;
            }
            File file = chooser.getSelectedFile();
            if (!file.getName().toLowerCase(Locale.ROOT).endsWith(".jsonl")) {
                file = new File(file.getParentFile(), file.getName() + ".jsonl");
            }
            try {
                String jsonl = LiuYaoAi.trainingJsonl(list, LiuYaoApp.loadUserPref());
                Files.write(file.toPath(), jsonl.getBytes(StandardCharsets.UTF_8));
                this.msgInfo("导出成功", "已导出 " + list.size() + " 条训练记录：\n" + file.getAbsolutePath()
                        + "\n用户标识：" + LiuYaoApp.loadUserPref());
            } catch (Exception ex) {
                this.msgError("导出失败", "导出失败：" + ex.getMessage());
            }
        }

        /** 修改用户标识（本地用户系统准备）。 */
        private void askUser() {
            String v = this.inputDialog("用户标识", "用于区分排盘记录归属、导出训练数据的 user 字段。", LiuYaoApp.loadUserPref());
            if (v == null) {
                return;
            }
            String user = v.trim();
            if (user.isEmpty()) {
                user = System.getProperty("user.name", "user");
            }
            LiuYaoApp.saveUserPref(user);
            this.showToast("用户标识已保存：" + user);
            this.repaint();
        }

        /** 文本输入对话框：返回输入内容，取消为 null。 */
        private String inputDialog(String title, String message, String initial) {
            final String[] result = new String[]{null};
            java.awt.Window owner = javax.swing.SwingUtilities.getWindowAncestor(this);
            final javax.swing.JDialog dialog = new javax.swing.JDialog(owner, title,
                    java.awt.Dialog.ModalityType.APPLICATION_MODAL);
            dialog.setUndecorated(true);
            dialog.setBackground(new java.awt.Color(0, 0, 0, 0));
            final javax.swing.JPanel card = new javax.swing.JPanel(new java.awt.BorderLayout(0, 12)) {
                @Override
                protected void paintComponent(java.awt.Graphics graphics) {
                    java.awt.Graphics2D g2 = (java.awt.Graphics2D) graphics.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(new Color(251, 247, 238));
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 18, 18);
                    g2.setColor(BORDER);
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 18, 18);
                    g2.dispose();
                }
            };
            card.setOpaque(false);
            card.setBorder(javax.swing.BorderFactory.createEmptyBorder(20, 26, 18, 26));
            javax.swing.JLabel titleLabel = new javax.swing.JLabel(title);
            titleLabel.setFont(ChartPanel.display(19.0f));
            titleLabel.setForeground(INK);
            titleLabel.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                    javax.swing.BorderFactory.createMatteBorder(0, 4, 0, 0, CINNABAR),
                    javax.swing.BorderFactory.createEmptyBorder(0, 10, 0, 0)));
            card.add(titleLabel, java.awt.BorderLayout.NORTH);

            javax.swing.JPanel mid = new javax.swing.JPanel();
            mid.setOpaque(false);
            mid.setLayout(new javax.swing.BoxLayout(mid, javax.swing.BoxLayout.Y_AXIS));
            javax.swing.JLabel label = new javax.swing.JLabel(message == null ? "" : message);
            label.setFont(ChartPanel.body(12.5f));
            label.setForeground(MUTED);
            label.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
            final javax.swing.JTextField field = this.dialogField(initial);
            field.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, 38));
            field.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
            field.setPreferredSize(new java.awt.Dimension(400, 38));
            mid.add(label);
            mid.add(javax.swing.Box.createVerticalStrut(8));
            mid.add(field);
            card.add(mid, java.awt.BorderLayout.CENTER);

            javax.swing.JPanel btns = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 10, 0));
            btns.setOpaque(false);
            PaperButton cancel = new PaperButton("取消", false);
            PaperButton ok = new PaperButton("确定", true);
            cancel.addActionListener(e -> dialog.dispose());
            ok.addActionListener(e -> {
                result[0] = field.getText() == null ? "" : field.getText().trim();
                dialog.dispose();
            });
            btns.add(cancel);
            btns.add(ok);
            card.add(btns, java.awt.BorderLayout.SOUTH);

            dialog.setContentPane(card);
            dialog.getRootPane().setDefaultButton(ok);
            dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(),
                    javax.swing.KeyStroke.getKeyStroke("ESCAPE"), javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
            dialog.pack();
            dialog.setLocationRelativeTo(owner == null ? this : owner);
            dialog.setVisible(true);
            return result[0];
        }

        private javax.swing.JTextField dialogField(String value) {
            javax.swing.JTextField f = new javax.swing.JTextField(value == null ? "" : value);
            f.setFont(ChartPanel.body(13.0f));
            f.setBackground(new java.awt.Color(255, 253, 248));
            f.setForeground(INK);
            f.setCaretColor(CINNABAR);
            f.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                    javax.swing.BorderFactory.createLineBorder(new java.awt.Color(212, 194, 169)),
                    javax.swing.BorderFactory.createEmptyBorder(6, 10, 6, 10)));
            return f;
        }

        private javax.swing.JComboBox<String> styleCombo(javax.swing.JComboBox<String> box) {
            box.setFont(ChartPanel.body(13.0f));
            box.setBackground(new java.awt.Color(255, 253, 248));
            box.setForeground(INK);
            box.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, 38));
            box.setPreferredSize(new java.awt.Dimension(320, 38));
            box.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
            return box;
        }

        /** 大类下拉：包含「（请选择）」占位。 */
        private javax.swing.JComboBox<String> categoryCombo(final String[] holder) {
            String[] items = new String[CATEGORIES.length + 1];
            items[0] = "（请选择）";
            System.arraycopy(CATEGORIES, 0, items, 1, CATEGORIES.length);
            javax.swing.JComboBox<String> box = new PaperCombo(items);
            boolean found = false;
            for (String c : CATEGORIES) {
                if (c.equals(holder[0])) {
                    found = true;
                }
            }
            box.setSelectedItem(found ? holder[0] : "（请选择）");
            box.addActionListener(e -> {
                Object sel = box.getSelectedItem();
                holder[0] = sel == null || "（请选择）".equals(sel) ? "" : String.valueOf(sel);
            });
            return box;
        }

        /** 卦金下拉：* / 其他金额（弹窗自由填写）。 */
        private javax.swing.JComboBox<String> feeCombo(final String[] holder, final java.awt.Window parent) {
            final java.util.List<String> items = new java.util.ArrayList<String>();
            items.add("*");
            items.add("其他金额");
            final String cur = holder[0];
            if (cur != null && !cur.isEmpty() && !"*".equals(cur) && !"其他金额".equals(cur)) {
                items.add(1, cur);
            }
            final javax.swing.JComboBox<String> box = new PaperCombo(items.toArray(new String[0]));
            box.setSelectedItem(cur == null || cur.isEmpty() ? "*" : cur);
            final boolean[] adjusting = new boolean[]{false};
            box.addActionListener(e -> {
                if (adjusting[0]) {
                    return;
                }
                Object sel = box.getSelectedItem();
                if ("其他金额".equals(sel)) {
                    String prev = holder[0] == null || holder[0].isEmpty() ? "*" : holder[0];
                    String init = ("*".equals(prev) || prev.isEmpty()) ? "" : prev;
                    String v = this.inputDialog("卦金金额", "请输入卦金（自由填写，例如：5、可乐、特殊用户/*）", init);
                    adjusting[0] = true;
                    if (v == null || v.trim().isEmpty()) {
                        box.setSelectedItem(prev);
                    } else {
                        holder[0] = v.trim();
                        if (!items.contains(holder[0])) {
                            items.add(holder[0]);
                            box.addItem(holder[0]);
                        }
                        box.setSelectedItem(holder[0]);
                    }
                    adjusting[0] = false;
                } else {
                    holder[0] = sel == null ? "" : String.valueOf(sel);
                }
            });
            return box;
        }

        /** 是/否类下拉：读取时用 holder[0]。 */
        private javax.swing.JComboBox<String> textCombo(String[] items, final String[] holder) {
            javax.swing.JComboBox<String> box = new PaperCombo(items);
            if (holder[0] == null || holder[0].isEmpty() || !java.util.Arrays.asList(items).contains(holder[0])) {
                box.setSelectedIndex(0);
            } else {
                box.setSelectedItem(holder[0]);
            }
            holder[0] = String.valueOf(box.getSelectedItem());
            box.addActionListener(e -> holder[0] = String.valueOf(box.getSelectedItem()));
            return box;
        }

        /** 时间转盘（年/月/日/时/分 下拉 + 此刻/今天/取消/确定）。 */
        private java.time.LocalDateTime pickDateTime(java.awt.Window owner, java.time.LocalDateTime initial) {
            final java.time.LocalDateTime[] result = new java.time.LocalDateTime[]{null};
            java.time.LocalDateTime t0 = (initial == null ? java.time.LocalDateTime.now() : initial).withSecond(0).withNano(0);
            final javax.swing.JDialog dialog = new javax.swing.JDialog(owner, "选择起卦时间", java.awt.Dialog.ModalityType.APPLICATION_MODAL);
            dialog.setUndecorated(true);
            dialog.setBackground(new java.awt.Color(0, 0, 0, 0));
            final javax.swing.JPanel card = new javax.swing.JPanel(new java.awt.BorderLayout(0, 14)) {
                @Override
                protected void paintComponent(java.awt.Graphics graphics) {
                    java.awt.Graphics2D g2 = (java.awt.Graphics2D) graphics.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(new Color(251, 247, 238));
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 18, 18);
                    g2.setColor(BORDER);
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 18, 18);
                    g2.dispose();
                }
            };
            card.setOpaque(false);
            card.setBorder(javax.swing.BorderFactory.createEmptyBorder(20, 26, 18, 26));
            javax.swing.JLabel titleLabel = new javax.swing.JLabel("选择起卦时间");
            titleLabel.setFont(ChartPanel.display(19.0f));
            titleLabel.setForeground(INK);
            titleLabel.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                    javax.swing.BorderFactory.createMatteBorder(0, 4, 0, 0, CINNABAR),
                    javax.swing.BorderFactory.createEmptyBorder(0, 10, 0, 0)));
            card.add(titleLabel, java.awt.BorderLayout.NORTH);

            String[] years = new String[201];
            for (int i = 0; i < 201; i++) {
                years[i] = String.valueOf(1900 + i);
            }
            String[] months = new String[12];
            String[] hours = new String[24];
            String[] mins = new String[60];
            for (int i = 0; i < 12; i++) {
                months[i] = String.valueOf(i + 1);
            }
            for (int i = 0; i < 24; i++) {
                hours[i] = String.valueOf(i);
            }
            for (int i = 0; i < 60; i++) {
                mins[i] = String.valueOf(i);
            }
            final PaperCombo yearBox = new PaperCombo(years);
            final PaperCombo monthBox = new PaperCombo(months);
            final PaperCombo dayBox = new PaperCombo(new String[]{"1"});
            final PaperCombo hourBox = new PaperCombo(hours);
            final PaperCombo minBox = new PaperCombo(mins);
            javax.swing.JComboBox<?>[] boxes = new javax.swing.JComboBox<?>[]{yearBox, monthBox, dayBox, hourBox, minBox};
            for (javax.swing.JComboBox<?> b : boxes) {
                b.setPreferredSize(new java.awt.Dimension(112, 38));
                b.setMaximumSize(new java.awt.Dimension(112, 38));
                b.setMinimumSize(new java.awt.Dimension(112, 38));
            }
            final Runnable rebuildDays = () -> {
                int y = Integer.parseInt(String.valueOf(yearBox.getSelectedItem()));
                int m = Integer.parseInt(String.valueOf(monthBox.getSelectedItem()));
                int len = java.time.YearMonth.of(y, m).lengthOfMonth();
                String sel = dayBox.getSelectedItem() == null ? "1" : String.valueOf(dayBox.getSelectedItem());
                int d = Math.max(1, Math.min(len, Integer.parseInt(sel)));
                dayBox.removeAllItems();
                for (int i = 1; i <= len; i++) {
                    dayBox.addItem(String.valueOf(i));
                }
                dayBox.setSelectedItem(String.valueOf(d));
            };
            yearBox.setSelectedItem(String.valueOf(t0.getYear()));
            monthBox.setSelectedItem(String.valueOf(t0.getMonthValue()));
            rebuildDays.run();
            dayBox.setSelectedItem(String.valueOf(t0.getDayOfMonth()));
            hourBox.setSelectedItem(String.valueOf(t0.getHour()));
            minBox.setSelectedItem(String.valueOf(t0.getMinute()));
            yearBox.addActionListener(e -> rebuildDays.run());
            monthBox.addActionListener(e -> rebuildDays.run());

            javax.swing.JPanel cols = new javax.swing.JPanel(new java.awt.GridLayout(1, 5, 10, 0));
            cols.setOpaque(false);
            cols.setPreferredSize(new java.awt.Dimension(660, 90));
            String[] names = {"年", "月", "日", "时", "分"};
            for (int i = 0; i < 5; i++) {
                javax.swing.JPanel col = new javax.swing.JPanel();
                col.setOpaque(false);
                col.setLayout(new javax.swing.BoxLayout(col, javax.swing.BoxLayout.Y_AXIS));
                javax.swing.JLabel l = new javax.swing.JLabel(names[i]);
                l.setFont(ChartPanel.body(12.0f));
                l.setForeground(MUTED);
                l.setAlignmentX(java.awt.Component.CENTER_ALIGNMENT);
                col.add(l);
                col.add(javax.swing.Box.createVerticalStrut(4));
                javax.swing.JComboBox<?> b = boxes[i];
                b.setAlignmentX(java.awt.Component.CENTER_ALIGNMENT);
                col.add(b);
                cols.add(col);
            }
            card.add(cols, java.awt.BorderLayout.CENTER);

            javax.swing.JPanel btns = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 10, 0));
            btns.setOpaque(false);
            PaperButton nowBtn = new PaperButton("此刻", false);
            PaperButton todayBtn = new PaperButton("今天", false);
            PaperButton cancel = new PaperButton("取消", false);
            PaperButton okBtn = new PaperButton("确定", true);
            nowBtn.addActionListener(e -> {
                java.time.LocalDateTime n = java.time.LocalDateTime.now().withSecond(0).withNano(0);
                yearBox.setSelectedItem(String.valueOf(n.getYear()));
                monthBox.setSelectedItem(String.valueOf(n.getMonthValue()));
                rebuildDays.run();
                dayBox.setSelectedItem(String.valueOf(n.getDayOfMonth()));
                hourBox.setSelectedItem(String.valueOf(n.getHour()));
                minBox.setSelectedItem(String.valueOf(n.getMinute()));
            });
            todayBtn.addActionListener(e -> {
                java.time.LocalDate n = java.time.LocalDate.now();
                yearBox.setSelectedItem(String.valueOf(n.getYear()));
                monthBox.setSelectedItem(String.valueOf(n.getMonthValue()));
                rebuildDays.run();
                dayBox.setSelectedItem(String.valueOf(n.getDayOfMonth()));
            });
            cancel.addActionListener(e -> dialog.dispose());
            okBtn.addActionListener(e -> {
                int y = Integer.parseInt(String.valueOf(yearBox.getSelectedItem()));
                int m = Integer.parseInt(String.valueOf(monthBox.getSelectedItem()));
                int d = Integer.parseInt(String.valueOf(dayBox.getSelectedItem()));
                int hh = Integer.parseInt(String.valueOf(hourBox.getSelectedItem()));
                int mm = Integer.parseInt(String.valueOf(minBox.getSelectedItem()));
                result[0] = java.time.LocalDateTime.of(y, m, d, hh, mm);
                dialog.dispose();
            });
            btns.add(nowBtn);
            btns.add(todayBtn);
            btns.add(cancel);
            btns.add(okBtn);
            card.add(btns, java.awt.BorderLayout.SOUTH);
            dialog.setContentPane(card);
            dialog.getRootPane().setDefaultButton(okBtn);
            dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(),
                    javax.swing.KeyStroke.getKeyStroke("ESCAPE"), javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
            dialog.pack();
            dialog.setLocationRelativeTo(owner);
            dialog.setVisible(true);
            return result[0];
        }

        /** 起卦前的档案信息（简道云 表格2 必填项：是否代占、大类、卦师、卦金）。 */
        private boolean askArchive() {
            final boolean[] ok = new boolean[]{false};
            java.awt.Window owner = javax.swing.SwingUtilities.getWindowAncestor(this);
            final javax.swing.JDialog dialog = new javax.swing.JDialog(owner, "档案信息", java.awt.Dialog.ModalityType.APPLICATION_MODAL);
            dialog.setUndecorated(true);
            dialog.setBackground(new java.awt.Color(0, 0, 0, 0));
            final javax.swing.JPanel card = new javax.swing.JPanel(new java.awt.BorderLayout(0, 12)) {
                @Override
                protected void paintComponent(java.awt.Graphics graphics) {
                    java.awt.Graphics2D g2 = (java.awt.Graphics2D) graphics.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(new Color(251, 247, 238));
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 18, 18);
                    g2.setColor(BORDER);
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 18, 18);
                    g2.dispose();
                }
            };
            card.setOpaque(false);
            card.setBorder(javax.swing.BorderFactory.createEmptyBorder(20, 26, 18, 26));
            javax.swing.JLabel titleLabel = new javax.swing.JLabel("档案信息（必填）");
            titleLabel.setFont(ChartPanel.display(19.0f));
            titleLabel.setForeground(INK);
            titleLabel.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                    javax.swing.BorderFactory.createMatteBorder(0, 4, 0, 0, CINNABAR),
                    javax.swing.BorderFactory.createEmptyBorder(0, 10, 0, 0)));
            javax.swing.JPanel head = new javax.swing.JPanel(new java.awt.BorderLayout());
            head.setOpaque(false);
            head.add(titleLabel, java.awt.BorderLayout.WEST);
            javax.swing.JLabel close = new javax.swing.JLabel("×");
            close.setFont(ChartPanel.body(18.0f));
            close.setForeground(MUTED);
            close.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
            close.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseClicked(java.awt.event.MouseEvent e) {
                    dialog.dispose();
                }
            });
            head.add(close, java.awt.BorderLayout.EAST);
            card.add(head, java.awt.BorderLayout.NORTH);

            javax.swing.JPanel form = new javax.swing.JPanel();
            form.setOpaque(false);
            form.setLayout(new javax.swing.BoxLayout(form, javax.swing.BoxLayout.Y_AXIS));
            String[] dzHolder = new String[]{this.daiZhan ? "是" : "不是"};
            final javax.swing.JComboBox<String> dzBox = this.textCombo(new String[]{"不是", "是"}, dzHolder);
            String[] catHolder = new String[]{this.category};
            final javax.swing.JComboBox<String> catBox = this.categoryCombo(catHolder);
            final javax.swing.JTextField guaShiField = this.hintField(this.guaShi, "必填");
            String[] feeHolder = new String[]{this.fee == null || this.fee.isEmpty() ? "*" : this.fee};
            final javax.swing.JComboBox<String> feeBox = this.feeCombo(feeHolder, dialog);
            final javax.swing.JTextField contactField = this.hintField(this.contact, "非必填");
            final javax.swing.JTextField extraField = this.hintField(this.extra, "非必填");
            final javax.swing.JLabel err = new javax.swing.JLabel(" ");
            err.setFont(ChartPanel.body(11.5f));
            err.setForeground(CINNABAR);
            err.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);

            this.addFormRow(form, "是否代占", dzBox, 38);
            final javax.swing.JPanel guaShiRow = this.addFormRow(form, "卦师", guaShiField, 38);
            this.addFormRow(form, "大类", catBox, 38);
            this.addFormRow(form, "卦金", feeBox, 38);
            this.addFormRow(form, "联系方式", contactField, 38);
            this.addFormRow(form, "其他补充", extraField, 38);
            form.add(err);
            card.add(form, java.awt.BorderLayout.CENTER);
            final java.awt.Window ownerRef = owner;
            guaShiRow.setVisible("是".equals(String.valueOf(dzBox.getSelectedItem())));
            dzBox.addActionListener(e -> {
                boolean show = "是".equals(String.valueOf(dzBox.getSelectedItem()));
                if (guaShiRow.isVisible() != show) {
                    guaShiRow.setVisible(show);
                    dialog.pack();
                    dialog.setLocationRelativeTo(ownerRef);
                }
            });

            javax.swing.JPanel btns = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 10, 0));
            btns.setOpaque(false);
            PaperButton cancel = new PaperButton("取消", false);
            PaperButton okBtn = new PaperButton("继续起卦", true);
            cancel.addActionListener(e -> dialog.dispose());
            okBtn.addActionListener(e -> {
                String cat = catHolder[0];
                boolean dz = "是".equals(String.valueOf(dzBox.getSelectedItem()));
                String gs = guaShiField.getText() == null ? "" : guaShiField.getText().trim();
                if (cat == null || cat.isEmpty()) {
                    err.setText("请选择大类（必填）");
                    return;
                }
                if (dz && gs.isEmpty()) {
                    err.setText("代占时请填写卦师（必填）");
                    return;
                }
                this.daiZhan = dz;
                this.category = cat;
                this.guaShi = dz ? gs : "";
                this.fee = feeHolder[0] == null || feeHolder[0].isEmpty() ? "*" : feeHolder[0];
                this.contact = contactField.getText() == null ? "" : contactField.getText().trim();
                this.extra = extraField.getText() == null ? "" : extraField.getText().trim();
                ok[0] = true;
                dialog.dispose();
            });
            btns.add(cancel);
            btns.add(okBtn);
            card.add(btns, java.awt.BorderLayout.SOUTH);
            dialog.setContentPane(card);
            dialog.getRootPane().setDefaultButton(okBtn);
            dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(),
                    javax.swing.KeyStroke.getKeyStroke("ESCAPE"), javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
            dialog.pack();
            dialog.setLocationRelativeTo(owner == null ? this : owner);
            dialog.setVisible(true);
            return ok[0];
        }

        private javax.swing.JTextField hintField(String value, String hint) {
            return new HintField(value, hint);
        }

        /** 修改当前卦的卦主信息：姓名 / 性别 / 占问 / 起卦时间（改时间则重算整盘）。 */
        /** 历史记录行的「修改」：只编辑这条历史记录（不切换盘面、历史列表保持在后面）。 */
        private void editHistoryEntry(int index) {
            java.util.List<LiuYaoHistory.Entry> list = this.history == null ? LiuYaoHistory.load() : this.history;
            if (index < 0 || index >= list.size()) {
                return;
            }
            final LiuYaoHistory.Entry entry = list.get(index);
            this.history = list;
            java.awt.Window owner = javax.swing.SwingUtilities.getWindowAncestor(this);
            final javax.swing.JDialog dialog = new javax.swing.JDialog(owner, "修改历史记录",
                    java.awt.Dialog.ModalityType.APPLICATION_MODAL);
            dialog.setUndecorated(true);
            dialog.setBackground(new java.awt.Color(0, 0, 0, 0));
            final javax.swing.JPanel card = new javax.swing.JPanel(new java.awt.BorderLayout(0, 12)) {
                @Override
                protected void paintComponent(java.awt.Graphics graphics) {
                    java.awt.Graphics2D g2 = (java.awt.Graphics2D) graphics.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(new Color(251, 247, 238));
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 18, 18);
                    g2.setColor(BORDER);
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 18, 18);
                    g2.dispose();
                }
            };
            card.setOpaque(false);
            card.setBorder(javax.swing.BorderFactory.createEmptyBorder(20, 26, 18, 26));
            javax.swing.JLabel titleLabel = new javax.swing.JLabel("修改历史记录");
            titleLabel.setFont(ChartPanel.display(19.0f));
            titleLabel.setForeground(INK);
            titleLabel.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                    javax.swing.BorderFactory.createMatteBorder(0, 4, 0, 0, CINNABAR),
                    javax.swing.BorderFactory.createEmptyBorder(0, 10, 0, 0)));
            card.add(titleLabel, java.awt.BorderLayout.NORTH);

            javax.swing.JPanel form = new javax.swing.JPanel();
            form.setOpaque(false);
            form.setLayout(new javax.swing.BoxLayout(form, javax.swing.BoxLayout.Y_AXIS));
            final javax.swing.JTextField nameField = this.dialogField(entry.name);
            final javax.swing.JTextField qField = this.dialogField(entry.question);
            final java.time.LocalDateTime[] timeSel = new java.time.LocalDateTime[]{entry.time().withSecond(0).withNano(0)};
            final PaperButton timeBtn = new PaperButton(timeSel[0].format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")), false);
            timeBtn.addActionListener(e -> {
                java.time.LocalDateTime picked = this.pickDateTime(javax.swing.SwingUtilities.getWindowAncestor(dialog), timeSel[0]);
                if (picked != null) {
                    timeSel[0] = picked;
                    timeBtn.setText(picked.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
                }
            });
            boolean female = "女".equals(entry.gender);
            final boolean[] maleSel = new boolean[]{!female};
            final PaperButton maleBtn = new PaperButton("男", maleSel[0]);
            final PaperButton femaleBtn = new PaperButton("女", !maleSel[0]);
            maleBtn.addActionListener(e -> {
                maleSel[0] = true;
                maleBtn.setPrimary(true);
                femaleBtn.setPrimary(false);
            });
            femaleBtn.addActionListener(e -> {
                maleSel[0] = false;
                maleBtn.setPrimary(false);
                femaleBtn.setPrimary(true);
            });
            javax.swing.JPanel sexRow = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 8, 0));
            sexRow.setOpaque(false);
            sexRow.add(maleBtn);
            sexRow.add(femaleBtn);
            String[] dzHolder = new String[]{entry.daiZhan ? "是" : "不是"};
            final javax.swing.JComboBox<String> dzBox = this.textCombo(new String[]{"不是", "是"}, dzHolder);
            String[] catHolder = new String[]{entry.category == null ? "" : entry.category};
            final javax.swing.JComboBox<String> catBox = this.categoryCombo(catHolder);
            final javax.swing.JTextField guaShiField = this.hintField(entry.guaShi == null ? "" : entry.guaShi, "必填");
            String[] feeHolder = new String[]{entry.fee == null || entry.fee.isEmpty() ? "*" : entry.fee};
            final javax.swing.JComboBox<String> feeBox = this.feeCombo(feeHolder, dialog);
            final javax.swing.JTextField contactField = this.hintField(entry.contact == null ? "" : entry.contact, "非必填");
            final javax.swing.JTextField extraField = this.hintField(entry.extra == null ? "" : entry.extra, "非必填");
            String[] verHolder = new String[]{entry.verified == null || entry.verified.isEmpty() ? "未知" : entry.verified};
            final javax.swing.JComboBox<String> verBox = this.textCombo(new String[]{"未知", "是", "否"}, verHolder);
            this.addFormRow(form, "卦主姓名", nameField, 38);
            this.addFormRow(form, "卦主性别", sexRow, 38);
            this.addFormRow(form, "占卜问题", qField, 38);
            this.addFormRow(form, "起卦时间", timeBtn, 38);
            if (!this.chartOnly) {
                this.addFormRow(form, "是否代占", dzBox, 38);
                final javax.swing.JPanel gsRow = this.addFormRow(form, "卦师", guaShiField, 38);
                this.addFormRow(form, "大类", catBox, 38);
                this.addFormRow(form, "卦金", feeBox, 38);
                this.addFormRow(form, "联系方式", contactField, 38);
                this.addFormRow(form, "其他补充", extraField, 38);
                this.addFormRow(form, "是否应验", verBox, 38);
                gsRow.setVisible("是".equals(String.valueOf(dzBox.getSelectedItem())));
                dzBox.addActionListener(e -> {
                    boolean show = "是".equals(String.valueOf(dzBox.getSelectedItem()));
                    if (gsRow.isVisible() != show) {
                        gsRow.setVisible(show);
                        dialog.pack();
                        dialog.setLocationRelativeTo(owner);
                    }
                });
            }
            javax.swing.JLabel hint = new javax.swing.JLabel("点击「起卦时间」可选择新的时间（时间转盘）；此修改只影响这条历史记录。");
            hint.setFont(ChartPanel.body(10.5f));
            hint.setForeground(FAINT);
            hint.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
            form.add(hint);
            card.add(form, java.awt.BorderLayout.CENTER);

            javax.swing.JPanel btns = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 10, 0));
            btns.setOpaque(false);
            PaperButton del = new PaperButton("删除本条", false);
            PaperButton cancel = new PaperButton("取消", false);
            PaperButton ok = new PaperButton("保存", true);
            del.addActionListener(e -> {
                int r = this.msgAsk("删除记录", "确定删除这条历史记录吗？删除后不可恢复。", new String[]{"删除", "取消"}, 1);
                if (r != 0) {
                    return;
                }
                list.remove(entry);
                LiuYaoHistory.save(list);
                this.history = list;
                dialog.dispose();
                this.repaint();
                this.showToast("已删除这条历史记录");
            });
            cancel.addActionListener(e -> dialog.dispose());
            ok.addActionListener(e -> {
                String name = nameField.getText() == null ? "" : nameField.getText().trim();
                String q = qField.getText() == null ? "" : qField.getText().trim();
                boolean dzSel = "是".equals(String.valueOf(dzBox.getSelectedItem()));
                String cat = catHolder[0];
                String gs = guaShiField.getText() == null ? "" : guaShiField.getText().trim();
                if (!this.chartOnly && name.isEmpty()) {
                    this.msgError("修改历史记录", "请填写卦主姓名（必填）");
                    return;
                }
                if (!this.chartOnly && !name.isEmpty() && !name.matches("[\u4e00-\u9fa5]{2,5}")) {
                    this.msgError("修改历史记录", "卦主姓名须为 2–5 个汉字（完整姓名）");
                    return;
                }
                if (!this.chartOnly && q.isEmpty()) {
                    this.msgError("修改历史记录", "请填写占卜问题（必填）");
                    return;
                }
                if (!this.chartOnly && (cat == null || cat.isEmpty())) {
                    this.msgError("修改历史记录", "请选择大类（必填）");
                    return;
                }
                if (!this.chartOnly && dzSel && gs.isEmpty()) {
                    this.msgError("修改历史记录", "代占时请填写卦师（必填）");
                    return;
                }
                entry.millis = timeSel[0].atZone(LiuYaoCore.ZONE).toInstant().toEpochMilli();
                entry.datetime = timeSel[0].format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
                entry.name = name;
                entry.gender = maleSel[0] ? "男" : "女";
                entry.question = q;
                if (!this.chartOnly) {
                    entry.daiZhan = dzSel;
                    entry.category = cat;
                    entry.guaShi = dzSel ? gs : "";
                    entry.fee = feeHolder[0] == null || feeHolder[0].isEmpty() ? "*" : feeHolder[0];
                    entry.contact = contactField.getText() == null ? "" : contactField.getText().trim();
                    entry.extra = extraField.getText() == null ? "" : extraField.getText().trim();
                    entry.verified = String.valueOf(verBox.getSelectedItem());
                }
                LiuYaoHistory.save(list);
                this.history = list;
                dialog.dispose();
                this.repaint();
                this.showToast("已修改历史记录");
            });
            btns.add(del);
            btns.add(cancel);
            btns.add(ok);
            card.add(btns, java.awt.BorderLayout.SOUTH);
            dialog.setContentPane(card);
            dialog.getRootPane().setDefaultButton(ok);
            dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(),
                    javax.swing.KeyStroke.getKeyStroke("ESCAPE"), javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
            dialog.pack();
            dialog.setLocationRelativeTo(owner == null ? this : owner);
            dialog.setVisible(true);
        }
        private void editChartInfo() {
            final String[] chosen = new String[]{null};
            java.awt.Window owner = javax.swing.SwingUtilities.getWindowAncestor(this);
            final javax.swing.JDialog dialog = new javax.swing.JDialog(owner, this.chartOnly ? "修改信息" : "修改卦主信息",
                    java.awt.Dialog.ModalityType.APPLICATION_MODAL);
            dialog.setUndecorated(true);
            dialog.setBackground(new java.awt.Color(0, 0, 0, 0));
            final javax.swing.JPanel card = new javax.swing.JPanel(new java.awt.BorderLayout(0, 12)) {
                @Override
                protected void paintComponent(java.awt.Graphics graphics) {
                    java.awt.Graphics2D g2 = (java.awt.Graphics2D) graphics.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(new Color(251, 247, 238));
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 18, 18);
                    g2.setColor(BORDER);
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 18, 18);
                    g2.dispose();
                }
            };
            card.setOpaque(false);
            card.setBorder(javax.swing.BorderFactory.createEmptyBorder(20, 26, 18, 26));
            javax.swing.JLabel titleLabel = new javax.swing.JLabel(this.chartOnly ? "修改信息" : "修改卦主信息");
            titleLabel.setFont(ChartPanel.display(19.0f));
            titleLabel.setForeground(INK);
            titleLabel.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                    javax.swing.BorderFactory.createMatteBorder(0, 4, 0, 0, CINNABAR),
                    javax.swing.BorderFactory.createEmptyBorder(0, 10, 0, 0)));
            card.add(titleLabel, java.awt.BorderLayout.NORTH);

            javax.swing.JPanel form = new javax.swing.JPanel();
            form.setOpaque(false);
            form.setLayout(new javax.swing.BoxLayout(form, javax.swing.BoxLayout.Y_AXIS));

            final javax.swing.JTextField nameField = this.dialogField(this.hostName);
            final javax.swing.JTextField qField = this.dialogField(this.question);
            final java.time.LocalDateTime[] timeSel = new java.time.LocalDateTime[]{this.chart.time.withSecond(0).withNano(0)};
            final PaperButton timeBtn = new PaperButton(timeSel[0].format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")), false);
            timeBtn.addActionListener(e -> {
                java.time.LocalDateTime picked = this.pickDateTime(javax.swing.SwingUtilities.getWindowAncestor(dialog), timeSel[0]);
                if (picked != null) {
                    timeSel[0] = picked;
                    timeBtn.setText(picked.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
                }
            });
            String[] dzHolder = new String[]{this.daiZhan ? "是" : "不是"};
            final javax.swing.JComboBox<String> dzBox = this.textCombo(new String[]{"不是", "是"}, dzHolder);
            String[] catHolder = new String[]{this.category};
            final javax.swing.JComboBox<String> catBox = this.categoryCombo(catHolder);
            final javax.swing.JTextField guaShiField = this.hintField(this.guaShi, "必填");
            String[] feeHolder = new String[]{this.fee == null || this.fee.isEmpty() ? "*" : this.fee};
            final javax.swing.JComboBox<String> feeBox = this.feeCombo(feeHolder, dialog);
            final javax.swing.JTextField contactField = this.hintField(this.contact, "非必填");
            final javax.swing.JTextField extraField = this.hintField(this.extra, "非必填");
            String[] verHolder = new String[]{this.verified == null || this.verified.isEmpty() ? "未知" : this.verified};
            final javax.swing.JComboBox<String> verBox = this.textCombo(new String[]{"未知", "是", "否"}, verHolder);
            final boolean[] maleSel = new boolean[]{this.male};
            final PaperButton maleBtn = new PaperButton("男", maleSel[0]);
            final PaperButton femaleBtn = new PaperButton("女", !maleSel[0]);
            maleBtn.addActionListener(e -> {
                maleSel[0] = true;
                maleBtn.setPrimary(true);
                femaleBtn.setPrimary(false);
            });
            femaleBtn.addActionListener(e -> {
                maleSel[0] = false;
                maleBtn.setPrimary(false);
                femaleBtn.setPrimary(true);
            });
            javax.swing.JPanel sexRow = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 8, 0));
            sexRow.setOpaque(false);
            sexRow.add(maleBtn);
            sexRow.add(femaleBtn);
            javax.swing.JPanel sexWrap = new javax.swing.JPanel(new java.awt.BorderLayout());
            sexWrap.setOpaque(false);
            sexWrap.add(sexRow, java.awt.BorderLayout.WEST);
            sexWrap.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, 42));
            sexWrap.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);

            this.addFormRow(form, "卦主姓名", nameField, 38);
            this.addFormRow(form, "卦主性别", sexWrap, 42);
            this.addFormRow(form, "占卜问题", qField, 38);
            this.addFormRow(form, "起卦时间", timeBtn, 38);
            if (!this.chartOnly) {
                this.addFormRow(form, "是否代占", dzBox, 38);
                final javax.swing.JPanel eGuaShiRow = this.addFormRow(form, "卦师", guaShiField, 38);
                this.addFormRow(form, "大类", catBox, 38);
                this.addFormRow(form, "卦金", feeBox, 38);
                this.addFormRow(form, "联系方式", contactField, 38);
                this.addFormRow(form, "其他补充", extraField, 38);
                this.addFormRow(form, "是否应验", verBox, 38);
                eGuaShiRow.setVisible("是".equals(String.valueOf(dzBox.getSelectedItem())));
                dzBox.addActionListener(e -> {
                    boolean show = "是".equals(String.valueOf(dzBox.getSelectedItem()));
                    if (eGuaShiRow.isVisible() != show) {
                        eGuaShiRow.setVisible(show);
                        dialog.pack();
                        dialog.setLocationRelativeTo(owner);
                    }
                });
            }
            javax.swing.JLabel hint = new javax.swing.JLabel(this.chartOnly ? "点击「起卦时间」可选择新的时间（时间转盘），改动后整盘按新时间重算" : "点击「起卦时间」可选择新的时间（时间转盘），改动后整盘按新时间重算；姓名请填完整姓名（导出自动拆姓/名）");
            hint.setFont(ChartPanel.body(10.5f));
            hint.setForeground(FAINT);
            hint.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
            form.add(hint);
            card.add(form, java.awt.BorderLayout.CENTER);

            javax.swing.JPanel btns = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 10, 0));
            btns.setOpaque(false);
            PaperButton cancel = new PaperButton("取消", false);
            PaperButton ok = new PaperButton("保存", true);
            cancel.addActionListener(e -> dialog.dispose());
            ok.addActionListener(e -> {
                java.time.LocalDateTime nt = timeSel[0];
                java.time.LocalDateTime old = this.chart.time;
                boolean timeChanged = !nt.equals(old);
                long oldMillis = old.atZone(LiuYaoCore.ZONE).toInstant().toEpochMilli();
                long newMillis = nt.atZone(LiuYaoCore.ZONE).toInstant().toEpochMilli();
                String name = nameField.getText() == null ? "" : nameField.getText().trim();
                String q = qField.getText() == null ? "" : qField.getText().trim();
                boolean dzSel = "是".equals(String.valueOf(dzBox.getSelectedItem()));
                String cat = catHolder[0];
                String gs = guaShiField.getText() == null ? "" : guaShiField.getText().trim();
                if (!this.chartOnly && name.isEmpty()) {
                    this.msgError("修改", "请填写卦主姓名（必填）");
                    return;
                }
                if (!this.chartOnly && !name.isEmpty() && !name.matches("[\u4e00-\u9fa5]{2,5}")) {
                    this.msgError("修改", "卦主姓名须为 2–5 个汉字（完整姓名）");
                    return;
                }
                if (!this.chartOnly && q.isEmpty()) {
                    this.msgError("修改", "请填写占卜问题（必填）");
                    return;
                }
                if (!this.chartOnly && (cat == null || cat.isEmpty())) {
                    this.msgError("修改", "请选择大类（必填）");
                    return;
                }
                if (!this.chartOnly && dzSel && gs.isEmpty()) {
                    this.msgError("修改", "代占时请填写卦师（必填）");
                    return;
                }
                this.hostName = name;
                this.question = q;
                this.male = maleSel[0];
                this.hostGender = maleSel[0] ? "男" : "女";
                this.daiZhan = dzSel;
                this.category = cat;
                this.guaShi = dzSel ? gs : "";
                this.fee = feeHolder[0] == null || feeHolder[0].isEmpty() ? "*" : feeHolder[0];
                this.contact = contactField.getText() == null ? "" : contactField.getText().trim();
                this.extra = extraField.getText() == null ? "" : extraField.getText().trim();
                this.verified = String.valueOf(verBox.getSelectedItem());
                java.util.List<LiuYaoHistory.Entry> list = this.history == null ? LiuYaoHistory.load() : this.history;
                LiuYaoCore.Chart newChart = timeChanged ? LiuYaoCore.chart(nt, this.chart.values) : this.chart;
                for (LiuYaoHistory.Entry entry : list) {
                    if (entry.millis == oldMillis && java.util.Arrays.equals(entry.values, this.chart.values)) {
                        entry.millis = newMillis;
                        entry.datetime = nt.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
                        entry.name = name;
                        entry.gender = this.hostGender;
                        entry.question = q;
                        entry.comment = this.comment == null ? "" : this.comment;
                        entry.yong = LiuYaoCore.yongCode(this.yongPos);
                        entry.code = LiuYaoCore.chartCode(newChart);
                        entry.daiZhan = this.daiZhan;
                        entry.guaShi = this.guaShi;
                        entry.category = this.category;
                        entry.fee = this.fee;
                        entry.contact = this.contact;
                        entry.extra = this.extra;
                        entry.verified = this.verified;
                        break;
                    }
                }
                this.history = list;
                LiuYaoHistory.save(list);
                if (timeChanged) {
                    this.chart = newChart;
                    this.syncAuxFlags();
            this.analysis = new LiuYaoAux.Analysis(newChart, this.yongPos, this.yongFu);
                }
                if (this.chartQuestionInput != null) {
                    this.chartQuestionInput.setText(q);
                }
                dialog.dispose();
                this.layoutEntryInputs();
                this.repaint();
                this.showToast("已修改" + (timeChanged ? "（整盘按新时间重算）" : ""));
            });
            btns.add(cancel);
            btns.add(ok);
            card.add(btns, java.awt.BorderLayout.SOUTH);
            dialog.setContentPane(card);
            dialog.getRootPane().setDefaultButton(ok);
            dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(),
                    javax.swing.KeyStroke.getKeyStroke("ESCAPE"), javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
            dialog.pack();
            dialog.setLocationRelativeTo(owner == null ? this : owner);
            dialog.setVisible(true);
        }

        private javax.swing.JPanel addFormRow(javax.swing.JPanel form, String label, java.awt.Component field, int height) {
            javax.swing.JPanel row = new javax.swing.JPanel(new java.awt.BorderLayout(8, 0));
            row.setOpaque(false);
            row.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, height + 6));
            row.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
            javax.swing.JLabel l = new javax.swing.JLabel(label);
            l.setFont(ChartPanel.body(12.5f));
            l.setForeground(MUTED);
            l.setPreferredSize(new java.awt.Dimension(84, height));
            row.add(l, java.awt.BorderLayout.WEST);
            row.add(field, java.awt.BorderLayout.CENTER);
            form.add(row);
            form.add(javax.swing.Box.createVerticalStrut(8));
            return row;
        }

        private void printChart() {
            PrinterJob printerJob = PrinterJob.getPrinterJob();
            printerJob.setJobName("六爻排盘 · " + this.chart.ben.name);
            BufferedImage bufferedImage = this.renderImage(2.0);
            printerJob.setPrintable((graphics, pageFormat, n) -> {
                if (n > 0) {
                    return Printable.NO_SUCH_PAGE;
                }
                Graphics2D graphics2D = (Graphics2D)graphics;
                double d = Math.min(pageFormat.getImageableWidth() / (double)bufferedImage.getWidth(),
                        pageFormat.getImageableHeight() / (double)bufferedImage.getHeight());
                graphics2D.translate(pageFormat.getImageableX(), pageFormat.getImageableY());
                graphics2D.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                graphics2D.drawImage(bufferedImage, 0, 0, (int)((double)bufferedImage.getWidth() * d),
                        (int)((double)bufferedImage.getHeight() * d), null);
                return Printable.PAGE_EXISTS;
            });
            if (!printerJob.printDialog()) {
                return;
            }
            try {
                printerJob.print();
                this.showToast("已发送到打印机");
            }
            catch (PrinterException printerException) {
                this.msgError("打印失败", "打印失败：" + printerException.getMessage());
            }
        }

        private BufferedImage renderImage(double d) {
            ChartPanel chartPanel = new ChartPanel(this.chart, this.sample, this.showFu, this.showKong, this.showPo,
                    this.showDayClash, this.showTomb);
            chartPanel.yongPos = this.yongPos;
            chartPanel.showNotes = this.showNotes;
            chartPanel.analysis = new LiuYaoAux.Analysis(this.chart, this.yongPos);
            chartPanel.setSize(1440, 960);
            int n = (int)Math.round(1440.0 * d);
            int n2 = (int)Math.round(960.0 * d);
            BufferedImage bufferedImage = new BufferedImage(n, n2, 1);
            Graphics2D graphics2D = bufferedImage.createGraphics();
            graphics2D.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics2D.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            graphics2D.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics2D.scale(d, d);
            chartPanel.paint(graphics2D);
            graphics2D.dispose();
            return bufferedImage;
        }

        private static java.util.List<String> wrap(Graphics2D graphics2D, String string, float f, Font font) {
            java.util.ArrayList<String> arrayList = new java.util.ArrayList<String>();
            graphics2D.setFont(font);
            FontMetrics fontMetrics = graphics2D.getFontMetrics();
            StringBuilder stringBuilder = new StringBuilder();
            for (int i = 0; i < string.length(); ++i) {
                char c = string.charAt(i);
                if (c == '\n') {
                    arrayList.add(stringBuilder.toString());
                    stringBuilder.setLength(0);
                    continue;
                }
                if (stringBuilder.length() > 0 && (float)fontMetrics.stringWidth(stringBuilder.toString() + c) > f) {
                    arrayList.add(stringBuilder.toString());
                    stringBuilder.setLength(0);
                }
                stringBuilder.append(c);
            }
            if (stringBuilder.length() > 0) {
                arrayList.add(stringBuilder.toString());
            }
            return arrayList;
        }

        private void setTime(LocalDateTime localDateTime) {
            this.setChart(LiuYaoCore.chart(localDateTime.withSecond(0).withNano(0), this.chart.values), false);
            this.showToast("时间已更新");
        }

        private void showToast(String string) {
            this.toast = string;
            this.toastUntil = System.currentTimeMillis() + 2600L;
            this.repaint();
            Timer timer = new Timer(2700, actionEvent -> {
                if (System.currentTimeMillis() >= this.toastUntil) {
                    this.toast = "";
                    this.repaint();
                }
            });
            timer.setRepeats(false);
            timer.start();
        }

        private void openPicker() {
            if (this.pickerOpen) {
                return;
            }
            this.pickerOpen = true;
            this.pickerTime = (this.view == 0 ? this.entryTime : this.chart.time).withSecond(0).withNano(0);
            this.pickerError = "";
            this.updatePickerInput();
            this.layoutPickerInput();
            this.layoutEntryInputs();
            this.repaint();
        }

        private void closePicker(boolean bl) {
            if (!this.pickerOpen) {
                return;
            }
            if (bl && !this.applyPickerInput(true)) {
                return;
            }
            if (bl) {
                if (this.view == 0) {
                    this.entryTime = this.pickerTime;
                } else {
                    this.setChart(LiuYaoCore.chart(this.pickerTime, this.chart.values), false);
                }
            }
            this.pickerOpen = false;
            this.pickerInput.setVisible(false);
            this.pickerError = "";
            this.overlayHotspots.clear();
            this.dragColumn = -1;
            this.layoutEntryInputs();
            this.repaint();
            this.requestFocusInWindow();
            if (bl) {
                this.showToast("时间已更新");
            }
        }

        private void setPickerTime(LocalDateTime localDateTime) {
            LocalDateTime localDateTime2 = localDateTime.withSecond(0).withNano(0);
            int n = Math.max(1900, Math.min(2100, localDateTime2.getYear()));
            localDateTime2 = localDateTime2.withYear(n);
            int n2 = YearMonth.of(localDateTime2.getYear(), localDateTime2.getMonth()).lengthOfMonth();
            if (localDateTime2.getDayOfMonth() > n2) {
                localDateTime2 = localDateTime2.withDayOfMonth(n2);
            }
            this.pickerTime = localDateTime2;
            this.pickerError = "";
            this.updatePickerInput();
            this.repaint();
        }

        private void updatePickerInput() {
            if (this.pickerInput == null || this.pickerTime == null) {
                return;
            }
            this.updatingPickerInput = true;
            this.pickerInput.setText(this.pickerTime.format(PICKER_FORMAT));
            this.updatingPickerInput = false;
        }

        private boolean applyPickerInput(boolean bl) {
            if (this.updatingPickerInput) {
                return true;
            }
            try {
                LocalDateTime localDateTime = LiuYaoApp.parseFlexibleDateTime(this.pickerInput.getText());
                if (localDateTime.getYear() < 1900 || localDateTime.getYear() > 2100) {
                    throw new IllegalArgumentException("year out of range");
                }
                this.setPickerTime(localDateTime);
                return true;
            }
            catch (RuntimeException runtimeException) {
                if (bl) {
                    this.pickerError = "请输入 1900–2100 之间的时间，如 2026-12-06 15:04";
                    this.pickerInput.requestFocusInWindow();
                    this.pickerInput.selectAll();
                    this.repaint();
                }
                return false;
            }
        }

        private void layoutPickerInput() {
            // 已取消文本输入时间：转盘输入框永远隐藏
            if (this.pickerInput != null) {
                this.pickerInput.setVisible(false);
            }
        }

        private Rectangle pickerCardRect() {
            return new Rectangle(340, 200, 760, 490);
        }

        private int wheelColumnAt(Point point) {
            for (int i = 0; i < 5; ++i) {
                int n = 392 + i * 134;
                if (!new Rectangle(n - 6, 372, 132, 232).contains(point)) continue;
                return i;
            }
            return -1;
        }

        private void wheelClick(String string, Point point) {
            int n = string.charAt(5) - 48;
            int n2 = Math.round((float)(point.y - 488) / 46.0f);
            if (n2 != 0) {
                this.adjustWheel(n, Math.max(-2, Math.min(2, n2)));
            }
        }

        private void adjustWheel(int n, int n2) {
            if (n2 == 0) {
                return;
            }
            LocalDateTime localDateTime = this.pickerTime;
            switch (n) {
                case 0: {
                    int n3 = Math.max(1900, Math.min(2100, localDateTime.getYear() + n2));
                    localDateTime = localDateTime.withYear(n3);
                    break;
                }
                case 1: {
                    int n4 = Math.floorMod(localDateTime.getMonthValue() - 1 + n2, 12) + 1;
                    localDateTime = localDateTime.withMonth(n4);
                    break;
                }
                case 2: {
                    int n5 = YearMonth.of(localDateTime.getYear(), localDateTime.getMonth()).lengthOfMonth();
                    int n6 = Math.floorMod(localDateTime.getDayOfMonth() - 1 + n2, n5) + 1;
                    localDateTime = localDateTime.withDayOfMonth(n6);
                    break;
                }
                case 3: {
                    localDateTime = localDateTime.withHour(Math.floorMod(localDateTime.getHour() + n2, 24));
                    break;
                }
                case 4: {
                    localDateTime = localDateTime.withMinute(Math.floorMod(localDateTime.getMinute() + n2, 60));
                    break;
                }
                default: {
                    return;
                }
            }
            this.setPickerTime(localDateTime);
        }

        private String wheelValue(int n, int n2) {
            LocalDateTime localDateTime = this.pickerTime;
            return switch (n) {
                case 0 -> {
                    int var4_4 = localDateTime.getYear() + n2;
                    if (var4_4 >= 1900 && var4_4 <= 2100) {
                        yield String.valueOf(var4_4);
                    }
                    yield null;
                }
                case 1 -> String.format(Locale.ROOT, "%02d", Math.floorMod(localDateTime.getMonthValue() - 1 + n2, 12) + 1);
                case 2 -> {
                    int var4_5 = YearMonth.of(localDateTime.getYear(), localDateTime.getMonth()).lengthOfMonth();
                    int var5_6 = localDateTime.getDayOfMonth() + n2;
                    if (var5_6 >= 1 && var5_6 <= var4_5) {
                        yield String.format(Locale.ROOT, "%02d", var5_6);
                    }
                    yield null;
                }
                case 3 -> String.format(Locale.ROOT, "%02d", Math.floorMod(localDateTime.getHour() + n2, 24));
                case 4 -> String.format(Locale.ROOT, "%02d", Math.floorMod(localDateTime.getMinute() + n2, 60));
                default -> null;
            };
        }

        private void manual() {
            ManualDialog manualDialog = new ManualDialog(SwingUtilities.getWindowAncestor(this), new int[]{7, 7, 7, 7, 7, 7});
            int[] nArray = manualDialog.showDialog();
            if (nArray == null) {
                return;
            }
            this.setChart(LiuYaoCore.chart(this.chart.time, nArray), true);
            this.sample = false;
            this.showToast("已按手动爻象排盘");
        }

        private void save() {
            JFileChooser jFileChooser = new JFileChooser();
            jFileChooser.setDialogTitle("保存排盘图片");
            String string = "六爻排盘_" + this.chart.time.format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm")) + ".png";
            jFileChooser.setSelectedFile(new File(string));
            if (jFileChooser.showSaveDialog(this) != 0) {
                return;
            }
            File file = jFileChooser.getSelectedFile();
            if (!file.getName().toLowerCase(Locale.ROOT).endsWith(".png")) {
                file = new File(file.getParentFile(), file.getName() + ".png");
            }
            try {
                LiuYaoApp.writeShareCard(this.chart, this.analysis, this.question, this.hostName, this.genderText(),
                        this.comment, this.yongPos, this.yongFu, file, 2.0);
                this.msgInfo("保存成功", "图片已保存：\n" + file.getAbsolutePath());
            }
            catch (IOException iOException) {
                this.msgError("保存失败", "保存失败：" + iOException.getMessage());
            }
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D graphics2D = (Graphics2D)graphics.create();
            graphics2D.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics2D.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            graphics2D.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics2D.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            graphics2D.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            graphics2D.setPaint(new GradientPaint(0.0f, 0.0f, new Color(251, 247, 238), Math.max(1, this.getWidth()), Math.max(1, this.getHeight()), new Color(235, 223, 203)));
            graphics2D.fillRect(0, 0, this.getWidth(), this.getHeight());
            double d = Math.max(0.01, Math.min((double)this.getWidth() / 1440.0, (double)this.getHeight() / 960.0));
            double d2 = ((double)this.getWidth() - 1440.0 * d) / 2.0;
            double d3 = ((double)this.getHeight() - 960.0 * d) / 2.0;
            graphics2D.translate(d2, d3);
            graphics2D.scale(d, d);
            this.hotspots.clear();
            this.overlayHotspots.clear();
            this.draw(graphics2D);
            graphics2D.dispose();
        }

        private void draw(Graphics2D graphics2D) {
            this.drawBackground(graphics2D);
            this.drawHeader(graphics2D);
            if (this.view == 0) {
                this.drawEntry(graphics2D);
            } else {
                this.drawSidebar(graphics2D);
                this.drawChart(graphics2D);
            }
            if (this.overlay != 0) {
                this.drawOverlay(graphics2D);
            }
            if (this.pickerOpen) {
                this.drawPicker(graphics2D);
            }
        }

        private Color noteColor(int n) {
            switch (n) {
                case LiuYaoAux.K_YONG: {
                    return CINNABAR;
                }

                case LiuYaoAux.K_BIAN: {
                    return new Color(150, 70, 50);
                }
                case LiuYaoAux.K_FU: {
                    return new Color(122, 106, 82);
                }
                case LiuYaoAux.K_BAD: {
                    return new Color(192, 57, 43);
                }
                default: {
                    return new Color(132, 120, 102);
                }
            }
        }

        private void drawBackground(Graphics2D graphics2D) {
            int n;
            int n2;
            int n3;
            int n4;
            GradientPaint gradientPaint = new GradientPaint(0.0f, 0.0f, new Color(251, 247, 238), 1440.0f, 960.0f, new Color(235, 223, 203));
            graphics2D.setPaint(gradientPaint);
            graphics2D.fillRect(0, 0, 1440, 960);
            graphics2D.setStroke(new BasicStroke(1.0f));
            graphics2D.setColor(new Color(139, 106, 63, 16));
            graphics2D.drawOval(1050, -260, 650, 650);
            graphics2D.drawOval(1105, -205, 540, 540);
            graphics2D.setColor(new Color(139, 106, 63, 10));
            graphics2D.drawOval(-180, 540, 560, 560);
            Random random = new Random(20261206L);
            for (n4 = 0; n4 < 900; ++n4) {
                n3 = random.nextInt(1440);
                n2 = random.nextInt(960);
                n = 4 + random.nextInt(11);
                graphics2D.setColor(new Color(90, 70, 40, n));
                graphics2D.fillRect(n3, n2, 1, 1);
            }
            for (n4 = 0; n4 < 90; ++n4) {
                n3 = random.nextInt(1440);
                n2 = random.nextInt(960);
                n = 3 + random.nextInt(12);
                graphics2D.setColor(new Color(90, 70, 40, 5 + random.nextInt(6)));
                graphics2D.drawLine(n3, n2, n3 + n, n2 + (random.nextBoolean() ? 1 : 0));
            }
        }

        private void drawHeader(Graphics2D graphics2D) {
            int n = 48;
            int n2 = 30;
            int n3 = 56;
            graphics2D.setColor(new Color(0, 0, 0, 18));
            graphics2D.fillRoundRect(n + 1, n2 + 3, n3, n3, 10, 10);
            graphics2D.setColor(CINNABAR);
            graphics2D.fillRoundRect(n, n2, n3, n3, 10, 10);
            graphics2D.setColor(new Color(255, 255, 255, 70));
            graphics2D.setStroke(new BasicStroke(1.0f));
            graphics2D.drawRoundRect(n + 5, n2 + 5, n3 - 10, n3 - 10, 6, 6);
            ChartPanel.textCenter(graphics2D, "六", (float)n + (float)n3 / 2.0f, n2 + 24, ChartPanel.display(19.0f), new Color(255, 246, 236));
            ChartPanel.textCenter(graphics2D, "爻", (float)n + (float)n3 / 2.0f, n2 + 45, ChartPanel.display(19.0f), new Color(255, 246, 236));
            ChartPanel.text(graphics2D, "六爻排盘", 122.0f, 74.0f, ChartPanel.display(40.0f), INK);
            ChartPanel.spacedText(graphics2D, LiuYaoApp.VERSION, 126.0f, 98.0f, ChartPanel.body(12.0f), MUTED, 1.0f);
            // 顶部「设置」入口（显示设置从侧栏移到这里）
            boolean bl = "settings".equals(this.hovered);
            int n4 = 1392;
            int n5 = 30;
            int n6 = 96;
            this.register("settings", n4 - n6, n5, n6, 36);
            graphics2D.setColor(bl ? new Color(178, 58, 47, 26) : new Color(255, 252, 245, 130));
            graphics2D.fillRoundRect(n4 - n6, n5, n6, 36, 9, 9);
            graphics2D.setColor(bl ? new Color(178, 58, 47, 170) : new Color(212, 194, 169));
            graphics2D.setStroke(new BasicStroke(1.0f));
            graphics2D.drawRoundRect(n4 - n6, n5, n6, 36, 9, 9);
            ChartPanel.textCenter(graphics2D, "设 置", (float)(n4 - n6) + (float)n6 / 2.0f, n5 + 24, ChartPanel.body(12.0f), bl ? CINNABAR : INK);
            // 顶部：辞典 / 万年历
            this.drawHeaderButton(graphics2D, "dict", 976, 30, 90, 36, "辞 典");
            this.drawHeaderButton(graphics2D, "calendar", 1074, 30, 90, 36, "万年历");
            // 顶部用户头像 / 登录入口（设置左侧）
            boolean avHover = "avatarMenu".equals(this.hovered);
            if (this.loggedIn) {
                int ax = 1240;
                int ay = 26;
                int as = 46;
                this.register("avatarMenu", ax - 8, ay - 6, as + 16, as + 14);
                if (avHover) {
                    graphics2D.setColor(new Color(178, 58, 47, 18));
                    graphics2D.fillOval(ax - 7, ay - 5, as + 14, as + 14);
                }
                this.drawAvatar(graphics2D, ax, ay, as);
            } else {
                int bx = 1184;
                int by = 30;
                int bw = 104;
                int bh = 36;
                this.register("avatarMenu", bx, by, bw, bh);
                graphics2D.setColor(avHover ? new Color(178, 58, 47, 26) : new Color(255, 252, 245, 130));
                graphics2D.fillRoundRect(bx, by, bw, bh, 9, 9);
                graphics2D.setColor(avHover ? new Color(178, 58, 47, 170) : new Color(212, 194, 169));
                graphics2D.setStroke(new BasicStroke(1.0f));
                graphics2D.drawRoundRect(bx, by, bw, bh, 9, 9);
                ChartPanel.textCenter(graphics2D, "登录 / 注册", bx + bw / 2.0f, by + 24, ChartPanel.body(11.5f), avHover ? CINNABAR : INK);
            }
            // 盘面顶部：占问（可编辑）
            if (this.view == 1) {
                int n8 = 420;
                int n9 = 24;
                int n10 = 550;
                int n11 = 46;
                this.register("qbar", n8, n9, n10, n11);
                boolean bl2 = "qbar".equals(this.hovered);
                graphics2D.setColor(new Color(255, 253, 248, 200));
                graphics2D.fillRoundRect(n8, n9, n10, n11, 10, 10);
                graphics2D.setColor(bl2 ? new Color(178, 58, 47, 160) : new Color(214, 198, 173));
                graphics2D.setStroke(new BasicStroke(1.0f));
                graphics2D.drawRoundRect(n8, n9, n10, n11, 10, 10);
                ChartPanel.spacedText(graphics2D, "占问", n8 + 16, n9 + 30, ChartPanel.body(11.5f), CINNABAR, 1.0f);
                // 界面里由输入框自己显示文字；导出 PNG 时输入框不存在，这里补画
                boolean bl3 = this.rendering || this.chartQuestionInput == null || !this.chartQuestionInput.isVisible();
                if (this.question.isEmpty()) {
                    if (bl3) {
                        ChartPanel.text(graphics2D, "点此输入占问之事（可不填）", n8 + 68, n9 + 30, ChartPanel.body(12.0f), FAINT);
                    }
                } else if (bl3) {
                    ChartPanel.text(graphics2D, this.ellipsis(graphics2D, this.question, 470.0f, ChartPanel.body(12.0f)), n8 + 68, n9 + 30, ChartPanel.body(12.0f), INK);
                }
            }
            graphics2D.setColor(new Color(178, 58, 47, 45));
            graphics2D.fillRect(48, 112, 1344, 1);
        }

        private void drawSidebar(Graphics2D graphics2D) {
            int n = 48;
            int n2 = 304;
            // ── 起卦时间 ────────────────────────────────────────────────────
            int n3 = 124;
            ChartPanel.card(graphics2D, n, n3, n2, 186);
            this.sectionLabel(graphics2D, "起卦时间", n + 20, n3 + 29);
            boolean bl = "date".equals(this.hovered);
            if (bl) {
                graphics2D.setColor(new Color(178, 58, 47, 10));
                graphics2D.fillRoundRect(n + 12, n3 + 36, 186, 46, 10, 10);
            }
            ChartPanel.text(graphics2D, this.chart.time.format(DateTimeFormatter.ofPattern("yyyy.MM.dd")), n + 20, n3 + 69, ChartPanel.display(30.0f), INK);
            ChartPanel.text(graphics2D, LiuYaoCore.weekday(this.chart.time) + " · 公历", n + 20, n3 + 91, ChartPanel.body(11.0f), MUTED);
            boolean bl2 = "time".equals(this.hovered);
            if (bl2) {
                graphics2D.setColor(new Color(178, 58, 47, 10));
                graphics2D.fillRoundRect(n + 12, n3 + 96, 142, 42, 10, 10);
            }
            ChartPanel.text(graphics2D, this.chart.time.format(DateTimeFormatter.ofPattern("HH:mm")), n + 20, n3 + 131, ChartPanel.display(27.0f), INK);
            ChartPanel.text(graphics2D, "时", n + 110, n3 + 129, ChartPanel.body(11.0f), MUTED);
            this.register("date", n + 12, n3 + 34, 186, 48);
            this.register("time", n + 12, n3 + 94, 142, 44);
            this.smallButton(graphics2D, "today", n + 212, n3 + 36, 72, 28, "今天");
            this.smallButton(graphics2D, "now", n + 212, n3 + 96, 72, 28, "此刻");


            // ── 起卦 ────────────────────────────────────────────────────────
            int n5 = 322;
            ChartPanel.card(graphics2D, n, n5, n2, 156);
            this.sectionLabel(graphics2D, "起卦", n + 20, n5 + 29);
            boolean bl4 = "backEntry".equals(this.hovered);
            this.register("backEntry", n + 16, n5 + 38, 272, 64);
            graphics2D.setColor(new Color(141, 43, 36, 35));
            graphics2D.fillRoundRect(n + 17, n5 + 42, 272, 64, 14, 14);
            graphics2D.setPaint(new GradientPaint(n + 16, n5 + 38, bl4 ? new Color(201, 85, 70) : new Color(185, 66, 55), n + 16, n5 + 102, CINNABAR_DARK));
            graphics2D.fillRoundRect(n + 16, n5 + 38, 272, 64, 14, 14);
            graphics2D.setColor(new Color(255, 246, 236, 45));
            graphics2D.setStroke(new BasicStroke(1.0f));
            graphics2D.drawRoundRect(n + 17, n5 + 39, 270, 62, 13, 13);
            ChartPanel.textCenter(graphics2D, "起  卦", (float)n + 152.0f, n5 + 66, ChartPanel.display(24.0f), new Color(255, 248, 238));
            ChartPanel.textCenter(graphics2D, "五种起卦方式", (float)n + 152.0f, n5 + 88, ChartPanel.body(10.0f), new Color(255, 244, 232, 190));
            this.ghostButton(graphics2D, "export", n + 16, n5 + 110, 88, 34, "保存导出");
            this.ghostButton(graphics2D, "history", n + 112, n5 + 110, 88, 34, "历史记录");
            this.ghostButton(graphics2D, "editChart", n + 208, n5 + 110, 80, 34, "修改");

            // ── 论断 ────────────────────────────────────────────────────────
            int n7 = 490;
            ChartPanel.card(graphics2D, n, n7, n2, 414);
            this.sectionLabel(graphics2D, "论断", n + 20, n7 + 27);
            this.smallButton(graphics2D, "comment", n + 304 - 16 - 84, n7 + 12, 84, 28,
                    (this.comment == null || this.comment.isEmpty()) ? "解评" : "解评·" + (this.comment.length() > 9 ? "写" : "有"));
            // 导出图片时补上卦主（界面里不显示，按需求只在保存结果中出现）
            if (this.rendering && (this.hostName != null && !this.hostName.isEmpty())) {
                ChartPanel.text(graphics2D, "卦主 " + this.hostName + " · " + this.genderText(),
                        n + 20, n7 + 52, ChartPanel.body(11.0f), MUTED);
            }

            ChartPanel.text(graphics2D, this.analysis.guaTi, n + 20, n7 + 84, ChartPanel.display(19.0f), INK);
            ChartPanel.text(graphics2D, this.analysis.shiYing, n + 20, n7 + 104, ChartPanel.body(10.5f), MUTED);
            if (this.yongPos >= 1) {
                ChartPanel.text(graphics2D, this.analysis.yongText, n + 20, n7 + 134, ChartPanel.body(11.0f), CINNABAR);
                ChartPanel.text(graphics2D, this.analysis.yongDetail, n + 20, n7 + 156, ChartPanel.body(9.0f), FAINT);
            } else {
                ChartPanel.text(graphics2D, "未定用神", n + 20, n7 + 134, ChartPanel.body(11.0f), MUTED);
            }
            ChartPanel.text(graphics2D, "点任一爻行 → 在详解里定用神", n + 20, n7 + 186, ChartPanel.body(9.0f), FAINT);
            graphics2D.setColor(new Color(223, 209, 187, 110));
            graphics2D.fillRect(n + 20, n7 + 204, n2 - 40, 1);
            this.sectionLabel(graphics2D, "卦级提示", n + 20, n7 + 232);
            int n8 = n7 + 254;
            for (String string : this.analysis.chartNotes) {
                if (n8 > n7 + 396) {
                    break;
                }
                for (String string2 : ChartPanel.wrap(graphics2D, "· " + string, (float)n2 - 44.0f, ChartPanel.body(11.0f))) {
                    ChartPanel.text(graphics2D, string2, n + 20, n8, ChartPanel.body(11.0f), MUTED);
                    n8 += 18;
                }
            }
        }

        /** 按宽度截断文字并加省略号。 */
        private String ellipsis(Graphics2D graphics2D, String string, float f, Font font) {
            graphics2D.setFont(font);
            FontMetrics fontMetrics = graphics2D.getFontMetrics();
            if ((float)fontMetrics.stringWidth(string) <= f) {
                return string;
            }
            StringBuilder stringBuilder = new StringBuilder();
            for (int i = 0; i < string.length(); ++i) {
                if ((float)fontMetrics.stringWidth(stringBuilder.toString() + string.charAt(i) + "…") > f) {
                    break;
                }
                stringBuilder.append(string.charAt(i));
            }
            return stringBuilder + "…";
        }

        // ══════════════════════════════════════════════════════════════════
        //  起卦页
        // ══════════════════════════════════════════════════════════════════
        private static final int ENTRY_X = 280;
        private static final int ENTRY_Y = 124;
        private static final int ENTRY_W = 880;
        private static final int ENTRY_H = 780;


        private JTextField newEntryField() {
            JTextField jTextField = new JTextField();
            jTextField.setOpaque(false);
            jTextField.setForeground(INK);
            jTextField.setCaretColor(CINNABAR);
            jTextField.setSelectionColor(new Color(178, 58, 47, 55));
            jTextField.setSelectedTextColor(INK);
            jTextField.setFont(ChartPanel.body(14.0f));
            jTextField.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
            jTextField.setVisible(false);
            return jTextField;
        }

        private void layoutEntryInputs() {
            if (this.questionInput == null) {
                return;
            }
            if (this.getWidth() <= 0 || this.getHeight() <= 0) {
                this.questionInput.setVisible(false);
                if (this.chartQuestionInput != null) {
                    this.chartQuestionInput.setVisible(false);
                }
                return;
            }
            double d = Math.min((double)this.getWidth() / 1440.0, (double)this.getHeight() / 960.0);
            double d2 = ((double)this.getWidth() - 1440.0 * d) / 2.0;
            double d3 = ((double)this.getHeight() - 960.0 * d) / 2.0;

            // 弹层 / 时间转盘打开时，原生输入框一律隐藏（否则会透在弹层上）
            boolean overlayOpen = this.overlay != 0 || this.pickerOpen;
            // 起卦页：占卜问题输入框
            boolean entryVisible = this.view == 0 && !overlayOpen;
            this.placeEntryField(this.questionInput, d2, d3, d, ENTRY_X + 48, ENTRY_Y + 118, ENTRY_W - 96, 40);
            this.questionInput.setVisible(entryVisible);
            if (entryVisible) {
                this.setComponentZOrder(this.questionInput, 0);
            }

            // 起卦页：卦主姓名
            this.placeEntryField(this.nameInput, d2, d3, d, ENTRY_X + 298, ENTRY_Y + 270, 250, 30);
            this.nameInput.setVisible(entryVisible);
            if (entryVisible) {
                this.setComponentZOrder(this.nameInput, 0);
            }

            // 解评弹层：文本域
            if (this.commentScroll != null) {
                boolean show = this.overlay == 7;
                this.placeEntryComponent(this.commentScroll, d2, d3, d, 390, 276, 660, 320);
                this.commentScroll.setVisible(show);
                if (show) {
                    this.setComponentZOrder(this.commentScroll, 0);
                }
            }

            // 起卦方式=编码起卦：编码输入框
            if (this.codeInput != null) {
                boolean showCode = entryVisible && this.method == 4;
                this.placeEntryField(this.codeInput, d2, d3, d, ENTRY_X + 208, ENTRY_Y + 432, 400, 40);
                this.codeInput.setVisible(showCode);
                if (showCode) {
                    this.setComponentZOrder(this.codeInput, 0);
                }
            }

            // 盘面：顶部占问输入框
            if (this.chartQuestionInput != null) {
                boolean chartVisible = this.view == 1 && !overlayOpen;
                this.placeEntryField(this.chartQuestionInput, d2, d3, d, 486, 30, 484, 38);
                this.chartQuestionInput.setVisible(chartVisible);
                if (chartVisible) {
                    this.setComponentZOrder(this.chartQuestionInput, 0);
                }
            }
        }

        /** 性别文案。 */
        private String genderText() {
            if (this.hostGender != null && !this.hostGender.isEmpty()) {
                return this.hostGender;
            }
            return this.male ? "\u7537" : "\u5973";
        }

        /** 盘面顶部输入框改动后同步到 this.question。 */
        private void syncQuestionFromChart() {
            this.question = this.chartQuestionInput.getText() == null ? "" : this.chartQuestionInput.getText().trim();
            this.repaint();
        }

        private void placeEntryComponent(javax.swing.JComponent jComponent, double d, double d2, double d3, int n, int n2, int n3, int n4) {
            jComponent.setBounds((int)Math.round(d + (double)n * d3), (int)Math.round(d2 + (double)n2 * d3),
                    (int)Math.round((double)n3 * d3), (int)Math.round((double)n4 * d3));
        }

        private void placeEntryField(JTextField jTextField, double d, double d2, double d3, int n, int n2, int n3, int n4) {
            jTextField.setBounds((int)Math.round(d + (double)n * d3), (int)Math.round(d2 + (double)n2 * d3),
                    (int)Math.round((double)n3 * d3), (int)Math.round((double)n4 * d3));
            jTextField.setFont(ChartPanel.body((float)(14.0 * d3)));
            int n5 = Math.max(4, (int)Math.round(12.0 * d3));
            jTextField.setBorder(BorderFactory.createEmptyBorder(0, n5, 0, n5));
        }

        private void chipButton(Graphics2D graphics2D, String string, int n, int n2, int n3, int n4, String string2, boolean bl) {
            this.register(string, n, n2, n3, n4);
            boolean bl2 = string.equals(this.hovered);
            if (bl) {
                graphics2D.setColor(new Color(178, 58, 47, 26));
                graphics2D.fillRoundRect(n, n2, n3, n4, 8, 8);
                graphics2D.setColor(new Color(178, 58, 47, 150));
                graphics2D.setStroke(new BasicStroke(1.0f));
                graphics2D.drawRoundRect(n, n2, n3, n4, 8, 8);
                ChartPanel.textCenter(graphics2D, string2, (float)n + (float)n3 / 2.0f, n2 + n4 / 2 + 4, ChartPanel.bodyBold(11.5f), CINNABAR);
            } else {
                graphics2D.setColor(bl2 ? new Color(243, 231, 213) : new Color(255, 252, 245, 120));
                graphics2D.fillRoundRect(n, n2, n3, n4, 8, 8);
                graphics2D.setColor(new Color(212, 194, 169));
                graphics2D.setStroke(new BasicStroke(1.0f));
                graphics2D.drawRoundRect(n, n2, n3, n4, 8, 8);
                ChartPanel.textCenter(graphics2D, string2, (float)n + (float)n3 / 2.0f, n2 + n4 / 2 + 4, ChartPanel.body(11.5f), bl2 ? CINNABAR : MUTED);
            }
        }

        private void drawEntry(Graphics2D graphics2D) {
            int n = ENTRY_X;
            int n2 = ENTRY_Y;
            int n3 = ENTRY_W;
            ChartPanel.card(graphics2D, n, n2, n3, 780);
            int n4 = n + 48;
            int n5 = n3 - 96;
            ChartPanel.text(graphics2D, "起 卦", n4, n2 + 62, ChartPanel.display(30.0f), INK);
            graphics2D.setColor(new Color(223, 209, 187, 150));
            graphics2D.fillRect(n4, n2 + 80, n5, 1);

            // 占卜问题
            ChartPanel.text(graphics2D, "占卜问题", n4, n2 + 110, ChartPanel.body(11.0f), MUTED);
            graphics2D.setColor(new Color(255, 253, 248, 235));
            graphics2D.fillRoundRect(n4, n2 + 118, n5, 40, 9, 9);
            graphics2D.setColor(new Color(216, 199, 176, 170));
            graphics2D.setStroke(new BasicStroke(1.0f));
            graphics2D.drawRoundRect(n4, n2 + 118, n5, 40, 9, 9);
            if (this.questionInput.getText() == null || this.questionInput.getText().isEmpty()) {
                ChartPanel.text(graphics2D, this.chartOnly ? "占问之事（选填）" : "占问之事（必填）", n4 + 14, n2 + 143, ChartPanel.body(11.0f), FAINT);
            }

            // 起卦时间（在此确定，起卦后沿用）
            ChartPanel.text(graphics2D, "起卦时间", n4, n2 + 186, ChartPanel.body(11.0f), MUTED);
            boolean bl = "entryTime".equals(this.hovered);
            graphics2D.setColor(bl ? new Color(243, 231, 213) : new Color(255, 252, 245, 130));
            graphics2D.fillRoundRect(n4, n2 + 194, 300, 34, 9, 9);
            graphics2D.setColor(bl ? new Color(178, 58, 47, 120) : new Color(212, 194, 169));
            graphics2D.setStroke(new BasicStroke(1.0f));
            graphics2D.drawRoundRect(n4, n2 + 194, 300, 34, 9, 9);
            this.register("entryTime", n4, n2 + 194, 300, 34);
            ChartPanel.text(graphics2D, this.entryTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")), n4 + 14, n2 + 217, ChartPanel.body(13.0f), INK);
            this.smallButton(graphics2D, "entryNow", n4 + 312, n2 + 194, 72, 34, "此刻");

            // 卦主性别
            ChartPanel.text(graphics2D, "卦主性别", n4, n2 + 262, ChartPanel.body(11.0f), MUTED);
            this.chipButton(graphics2D, "entrySex0", n4, n2 + 270, 100, 30, "男", this.male);
            this.chipButton(graphics2D, "entrySex1", n4 + 110, n2 + 270, 100, 30, "女", !this.male);

            // 卦主姓名（保存时带上，盘面不显示）
            ChartPanel.text(graphics2D, "卦主姓名", n4 + 250, n2 + 262, ChartPanel.body(11.0f), MUTED);
            graphics2D.setColor(new Color(255, 253, 248, 235));
            graphics2D.fillRoundRect(n4 + 250, n2 + 270, 250, 30, 9, 9);
            graphics2D.setColor(new Color(216, 199, 176, 170));
            graphics2D.setStroke(new BasicStroke(1.0f));
            graphics2D.drawRoundRect(n4 + 250, n2 + 270, 250, 30, 9, 9);
            if (this.nameInput.getText() == null || this.nameInput.getText().isEmpty()) {
                ChartPanel.text(graphics2D, this.chartOnly ? "姓名（选填）" : "完整姓名（2–5 个汉字）", n4 + 264, n2 + 290, ChartPanel.body(11.0f), FAINT);
            }

            // 起卦方式
            ChartPanel.text(graphics2D, "起卦方式", n4, n2 + 330, ChartPanel.body(11.0f), MUTED);
            for (int i = 0; i < METHODS.length; i++) {
                this.chipButton(graphics2D, "entryMethod" + i, n4 + i * 158, n2 + 338, 150, 36, METHODS[i], this.method == i);
            }

            // 方式面板
            int n6 = n2 + 390;
            graphics2D.setColor(new Color(251, 246, 235, 170));
            graphics2D.fillRoundRect(n4, n6, n5, 236, 14, 14);
            graphics2D.setColor(new Color(223, 209, 187, 150));
            graphics2D.setStroke(new BasicStroke(1.0f));
            graphics2D.drawRoundRect(n4, n6, n5, 236, 14, 14);
            this.drawMethodPanel(graphics2D, n4, n6, n5);
            ChartPanel.textCenter(graphics2D, METHOD_HINTS[this.method], (float)n4 + (float)n5 / 2.0f, n6 + 218, ChartPanel.body(11.0f), FAINT);

            if (!this.entryError.isEmpty()) {
                ChartPanel.textCenter(graphics2D, this.entryError, (float)n + (float)n3 / 2.0f, n2 + 640, ChartPanel.body(10.0f), CINNABAR);
            }

            // 主按钮
            boolean bl2 = "startCast".equals(this.hovered);
            int n7 = n2 + 654;
            int n8 = 280;
            int n9 = n + (n3 - n8) / 2;
            this.register("startCast", n9, n7, n8, 56);
            graphics2D.setColor(new Color(141, 43, 36, 30));
            graphics2D.fillRoundRect(n9 + 1, n7 + 4, n8, 56, 14, 14);
            graphics2D.setPaint(new GradientPaint(n9, n7, bl2 ? new Color(201, 85, 70) : new Color(185, 66, 55), n9, n7 + 56, CINNABAR_DARK));
            graphics2D.fillRoundRect(n9, n7, n8, 56, 14, 14);
            graphics2D.setColor(new Color(255, 246, 236, 45));
            graphics2D.setStroke(new BasicStroke(1.0f));
            graphics2D.drawRoundRect(n9 + 1, n7 + 1, n8 - 2, 54, 13, 13);
            ChartPanel.textCenter(graphics2D, this.castButtonLabel(), (float)n9 + (float)n8 / 2.0f, n7 + 36, ChartPanel.display(20.0f), new Color(255, 248, 238));
        }

        /** 主按钮文案随起卦方式变化。 */
        private String castButtonLabel() {
            if (this.method == 1) {
                if (this.onlineShaking) {
                    return "停止";
                }
                if (this.onlineCount > 0 && this.onlineCount < 6) {
                    return "开始摇卦（第" + LiuYaoAux.Li(this.onlineCount + 1) + "爻）";
                }
                return "开始摇卦";
            }
            return "开始起卦";
        }

        /** 开始摇卦动画；停止时才计一爻。 */
        private void startShaking() {
            this.onlineShaking = true;
            this.onlineAnimFrame = 0;
            if (this.onlineTimer == null) {
                this.onlineTimer = new javax.swing.Timer(100, actionEvent -> {
                    this.onlineAnimFrame++;
                    this.repaint();
                });
                this.onlineTimer.setRepeats(true);
            }
            this.onlineTimer.start();
            this.repaint();
        }

        private void stopShaking() {
            this.onlineShaking = false;
            if (this.onlineTimer != null) {
                this.onlineTimer.stop();
            }
            this.repaint();
        }

        /** 摇卦 GIF（coins\摇卦.gif）的帧；没有则退回 正面/背面 两帧。 */
        private java.awt.Image shakeFrame(int n) {
            if (this.shakeFrames == null) {
                this.shakeFrames = this.loadShakeFrames();
            }
            if (this.shakeFrames.isEmpty()) {
                return null;
            }
            return this.shakeFrames.get(Math.floorMod(n, this.shakeFrames.size()));
        }

        private java.util.List<java.awt.Image> loadShakeFrames() {
            java.util.List<java.awt.Image> out = new java.util.ArrayList<java.awt.Image>();
            java.util.ArrayList<java.io.File> dirs = new java.util.ArrayList<java.io.File>();
            String prop = System.getProperty("liuyao.coins");
            if (prop != null && !prop.trim().isEmpty()) {
                dirs.add(new java.io.File(prop));
            }
            try {
                java.io.File loc = new java.io.File(ChartPanel.class.getProtectionDomain()
                        .getCodeSource().getLocation().toURI());
                java.io.File dir = loc.isFile() ? loc.getParentFile() : loc;
                dirs.add(new java.io.File(dir, "coins"));
                if (dir.getParentFile() != null) {
                    dirs.add(new java.io.File(dir.getParentFile(), "coins"));
                }
            } catch (Exception ignored) { }
            dirs.add(new java.io.File("coins"));
            String[] names = new String[]{"摇卦.gif", "摇卦.GIF", "shake.gif"};
            for (java.io.File d : dirs) {
                for (String nm : names) {
                    java.io.File gif = new java.io.File(d, nm);
                    if (!gif.isFile()) {
                        continue;
                    }
                    try (javax.imageio.stream.ImageInputStream iis = javax.imageio.ImageIO.createImageInputStream(gif)) {
                        java.util.Iterator<javax.imageio.ImageReader> it = javax.imageio.ImageIO.getImageReaders(iis);
                        if (!it.hasNext()) {
                            continue;
                        }
                        javax.imageio.ImageReader reader = it.next();
                        reader.setInput(iis);
                        int count = reader.getNumImages(true);
                        for (int i = 0; i < count; i++) {
                            out.add(reader.read(i));
                        }
                        reader.dispose();
                        if (!out.isEmpty()) {
                            return out;
                        }
                    } catch (Exception ignored) { }
                }
            }
            java.awt.Image front = ChartPanel.coinImage(0);
            java.awt.Image back = ChartPanel.coinImage(1);
            if (front != null) {
                out.add(front);
            }
            if (back != null) {
                out.add(back);
            }
            return out;
        }

        /** 画一枚图片铜钱（GIF 帧），无图时退回矢量铜钱。 */
        private void drawCoinImage(Graphics2D graphics2D, float f, float f2, float f3, java.awt.Image image, int fallbackFace) {
            if (image == null) {
                ChartPanel.drawCoin(graphics2D, f, f2, f3, fallbackFace);
                return;
            }
            int n = (int)(f - f3);
            int n2 = (int)(f2 - f3);
            int n3 = (int)(f3 * 2.0f);
            graphics2D.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics2D.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics2D.drawImage(image, n, n2, n3, n3, null);
        }

        /** 四种方式各自的面板内容。 */
        private void drawMethodPanel(Graphics2D graphics2D, int n, int n2, int n3) {
            if (this.method == 0) {
                // 电脑排盘：不再画铜钱（直接成卦）
                return;
            }
            if (this.method == 1) {
                int n8 = n + n3 / 2;
                ChartPanel.textCenter(graphics2D, "在线摇卦", (float)n8, n2 + 20, ChartPanel.body(13.0f), INK);
                for (int i = 0; i < 3; i++) {
                    float fcx = (float)n8 - 130.0f + (float)(i * 130);
                    float fcy = (float)n2 + 62.0f;
                    if (this.onlineShaking) {
                        java.awt.Image gif = this.shakeFrame(this.onlineAnimFrame + i);
                        this.drawCoinImage(graphics2D, fcx, fcy, 36.0f, gif, (this.onlineAnimFrame + i) % 2);
                    } else {
                        this.drawCoin(graphics2D, fcx, fcy, 36.0f, this.coinFaces[i]);
                    }
                }
                int[] n4 = this.onlineValues == null ? new int[6] : this.onlineValues;
                int n5 = this.onlineCount;
                for (int row = 0; row < 6; row++) {
                    int i = 5 - row;                     // 传统排列：上爻在最上、初爻在最下
                    int n6 = n2 + 106 + row * 14;
                    int n7 = n4[i];
                    boolean done = i < n5;
                    ChartPanel.text(graphics2D, LiuYaoAux.Li(i + 1) + "爻", (float)(n8 - 190), n6 + 10,
                            ChartPanel.body(10.0f), MUTED);
                    if (done) {
                        boolean bl = n7 == 7 || n7 == 9;
                        boolean bl2 = n7 == 6 || n7 == 9;
                        ChartPanel.drawYao(graphics2D, n8 - 60, n6 + 4, 100, bl, bl2, false);
                        ChartPanel.text(graphics2D, bl2 ? (bl ? "老阳 9" : "老阴 6") : (bl ? "少阳 7" : "少阴 8"),
                                (float)(n8 + 50), n6 + 10, ChartPanel.body(9.5f), bl2 ? CINNABAR : MUTED);
                    } else {
                        ChartPanel.text(graphics2D, "待摇", (float)(n8 - 60), n6 + 10, ChartPanel.body(9.5f), FAINT);
                    }
                }
                return;
            }
            if (this.method == 2) {
                String string = this.benBits < 0 ? "请选择" : LiuYaoCore.NAME_BY_BITS[this.benBits >> 3 & 7][this.benBits & 7];
                String string2 = this.bianBits < 0 ? "无（静卦）" : LiuYaoCore.NAME_BY_BITS[this.bianBits >> 3 & 7][this.bianBits & 7];
                ChartPanel.text(graphics2D, "本卦", n + 60.0f, n2 + 60, ChartPanel.body(12.0f), MUTED);
                this.nameSelectButton(graphics2D, "namePickBen", n + 120, n2 + 38, 320, 34, string, this.benBits >= 0);
                ChartPanel.text(graphics2D, "变卦", n + 60.0f, n2 + 120, ChartPanel.body(12.0f), MUTED);
                this.nameSelectButton(graphics2D, "namePickBian", n + 120, n2 + 98, 320, 34, string2, this.bianBits >= 0);
                if (this.benBits >= 0) {
                    String string3 = this.bianBits < 0 ? "静卦" : this.bianBits == this.benBits ? "静卦（与变卦同卦）" : "之卦：" + LiuYaoCore.NAME_BY_BITS[this.bianBits >> 3 & 7][this.bianBits & 7];
                    ChartPanel.text(graphics2D, string3, n + 120.0f, n2 + 168, ChartPanel.body(10.0f), FAINT);
                }
                return;
            }
            if (this.method == 4) {
                ChartPanel.text(graphics2D, "卦象编码", n + 60.0f, n2 + 70, ChartPanel.body(12.0f), MUTED);
                graphics2D.setColor(new Color(255, 253, 248, 235));
                graphics2D.fillRoundRect(n + 160, n2 + 42, 400, 40, 9, 9);
                graphics2D.setColor(new Color(216, 199, 176, 170));
                graphics2D.setStroke(new BasicStroke(1.0f));
                graphics2D.drawRoundRect(n + 160, n2 + 42, 400, 40, 9, 9);
                if (this.codeInput.getText() == null || this.codeInput.getText().isEmpty()) {
                    ChartPanel.text(graphics2D, "如 5166 或 5166c", n + 176, n2 + 67, ChartPanel.body(11.5f), FAINT);
                }
                ChartPanel.text(graphics2D, "前两位本卦码、后两位变卦码；末尾可加 a–f 表用神（初爻…上爻）",
                        n + 60.0f, n2 + 112, ChartPanel.body(10.5f), FAINT);
                ChartPanel.text(graphics2D, "宫：乾10 巽20 坎30 离40 艮50 兑60 震70 坤80；本宫10 一世11 … 游魂16 归魂17",
                        n + 60.0f, n2 + 134, ChartPanel.body(10.5f), FAINT);
                return;
            }
            ChartPanel.textCenter(graphics2D, "点「开始起卦」后，逐爻点选 6 / 7 / 8 / 9", (float)(n + n3 / 2), n2 + 110, ChartPanel.body(13.0f), MUTED);
        }

        private void nameSelectButton(Graphics2D graphics2D, String string, int n, int n2, int n3, int n4, String string2, boolean bl) {
            this.register(string, n, n2, n3, n4);
            boolean bl2 = string.equals(this.hovered);
            graphics2D.setColor(bl2 ? new Color(243, 231, 213) : new Color(255, 253, 248, 220));
            graphics2D.fillRoundRect(n, n2, n3, n4, 9, 9);
            graphics2D.setColor(bl2 ? new Color(178, 58, 47, 140) : new Color(212, 194, 169));
            graphics2D.setStroke(new BasicStroke(1.0f));
            graphics2D.drawRoundRect(n, n2, n3, n4, 9, 9);
            ChartPanel.textCenter(graphics2D, string2, (float)n + (float)n3 / 2.0f, n2 + 22, ChartPanel.body(13.0f), bl ? INK : MUTED);
        }
        /** 画一枚方孔铜钱：币体径向渐变 + 内外郭 + 地章 + 方孔 + 四字钱文（正面）/ 细纹（背面）。 */
        /** 把两枚铜钱按指定尺寸原生绘制成透明 PNG（供 --export-coins 使用）。 */
        static void exportCoins(java.io.File file, int n) throws java.io.IOException {
            file.mkdirs();
            String[] stringArray = new String[]{"正面", "背面"};
            for (int i = 0; i < 2; ++i) {
                java.awt.image.BufferedImage bufferedImage = new java.awt.image.BufferedImage(n, n, 2);
                Graphics2D graphics2D = bufferedImage.createGraphics();
                graphics2D.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                graphics2D.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                graphics2D.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                graphics2D.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
                graphics2D.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                ChartPanel.drawCoin(graphics2D, n / 2.0f, n / 2.0f - n * 0.01f, n * 0.45f, i);
                graphics2D.dispose();
                javax.imageio.ImageIO.write(bufferedImage, "png", new java.io.File(file, stringArray[i] + ".png"));
            }
        }
        /** 铜钱图片来源：coins\正面.png / coins\背面.png（优先），否则用内置矢量画法。 */
        private static final java.util.HashMap<Integer, Object> COIN_IMAGES = new java.util.HashMap<Integer, Object>();

        private static java.awt.Image coinImage(int n) {
            if (COIN_IMAGES.containsKey(n)) {
                return (java.awt.Image)COIN_IMAGES.get(n);
            }
            java.awt.Image image = ChartPanel.loadCoinImage(n);
            COIN_IMAGES.put(n, image);
            return image;
        }

        private static java.awt.Image loadCoinImage(int n) {
            String[] stringArray = n == 0
                    ? new String[]{"正面", "字面", "zheng", "front"}
                    : new String[]{"背面", "字背", "bei", "back"};
            java.util.ArrayList<java.io.File> arrayList = new java.util.ArrayList<java.io.File>();
            String string = System.getProperty("liuyao.coins");
            if (string != null && !string.trim().isEmpty()) {
                arrayList.add(new java.io.File(string));
            }
            try {
                java.io.File file = new java.io.File(ChartPanel.class.getProtectionDomain()
                        .getCodeSource().getLocation().toURI());
                java.io.File file2 = file.isFile() ? file.getParentFile() : file;
                arrayList.add(new java.io.File(file2, "coins"));
                if (file2.getParentFile() != null) {
                    arrayList.add(new java.io.File(file2.getParentFile(), "coins"));
                }
            }
            catch (Exception exception) {
                // 忽略：取不到运行位置时只用当前目录
            }
            arrayList.add(new java.io.File("coins"));
            String[] stringArray2 = new String[]{".png", ".jpg", ".jpeg"};
            for (java.io.File file : arrayList) {
                for (String string2 : stringArray) {
                    for (String string3 : stringArray2) {
                        java.io.File file3 = new java.io.File(file, string2 + string3);
                        if (!file3.isFile()) continue;
                        try {
                            return javax.imageio.ImageIO.read(file3);
                        }
                        catch (Exception exception) {
                            // 读失败就当没有
                        }
                    }
                }
            }
            for (String string4 : stringArray) {
                try (java.io.InputStream inputStream = ChartPanel.class.getResourceAsStream("/assets/coins/" + string4 + ".png")) {
                    if (inputStream != null) {
                        return javax.imageio.ImageIO.read(inputStream);
                    }
                }
                catch (Exception exception) {
                    // 忽略
                }
            }
            return null;
        }

        private static void drawCoin(Graphics2D graphics2D, float f, float f2, float f3, int n) {
            java.awt.Image image = ChartPanel.coinImage(n);
            if (image != null) {
                int n5 = (int)(f - f3);
                int n6 = (int)(f2 - f3);
                int n7 = (int)(f3 * 2.0f);
                graphics2D.setColor(new Color(20, 12, 6, 45));
                graphics2D.fillOval(n5 + (int)(f3 * 0.06f), n6 + (int)(f3 * 0.14f), n7, n7);
                graphics2D.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                graphics2D.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                graphics2D.drawImage(image, n5, n6, n7, n7, null);
                return;
            }
            int n2 = (int)(f - f3);
            int n3 = (int)(f2 - f3);
            int n4 = (int)(f3 * 2.0f);            // 投影
            graphics2D.setColor(new Color(20, 12, 6, 45));
            graphics2D.fillOval(n2 + (int)(f3 * 0.06f), n3 + (int)(f3 * 0.14f), n4, n4);
            // 币体（左上受光）
            RadialGradientPaint radialGradientPaint = new RadialGradientPaint(
                    new Point2D.Float(f - f3 * 0.34f, f2 - f3 * 0.42f), f3 * 1.55f,
                    new float[]{0.0f, 0.42f, 0.78f, 1.0f},
                    new Color[]{new Color(242, 222, 176), new Color(202, 168, 108),
                            new Color(150, 116, 66), new Color(94, 68, 38)});
            graphics2D.setPaint(radialGradientPaint);
            graphics2D.fillOval(n2, n3, n4, n4);
            // 外郭（边）
            graphics2D.setColor(new Color(92, 66, 36, 210));
            graphics2D.setStroke(new BasicStroke(Math.max(1.0f, f3 * 0.055f)));
            graphics2D.drawOval(n2, n3, n4, n4);
            // 内郭（地章边线）
            int n5 = (int)(f3 * 0.13f);
            graphics2D.setColor(new Color(255, 244, 214, 70));
            graphics2D.setStroke(new BasicStroke(Math.max(1.0f, f3 * 0.03f)));
            graphics2D.drawOval(n2 + n5, n3 + n5, n4 - n5 * 2, n4 - n5 * 2);
            // 中心方孔（含内壁阴影与下缘高光）
            int n6 = (int)(f3 * 0.27f);
            graphics2D.setColor(new Color(74, 52, 28, 90));
            graphics2D.fillRect((int)f - n6 - 2, (int)f2 - n6 - 2, n6 * 2 + 4, n6 * 2 + 4);
            graphics2D.setColor(new Color(38, 26, 14));
            graphics2D.fillRect((int)f - n6, (int)f2 - n6, n6 * 2, n6 * 2);
            graphics2D.setColor(new Color(255, 232, 190, 70));
            graphics2D.setStroke(new BasicStroke(1.0f));
            graphics2D.drawLine((int)f - n6, (int)f2 + n6, (int)f + n6, (int)f2 + n6);
            graphics2D.setColor(new Color(120, 92, 56, 170));
            graphics2D.drawRect((int)f - n6, (int)f2 - n6, n6 * 2, n6 * 2);
            if (n == 0) {
                // 正面钱文：上乾 下隆 右通 左寶
                float f4 = f3 * 0.33f;
                Font font = ChartPanel.display(f4).deriveFont(Font.BOLD);
                coinChar(graphics2D, "乾", f, f2 - f3 * 0.58f, font);
                coinChar(graphics2D, "隆", f, f2 + f3 * 0.58f, font);
                coinChar(graphics2D, "通", f + f3 * 0.56f, f2, font);
                coinChar(graphics2D, "寶", f - f3 * 0.56f, f2, font);
            } else {
                // 背面：左右两支满文式竖笔（圆头带钩）+ 一道浅磨痕
                float f5 = f3 * 0.52f;
                float f6 = f3 * 0.30f;
                graphics2D.setColor(new Color(88, 62, 34, 195));
                graphics2D.setStroke(new BasicStroke(Math.max(1.2f, f3 * 0.055f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                graphics2D.drawLine((int)(f - f5), (int)(f2 - f6), (int)(f - f5), (int)(f2 + f6));
                graphics2D.drawLine((int)(f - f5), (int)(f2 - f6 * 0.45f), (int)(f - f5 + f3 * 0.11f), (int)(f2 - f6 * 0.45f));
                graphics2D.drawLine((int)(f + f5), (int)(f2 - f6), (int)(f + f5), (int)(f2 + f6 * 0.32f));
                graphics2D.drawLine((int)(f + f5 - f3 * 0.13f), (int)(f2 + f6 * 0.32f), (int)(f + f5), (int)(f2 + f6));
                graphics2D.setColor(new Color(255, 244, 214, 50));
                graphics2D.setStroke(new BasicStroke(1.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                graphics2D.drawLine((int)(f - f3 * 0.40f), (int)(f2 - f3 * 0.64f), (int)(f + f3 * 0.22f), (int)(f2 - f3 * 0.74f));
            }
        }

        /** 钱文：先打一层浅色浮雕再压深色字面。 */
        private static void coinChar(Graphics2D graphics2D, String string, float f, float f2, Font font) {
            graphics2D.setFont(font);
            FontMetrics fontMetrics = graphics2D.getFontMetrics();
            float f3 = f - (float)fontMetrics.stringWidth(string) / 2.0f;
            float f4 = f2 + (float)fontMetrics.getAscent() / 2.0f - (float)fontMetrics.getDescent() / 2.0f;
            graphics2D.setColor(new Color(255, 246, 220, 70));
            graphics2D.drawString(string, f3 + 1.0f, f4 - 1.0f);
            graphics2D.setColor(new Color(92, 66, 36, 225));
            graphics2D.drawString(string, f3, f4);
        }

        private void drawChart(Graphics2D graphics2D) {
            int n = 372;
            int n2 = 124;
            int n3 = 1020;
            int n4 = 780;
            ChartPanel.card(graphics2D, n, n2, n3, n4);
            int n5 = 398;
            int n6 = 1366;
            int n7 = 148;
            this.drawPillars(graphics2D, n5, 240, 968, 78);
            if (this.chart.hasMoving) {
                this.chip(graphics2D, "本卦", n5, n7, 44, 20, CINNABAR, new Color(178, 58, 47, 100));
                ChartPanel.text(graphics2D, this.chart.ben.name, n5, 204.0f, ChartPanel.display(34.0f), INK);
                String string = "世" + ChartPanel.positionName(this.chart.ben.shi) + " · 应" + ChartPanel.positionName(this.chart.ben.ying);
                this.drawPalaceMeta(graphics2D, this.chart.ben, " · " + this.chart.ben.sequenceLabel() + "卦 · " + string + this.codeSuffix(), n5, 228.0f, ChartPanel.body(11.0f));
                ChartPanel.text(graphics2D, "→", 760.0f, 202.0f, ChartPanel.display(28.0f), new Color(168, 130, 70, 170));
                int n8 = 806;
                this.chip(graphics2D, "变卦", n8, n7, 44, 20, GOLD, new Color(168, 130, 70, 90));
                ChartPanel.text(graphics2D, this.chart.bian.name, n8, 204.0f, ChartPanel.display(34.0f), INK);
                ChartPanel.text(graphics2D, "之卦 · " + this.chart.bian.palaceName() + "宫 · " + this.chart.bian.palaceElementName() + " · 六亲仍以本宫论", n8, 228.0f, ChartPanel.body(11.0f), MUTED);
                if (this.sample) {
                    this.chip(graphics2D, "示例盘", 1082, n7, 66, 20, GOLD, new Color(168, 130, 70, 80));
                }
                this.drawMiniHexagram(graphics2D, 1290, 151, 88, 12);
                this.drawColumnHeader(graphics2D, n5, 330, 968, true);
                this.drawRows(graphics2D, n5, 354, 968, 82, true);
            } else {
                int n9 = (n5 + n6) / 2;
                int n10 = 612;
                int n11 = (n5 + n6 - n10) / 2;
                this.chip(graphics2D, "本卦", n9 - 22, n7, 44, 20, CINNABAR, new Color(178, 58, 47, 100));
                ChartPanel.textCenter(graphics2D, this.chart.ben.name, n9, 204.0f, ChartPanel.display(34.0f), INK);
                String string = "世" + ChartPanel.positionName(this.chart.ben.shi) + " · 应" + ChartPanel.positionName(this.chart.ben.ying);
                String string2 = " · " + this.chart.ben.sequenceLabel() + "卦 · " + string + " · 静卦" + this.codeSuffix();
                String string3 = this.chart.ben.palaceName() + "宫 · ";
                String string4 = this.chart.ben.palaceElementName();
                float f = ChartPanel.width(graphics2D, string3, ChartPanel.body(11.0f)) + ChartPanel.width(graphics2D, string4, ChartPanel.body(11.0f)) + ChartPanel.width(graphics2D, string2, ChartPanel.body(11.0f));
                this.drawPalaceMeta(graphics2D, this.chart.ben, string2, (float)n9 - f / 2.0f, 228.0f, ChartPanel.body(11.0f));
                if (this.sample) {
                    this.chip(graphics2D, "示例盘", 1082, n7, 66, 20, GOLD, new Color(168, 130, 70, 80));
                }
                this.drawMiniHexagram(graphics2D, 1290, 151, 88, 12);
                this.drawColumnHeader(graphics2D, n11, 330, n10, false);
                this.drawRows(graphics2D, n11, 354, n10, 82, false);
            }
            this.drawChartLock(graphics2D);
            this.drawFooter(graphics2D, n5, 856, 968);
        }

        /** 头部锁定键：锁定时点击爻行看详解；解锁后点击爻行改本爻爻象，再锁定重排。 */
        private void editLineValue(int pos) {
            int cur = this.chart.values[pos - 1];
            int curIdx = cur == 7 ? 0 : (cur == 8 ? 1 : (cur == 9 ? 2 : 3));
            int r = this.msgAsk("修改爻象", "第" + ChartPanel.positionName(pos) + "爻：选择爻象。改完请点「已锁定」处的按钮重新锁定重排。",
                    new String[]{"少阳（静阳 7）", "少阴（静阴 8）", "老阳（动阳 9）", "老阴（动阴 6）"}, curIdx);
            if (r < 0) {
                return;
            }
            int v = r == 0 ? 7 : (r == 1 ? 8 : (r == 2 ? 9 : 6));
            int[] vals = this.chart.values.clone();
            vals[pos - 1] = v;
            this.setChart(LiuYaoCore.chart(this.chart.time, vals), false);
            this.showToast("第" + ChartPanel.positionName(pos) + "爻已修改（点「未锁定」完成重排）");
        }

        private void drawChartLock(Graphics2D g) {
            int x = 990;
            int y = 146;
            int w = 88;
            int h = 28;
            this.register("chartLock", x, y, w, h);
            boolean hov = "chartLock".equals(this.hovered);
            g.setColor(this.chartLocked ? new Color(178, 58, 47, hov ? 34 : 20) : new Color(255, 252, 245, hov ? 200 : 150));
            g.fillRoundRect(x, y, w, h, 8, 8);
            g.setColor(this.chartLocked ? new Color(178, 58, 47, 190) : new Color(190, 170, 140));
            g.setStroke(new BasicStroke(1.0f));
            g.drawRoundRect(x, y, w, h, 8, 8);
            ChartPanel.textCenter(g, this.chartLocked ? "已锁定" : "未锁定", x + w / 2.0f, y + 19,
                    ChartPanel.body(11.0f), this.chartLocked ? CINNABAR : MUTED);
        }

        private void drawPillars(Graphics2D graphics2D, int n, int n2, int n3, int n4) {
            int n5;
            int n6;
            graphics2D.setColor(new Color(251, 246, 235, 170));
            graphics2D.fillRoundRect(n, n2, n3, n4, 12, 12);
            graphics2D.setColor(new Color(223, 209, 187, 130));
            graphics2D.setStroke(new BasicStroke(1.0f));
            graphics2D.drawRoundRect(n, n2, n3, n4, 12, 12);
            LiuYaoCore.Pillar[] pillarArray = new LiuYaoCore.Pillar[]{this.chart.pillars.year, this.chart.pillars.month, this.chart.pillars.day, this.chart.pillars.hour};
            String[] stringArray = new String[]{"年柱", "月柱", "日柱", "时柱"};
            String[] stringArray2 = new String[]{"", "月建", "日建", ""};
            int n7 = n + 16;
            int n8 = 196;
            for (n6 = 0; n6 < 4; ++n6) {
                n5 = n7 + n6 * n8;
                boolean bl = n6 == 1 || n6 == 2;
                if (bl) {
                    // 月柱 / 日柱：重点标出（淡朱底 + 朱红描边 + 小标签）
                    int n12 = n5 - 10;
                    int n13 = n2 + 5;
                    int n14 = n8 - 16;
                    int n15 = n4 - 10;
                    graphics2D.setColor(new Color(178, 58, 47, 18));
                    graphics2D.fillRoundRect(n12, n13, n14, n15, 10, 10);
                    graphics2D.setColor(new Color(178, 58, 47, 150));
                    graphics2D.setStroke(new BasicStroke(1.4f));
                    graphics2D.drawRoundRect(n12, n13, n14, n15, 10, 10);
                    graphics2D.setStroke(new BasicStroke(1.0f));
                }
                ChartPanel.spacedText(graphics2D, stringArray[n6], n5, n2 + 20,
                        ChartPanel.body(bl ? 10.0f : 9.0f), bl ? CINNABAR : MUTED, 1.4f);
                if (bl) {
                    float f0 = ChartPanel.width(graphics2D, stringArray[n6], ChartPanel.body(10.0f)) + 12.0f;
                    graphics2D.setColor(new Color(178, 58, 47, 235));
                    graphics2D.fillRoundRect((int)((float)n5 + f0), n2 + 8, 34, 15, 5, 5);
                    ChartPanel.textCenter(graphics2D, stringArray2[n6], (float)((int)((float)n5 + f0)) + 17.0f,
                            n2 + 19, ChartPanel.body(8.5f), new Color(255, 248, 238));
                }
                ChartPanel.text(graphics2D, pillarArray[n6].text(), n5, n2 + 54, ChartPanel.display(28.0f), INK);
                float f = ChartPanel.width(graphics2D, pillarArray[n6].text(), ChartPanel.display(28.0f));
                ChartPanel.text(graphics2D, pillarArray[n6].elementName(), (float)n5 + f + 8.0f, n2 + 53,
                        ChartPanel.body(bl ? 11.0f : 10.0f), ELEMENT_COLORS[pillarArray[n6].element()]);
                if (n6 >= 3) continue;
                graphics2D.setColor(new Color(223, 209, 187, 120));
                graphics2D.drawLine(n5 + n8 - 18, n2 + 17, n5 + n8 - 18, n2 + 61);
            }
            n6 = 1238;
            n5 = n2 + 9;
            int n9 = 128;
            int n10 = n4 - 18;
            // 旬空：同样重点标出
            graphics2D.setColor(new Color(178, 58, 47, 26));
            graphics2D.fillRoundRect(n6, n5, n9, n10, 10, 10);
            graphics2D.setColor(new Color(178, 58, 47, 170));
            graphics2D.setStroke(new BasicStroke(1.6f));
            graphics2D.drawRoundRect(n6, n5, n9, n10, 10, 10);
            graphics2D.setStroke(new BasicStroke(1.0f));
            ChartPanel.spacedText(graphics2D, "旬空", n6 + 12, n5 + 18, ChartPanel.body(9.5f), CINNABAR, 1.2f);
            ChartPanel.text(graphics2D, this.chart.xunKong, n6 + 12, n5 + 46, ChartPanel.display(24.0f), CINNABAR);
        }

        /** 盘面显示用的编码后缀：「 · 编码 5166c」。 */
        private String codeSuffix() {
            if (this.chart == null) {
                return "";
            }
            String code = LiuYaoCore.chartCode(this.chart) + LiuYaoCore.yongCode(this.yongPos);
            return " · 编码 " + code;
        }

        private void drawColumnHeader(Graphics2D graphics2D, int n, int n2, int n3, boolean bl) {
            ChartPanel.spacedText(graphics2D, "六神", n + 10, n2 + 16, ChartPanel.body(11.5f), FAINT, 1.2f);
            ChartPanel.spacedText(graphics2D, "伏神", n + 54, n2 + 16, ChartPanel.body(11.5f), FAINT, 1.2f);
            ChartPanel.spacedText(graphics2D, "六亲", n + 186, n2 + 16, ChartPanel.body(11.5f), FAINT, 1.2f);
            ChartPanel.spacedText(graphics2D, "纳甲", n + 246, n2 + 16, ChartPanel.body(11.5f), FAINT, 1.2f);
            ChartPanel.spacedText(graphics2D, "爻象", n + 392, n2 + 16, ChartPanel.body(11.5f), FAINT, 1.2f);
            ChartPanel.spacedText(graphics2D, "显示", n + 516, n2 + 16, ChartPanel.body(11.5f), FAINT, 1.2f);
            ChartPanel.spacedText(graphics2D, "世应", n + 576, n2 + 16, ChartPanel.body(11.5f), FAINT, 1.2f);
            if (bl) {
                ChartPanel.spacedText(graphics2D, "变卦", n + 626, n2 + 16, ChartPanel.body(11.5f), FAINT, 1.2f);
                ChartPanel.text(graphics2D, "仅动爻", n + 672, n2 + 16, ChartPanel.body(11.0f), new Color(150, 136, 116, 200));
            }
            graphics2D.setColor(new Color(223, 209, 187, 150));
            graphics2D.fillRect(n, n2 + 24, n3, 1);
        }

        private void drawRows(Graphics2D graphics2D, int n, int n2, int n3, int n4, boolean bl) {
            for (int i = 6; i >= 1; --i) {
                int n5;
                LiuYaoCore.Row row = this.chart.rows.get(i - 1);
                int n6 = n2 + (6 - i) * n4;
                int n7 = n6 + n4 / 2;
                if (row.moving) {
                    graphics2D.setColor(new Color(178, 58, 47, 7));
                    graphics2D.fillRoundRect(n + 2, n6 + 2, n3 - 4, n4 - 4, 8, 8);
                }
                if (i == this.chart.ben.shi || i == this.chart.ben.ying) {
                    graphics2D.setColor(new Color(168, 130, 70, 7));
                    graphics2D.fillRoundRect(n + 2, n6 + 2, n3 - 4, n4 - 4, 8, 8);
                }
                boolean isYong = this.analysis != null && "用神".equals(this.analysis.rows[i - 1].relTag);
                if (isYong) {
                    // 整行淡朱底 + 朱红描边 + 印章，醒目且不压字
                    graphics2D.setColor(new Color(178, 58, 47, 22));
                    graphics2D.fillRoundRect(n + 2, n6 + 2, n3 - 4, n4 - 4, 8, 8);
                    graphics2D.setColor(new Color(178, 58, 47, 175));
                    graphics2D.setStroke(new BasicStroke(1.6f));
                    graphics2D.drawRoundRect(n + 2, n6 + 2, n3 - 4, n4 - 4, 8, 8);
                    graphics2D.setStroke(new BasicStroke(1.0f));
                }
                ChartPanel.text(graphics2D, row.shen, n + 10, n7 + 5, ChartPanel.body(13.5f), SHEN_COLORS[ChartPanel.indexOf(LiuYaoCore.LIUSHEN, row.shen)]);
                if (this.showFu && !row.fuShen.isEmpty()) {
                    LiuYaoCore.FuShen fuShen = row.fuShen.get(0);
                    boolean fuIsYong = this.yongFu && this.yongPos == i;
                    if (fuIsYong) {
                        graphics2D.setColor(new Color(178, 58, 47, 230));
                        graphics2D.fillRoundRect(n + 52, n7 - 12, 18, 18, 5, 5);
                        ChartPanel.textCenter(graphics2D, "伏", (float)n + 61.0f, n7, ChartPanel.body(11.0f), new Color(255, 248, 238));
                    } else {
                        graphics2D.setColor(new Color(139, 122, 98, 22));
                        graphics2D.fillRoundRect(n + 54, n7 - 11, 15, 15, 4, 4);
                        graphics2D.setColor(new Color(139, 122, 98, 150));
                        graphics2D.drawRoundRect(n + 54, n7 - 11, 15, 15, 4, 4);
                        ChartPanel.textCenter(graphics2D, "伏", (float)n + 61.5f, n7, ChartPanel.body(11.0f), MUTED);
                    }
                    ChartPanel.text(graphics2D, fuShen.relation, n + 74, n7 + 4, ChartPanel.body(11.5f),
                            fuIsYong ? CINNABAR : ELEMENT_COLORS[fuShen.element]);
                    ChartPanel.text(graphics2D, fuShen.naJia + fuShen.elementName, n + 110, n7 + 4, ChartPanel.body(10.5f),
                            fuIsYong ? CINNABAR : MUTED);
                    if (fuIsYong) {
                        this.sealBadge(graphics2D, "用", n + 152, n7 - 10, 20, 20, CINNABAR, true);
                    }
                }
                ChartPanel.text(graphics2D, row.relation, n + 186, n7 + 5, ChartPanel.bodyBold(16.0f), ELEMENT_COLORS[row.naJia.element]);
                int n8 = n + 246;
                ChartPanel.text(graphics2D, row.naJia.stem, n8, n7 + 5, ChartPanel.body(15.0f), INK);
                ChartPanel.text(graphics2D, row.naJia.branch, n8 + 17, n7 + 5, ChartPanel.body(15.0f), ELEMENT_COLORS[row.naJia.element]);
                ChartPanel.text(graphics2D, row.naJia.branch.equals("") ? "" : LiuYaoCore.WUXING[row.naJia.element], n8 + 35, n7 + 4, ChartPanel.body(11.0f), ELEMENT_COLORS[row.naJia.element]);
                if (row.moving) {
                    String string = row.yang ? "○" : "×";
                    ChartPanel.textCenter(graphics2D, string, n + 310, n7 + 7, ChartPanel.display(20.0f), CINNABAR);
                }
                ChartPanel.drawYao(graphics2D, n + 423, n7, 170, row.yang, row.moving, false);
                ArrayList<String> object = new ArrayList<String>();
                ArrayList<Color> arrayList = new ArrayList<Color>();
                if (this.showKong && row.kong) {
                    object.add("空");
                    arrayList.add(new Color(124, 114, 99));
                }
                if (this.showDayClash && row.dayClash) {
                    object.add(row.dayClashLabel());
                    arrayList.add(row.dayBroken ? CINNABAR : (row.anDong ? new Color(63, 111, 94) : new Color(154, 107, 47)));
                }
                if (this.showPo && row.monthBroken) {
                    object.add("月破");
                    arrayList.add(CINNABAR);
                }
                if (this.showTomb && (row.tombDay || (this.tombMonthOn && row.tombMonth))) {
                    object.add("入墓");
                    arrayList.add(new Color(138, 106, 50));
                }
                int n9 = (object.size() + 1) / 2;
                int n10 = n7 - n9 * 18 / 2 + 1;
                for (n5 = 0; n5 < object.size(); ++n5) {
                    int n11 = n + 516 + n5 % 2 * 23;
                    int n12 = n10 + n5 / 2 * 18;
                    this.smallBadge(graphics2D, (String)object.get(n5), n11, n12, 22, 16, (Color)arrayList.get(n5), (Color)arrayList.get(n5));
                }
                if (i == this.chart.ben.shi) {
                    this.sealBadge(graphics2D, "世", n + 576, n7 - 11, 28, 22, CINNABAR, true);
                } else if (i == this.chart.ben.ying) {
                    this.sealBadge(graphics2D, "应", n + 576, n7 - 11, 28, 22, GOLD, false);
                }
                if (bl && row.moving) {
                    n5 = n + 626;
                    ChartPanel.text(graphics2D, row.bianRelation, n5, n7 + 5, ChartPanel.bodyBold(12.5f), ELEMENT_COLORS[row.bianNaJia.element]);
                    ChartPanel.text(graphics2D, row.bianNaJia.stem, n5 + 58, n7 + 5, ChartPanel.body(12.0f), new Color(74, 64, 53));
                    ChartPanel.text(graphics2D, row.bianNaJia.branch, n5 + 72, n7 + 5, ChartPanel.body(12.0f), ELEMENT_COLORS[row.bianNaJia.element]);
                    ChartPanel.text(graphics2D, LiuYaoCore.WUXING[row.bianNaJia.element], n5 + 88, n7 + 4, ChartPanel.body(11.0f), ELEMENT_COLORS[row.bianNaJia.element]);
                    ChartPanel.drawYao(graphics2D, n + 827, n7, 130, row.bianYang, false, true);
                    this.badge(graphics2D, "变", n + 902, n7 - 9, 18, 18, new Color(141, 43, 36), new Color(178, 58, 47, 90));
                }
                this.register("row" + i, n, n6, n3, n4);
                if (this.showNotes && this.analysis != null) {
                    float f = n + 40;
                    if (isYong) {
                        this.sealBadge(graphics2D, "用神", n + 40, n6 + 55, 42, 20, CINNABAR, true);
                        f = n + 92;
                    }
                    float f2 = n + (bl ? 502 : n3 - 40);
                    for (LiuYaoAux.Note note : this.analysis.rows[i - 1].line) {
                        if (isYong && "用神".equals(note.text)) {
                            continue;
                        }
                        float f3 = ChartPanel.width(graphics2D, note.text, ChartPanel.body(11.5f));
                        if (f + f3 > f2) {
                            break;
                        }
                        ChartPanel.text(graphics2D, note.text, f, n6 + 70, ChartPanel.body(11.5f), this.noteColor(note.kind));
                        f += f3 + 10.0f;
                    }
                }
                graphics2D.setColor(new Color(223, 209, 187, 95));
                graphics2D.fillRect(n, n6 + n4 - 1, n3, 1);
            }
            if (bl) {
                graphics2D.setColor(new Color(223, 209, 187, 120));
                graphics2D.fillRect(n + 612, n2, 1, 6 * n4);
            }
        }

        private void drawFooter(Graphics2D graphics2D, int n, int n2, int n3) {
            if (!this.toast.isEmpty() && System.currentTimeMillis() < this.toastUntil) {
                ChartPanel.text(graphics2D, this.toast, n, n2 + 30, ChartPanel.body(11.5f), CINNABAR);
            }
        }


        private void drawPicker(Graphics2D graphics2D) {
            graphics2D.setColor(new Color(28, 21, 14, 108));
            graphics2D.fillRect(0, 0, 1440, 960);
            graphics2D.setColor(new Color(60, 42, 24, 40));
            graphics2D.fillRoundRect(340, 206, 760, 490, 20, 20);
            graphics2D.setColor(new Color(255, 253, 248));
            graphics2D.fillRoundRect(340, 200, 760, 490, 20, 20);
            graphics2D.setColor(BORDER);
            graphics2D.setStroke(new BasicStroke(1.0f));
            graphics2D.drawRoundRect(340, 200, 760, 490, 20, 20);
            ChartPanel.text(graphics2D, "调整起卦时间", 392.0f, 246.0f, ChartPanel.display(26.0f), INK);
            ChartPanel.text(graphics2D, "拖动转盘 / 滚轮调整", 392.0f, 267.0f, ChartPanel.body(10.0f), MUTED);
            int n = 1062;
            int n2 = 232;
            graphics2D.setColor(new Color(178, 58, 47, 10));
            graphics2D.fillOval(n - 16, n2 - 16, 32, 32);
            graphics2D.setColor(new Color(178, 58, 47, 70));
            graphics2D.setStroke(new BasicStroke(1.0f));
            graphics2D.drawOval(n - 16, n2 - 16, 32, 32);
            ChartPanel.textCenter(graphics2D, "×", n, n2 + 6, ChartPanel.body(17.0f), MUTED);
            this.registerOverlay("pickerClose", n - 18, n2 - 18, 36, 36);

            String[] stringArray = new String[]{"年", "月", "日", "时", "分"};
            for (int i = 0; i < 5; ++i) {
                int n3 = 392 + i * 134;
                ChartPanel.textCenter(graphics2D, stringArray[i], (float)n3 + 60.0f, 314.0f, ChartPanel.body(10.0f), MUTED);
                this.drawWheelColumn(graphics2D, i, n3);
                this.registerOverlay("wheel" + i, n3 - 6, 320, 132, 240);
            }
            this.pickerButton(graphics2D, "pickerNow", 392, 582, 100, 44, "此刻", false);
            this.pickerButton(graphics2D, "pickerToday", 504, 582, 100, 44, "今天", false);
            this.pickerButton(graphics2D, "pickerCancel", 760, 582, 100, 44, "取消", false);
            this.pickerButton(graphics2D, "pickerOk", 880, 582, 120, 44, "确定", true);
            ChartPanel.text(graphics2D, "确认后重排四柱、旬空与六神", 392.0f, 656.0f, ChartPanel.body(9.0f), FAINT);
            ChartPanel.textRight(graphics2D, "Esc 取消", 1048.0f, 656.0f, ChartPanel.body(9.0f), FAINT);
        }

        private void drawWheelColumn(Graphics2D graphics2D, int n, int n2) {
            int n3 = 324;
            int n4 = 120;
            int n5 = 232;
            boolean bl = ("wheel" + n).equals(this.hovered);
            graphics2D.setColor(bl ? new Color(247, 236, 221, 235) : new Color(250, 245, 234, 190));
            graphics2D.fillRoundRect(n2, n3, n4, n5, 12, 12);
            graphics2D.setColor(bl ? new Color(168, 130, 70, 155) : new Color(216, 199, 176, 120));
            graphics2D.setStroke(new BasicStroke(1.0f));
            graphics2D.drawRoundRect(n2, n3, n4, n5, 12, 12);
            for (int i = -2; i <= 2; ++i) {
                float f;
                String string = this.wheelValue(n, i);
                if (string == null) continue;
                int n6 = 488 + i * 46;
                float f2 = i == 0 ? 1.0f : (Math.abs(i) == 1 ? 0.52f : 0.22f);
                Font font = i == 0 ? ChartPanel.display(n == 0 ? 31.0f : 33.0f).deriveFont(1) : ChartPanel.body(Math.abs(i) == 1 ? 15.0f : 12.0f);
                Color color = i == 0 ? CINNABAR : new Color(INK.getRed(), INK.getGreen(), INK.getBlue(), (int)(255.0f * f2));
                ChartPanel.textCenter(graphics2D, string, (float)n2 + (float)n4 / 2.0f, n6 + 9, font, color);
            }
            Color color = new Color(251, 246, 236);
            graphics2D.setPaint(new GradientPaint(0.0f, n3, new Color(color.getRed(), color.getGreen(), color.getBlue(), 235), 0.0f, n3 + 42, new Color(color.getRed(), color.getGreen(), color.getBlue(), 0)));
            graphics2D.fillRect(n2 + 3, n3 + 3, n4 - 6, 39);
            graphics2D.setPaint(new GradientPaint(0.0f, n3 + n5 - 42, new Color(color.getRed(), color.getGreen(), color.getBlue(), 0), 0.0f, n3 + n5 - 3, new Color(color.getRed(), color.getGreen(), color.getBlue(), 235)));
            graphics2D.fillRect(n2 + 3, n3 + n5 - 42, n4 - 6, 39);
        }

        private void pickerButton(Graphics2D graphics2D, String string, int n, int n2, int n3, int n4, String string2, boolean bl) {
            this.registerOverlay(string, n, n2, n3, n4);
            boolean bl2 = string.equals(this.hovered);
            if (bl) {
                graphics2D.setColor(new Color(141, 43, 36, 30));
                graphics2D.fillRoundRect(n + 1, n2 + 3, n3, n4, 11, 11);
                graphics2D.setPaint(new GradientPaint(n, n2, bl2 ? new Color(201, 85, 70) : new Color(185, 66, 55), n, n2 + n4, CINNABAR_DARK));
                graphics2D.fillRoundRect(n, n2, n3, n4, 11, 11);
                graphics2D.setColor(new Color(255, 246, 236, 50));
                graphics2D.drawRoundRect(n + 1, n2 + 1, n3 - 2, n4 - 2, 10, 10);
                ChartPanel.textCenter(graphics2D, string2, (float)n + (float)n3 / 2.0f, n2 + 28, ChartPanel.display(16.0f), new Color(255, 248, 238));
            } else {
                graphics2D.setColor(bl2 ? new Color(243, 231, 213) : new Color(255, 252, 245, 150));
                graphics2D.fillRoundRect(n, n2, n3, n4, 11, 11);
                graphics2D.setColor(new Color(212, 194, 169));
                graphics2D.setStroke(new BasicStroke(1.0f));
                graphics2D.drawRoundRect(n, n2, n3, n4, 11, 11);
                ChartPanel.textCenter(graphics2D, string2, (float)n + (float)n3 / 2.0f, n2 + 28, ChartPanel.body(12.0f), bl2 ? CINNABAR : INK);
            }
        }

        private void drawMiniHexagram(Graphics2D graphics2D, int n, int n2, int n3, int n4) {
            graphics2D.setColor(new Color(168, 130, 70, 14));
            graphics2D.fillOval(n - 52, n2 - 22, 104, 104);
            graphics2D.setColor(new Color(168, 130, 70, 35));
            graphics2D.setStroke(new BasicStroke(1.0f));
            graphics2D.drawOval(n - 52, n2 - 22, 104, 104);
            for (int i = 6; i >= 1; --i) {
                int n5 = n2 + (6 - i) * n4;
                boolean bl = this.chart.ben.yang(i);
                boolean bl2 = this.chart.rows.get((int)(i - 1)).moving;
                Color color = bl2 ? CINNABAR : new Color(58, 51, 43, 175);
                this.drawSmallYao(graphics2D, n, n5, n3, bl, color);
            }
        }

        private void drawSmallYao(Graphics2D graphics2D, int n, int n2, int n3, boolean bl, Color color) {
            int n4 = 5;
            graphics2D.setColor(color);
            if (bl) {
                graphics2D.fillRoundRect(n - n3 / 2, n2 - n4 / 2, n3, n4, n4, n4);
            } else {
                int n5 = 16;
                int n6 = (n3 - n5) / 2;
                graphics2D.fillRoundRect(n - n3 / 2, n2 - n4 / 2, n6, n4, n4, n4);
                graphics2D.fillRoundRect(n + n5 / 2, n2 - n4 / 2, n3 - n6 - n5, n4, n4, n4);
            }
        }

        private static void drawYao(Graphics2D graphics2D, int n, int n2, int n3, boolean bl, boolean bl2, boolean bl3) {
            int n4 = 10;
            Color color = bl2 ? CINNABAR : (bl3 ? new Color(141, 90, 74) : new Color(42, 37, 31));
            if (bl2) {
                graphics2D.setColor(new Color(178, 58, 47, 22));
                graphics2D.fillRoundRect(n - n3 / 2 - 5, n2 - n4 / 2 - 5, n3 + 10, n4 + 10, 12, 12);
            }
            graphics2D.setColor(new Color(0, 0, 0, 18));
            graphics2D.fillRoundRect(n - n3 / 2, n2 - n4 / 2 + 2, n3, n4, n4, n4);
            graphics2D.setColor(color);
            if (bl) {
                graphics2D.fillRoundRect(n - n3 / 2, n2 - n4 / 2, n3, n4, n4, n4);
            } else {
                int n5 = 24;
                int n6 = (n3 - n5) / 2;
                graphics2D.fillRoundRect(n - n3 / 2, n2 - n4 / 2, n6, n4, n4, n4);
                graphics2D.fillRoundRect(n + n5 / 2, n2 - n4 / 2, n3 - n6 - n5, n4, n4, n4);
            }
            if (bl2) {
                graphics2D.setColor(new Color(255, 250, 242, 130));
                graphics2D.fillRoundRect(n - n3 / 2 + 3, n2 - n4 / 2 + 2, n3 - 6, 2, 2, 2);
            }
        }

        private static void card(Graphics2D graphics2D, int n, int n2, int n3, int n4) {
            graphics2D.setColor(new Color(80, 55, 25, 12));
            graphics2D.fillRoundRect(n, n2 + 3, n3, n4, 18, 18);
            graphics2D.setColor(CARD);
            graphics2D.fillRoundRect(n, n2, n3, n4, 18, 18);
            graphics2D.setColor(BORDER);
            graphics2D.setStroke(new BasicStroke(1.0f));
            graphics2D.drawRoundRect(n, n2, n3, n4, 18, 18);
        }

        private void sectionLabel(Graphics2D graphics2D, String string, int n, int n2) {
            graphics2D.setColor(CINNABAR);
            graphics2D.fillRect(n, n2 - 9, 3, 11);
            ChartPanel.spacedText(graphics2D, string, n + 9, n2, ChartPanel.body(10.0f), MUTED, 1.5f);
        }

        private void primaryButton(Graphics2D graphics2D, String string, int n, int n2, int n3, int n4) {
            this.register(string, n, n2, n3, n4);
            boolean bl = string.equals(this.hovered);
            graphics2D.setColor(new Color(141, 43, 36, 35));
            graphics2D.fillRoundRect(n + 1, n2 + 4, n3, n4, 14, 14);
            Color color = bl ? new Color(201, 85, 70) : new Color(185, 66, 55);
            graphics2D.setPaint(new GradientPaint(n, n2, color, n, n2 + n4, CINNABAR_DARK));
            graphics2D.fillRoundRect(n, n2, n3, n4, 14, 14);
            graphics2D.setColor(new Color(255, 246, 236, 45));
            graphics2D.setStroke(new BasicStroke(1.0f));
            graphics2D.drawRoundRect(n + 1, n2 + 1, n3 - 2, n4 - 2, 13, 13);
            ChartPanel.textCenter(graphics2D, "摇  卦", (float)n + (float)n3 / 2.0f, n2 + n4 / 2 - 2, ChartPanel.display(24.0f), new Color(255, 248, 238));
            ChartPanel.textCenter(graphics2D, "三枚铜钱 · 六次成卦", (float)n + (float)n3 / 2.0f, n2 + n4 / 2 + 16, ChartPanel.body(11.0f), new Color(255, 244, 232, 175));
        }

        private void ghostButton(Graphics2D graphics2D, String string, int n, int n2, int n3, int n4, String string2) {
            this.register(string, n, n2, n3, n4);
            boolean bl = string.equals(this.hovered);
            graphics2D.setColor(bl ? new Color(243, 231, 213) : new Color(255, 252, 245, 130));
            graphics2D.fillRoundRect(n, n2, n3, n4, 10, 10);
            graphics2D.setColor(new Color(212, 194, 169));
            graphics2D.setStroke(new BasicStroke(1.0f));
            graphics2D.drawRoundRect(n, n2, n3, n4, 10, 10);
            ChartPanel.textCenter(graphics2D, string2, (float)n + (float)n3 / 2.0f, n2 + 24, ChartPanel.body(12.0f), bl ? CINNABAR : INK);
        }

        private void smallButton(Graphics2D graphics2D, String string, int n, int n2, int n3, int n4, String string2) {
            this.register(string, n, n2, n3, n4);
            boolean bl = string.equals(this.hovered);
            graphics2D.setColor(bl ? new Color(178, 58, 47, 14) : new Color(255, 252, 245, 80));
            graphics2D.fillRoundRect(n, n2, n3, n4, 9, 9);
            graphics2D.setColor(bl ? new Color(178, 58, 47, 100) : new Color(212, 194, 169));
            graphics2D.drawRoundRect(n, n2, n3, n4, 9, 9);
            ChartPanel.textCenter(graphics2D, string2, (float)n + (float)n3 / 2.0f, n2 + 18, ChartPanel.body(10.0f), bl ? CINNABAR : MUTED);
        }

        private void toggle(Graphics2D graphics2D, String string, int n, int n2, int n3, String string2, boolean bl) {
            int n4 = 30;
            this.register(string, n, n2, n3, n4);
            boolean bl2 = string.equals(this.hovered);
            if (bl2) {
                graphics2D.setColor(new Color(168, 130, 70, 10));
                graphics2D.fillRoundRect(n, n2, n3, n4, 8, 8);
            }
            int n5 = n + 10;
            int n6 = n2 + 6;
            if (bl) {
                graphics2D.setColor(CINNABAR);
                graphics2D.fillRoundRect(n5, n6, 18, 18, 5, 5);
                graphics2D.setColor(new Color(255, 248, 238));
                graphics2D.setStroke(new BasicStroke(2.0f, 1, 1));
                graphics2D.drawLine(n5 + 4, n6 + 9, n5 + 8, n6 + 13);
                graphics2D.drawLine(n5 + 8, n6 + 13, n5 + 14, n6 + 5);
            } else {
                graphics2D.setColor(new Color(255, 252, 245));
                graphics2D.fillRoundRect(n5, n6, 18, 18, 5, 5);
                graphics2D.setColor(new Color(201, 184, 161));
                graphics2D.setStroke(new BasicStroke(1.0f));
                graphics2D.drawRoundRect(n5, n6, 18, 18, 5, 5);
            }
            ChartPanel.text(graphics2D, string2, n + 38, n2 + 20, ChartPanel.body(12.0f), bl ? INK : MUTED);
        }

        private void chip(Graphics2D graphics2D, String string, int n, int n2, int n3, int n4, Color color, Color color2) {
            graphics2D.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 12));
            graphics2D.fillRoundRect(n, n2, n3, n4, 7, 7);
            graphics2D.setColor(color2);
            graphics2D.setStroke(new BasicStroke(1.0f));
            graphics2D.drawRoundRect(n, n2, n3, n4, 7, 7);
            ChartPanel.textCenter(graphics2D, string, (float)n + (float)n3 / 2.0f, n2 + 14, ChartPanel.body(11.0f), color);
        }

        private void badge(Graphics2D graphics2D, String string, int n, int n2, int n3, int n4, Color color, Color color2) {
            graphics2D.setColor(new Color(255, 252, 245, 190));
            graphics2D.fillRoundRect(n, n2, n3, n4, 5, 5);
            graphics2D.setColor(color2);
            graphics2D.setStroke(new BasicStroke(1.0f));
            graphics2D.drawRoundRect(n, n2, n3, n4, 5, 5);
            ChartPanel.textCenter(graphics2D, string, (float)n + (float)n3 / 2.0f, n2 + 13, ChartPanel.body(8.5f), color);
        }

        private void smallBadge(Graphics2D graphics2D, String string, int n, int n2, int n3, int n4, Color color, Color color2) {
            graphics2D.setColor(new Color(255, 252, 245, 205));
            graphics2D.fillRoundRect(n, n2, n3, n4, 5, 5);
            graphics2D.setColor(new Color(color2.getRed(), color2.getGreen(), color2.getBlue(), 120));
            graphics2D.setStroke(new BasicStroke(1.0f));
            graphics2D.drawRoundRect(n, n2, n3, n4, 5, 5);
            ChartPanel.textCenter(graphics2D, string, (float)n + (float)n3 / 2.0f, n2 + 12, ChartPanel.body(8.5f), color);
        }

        private void sealBadge(Graphics2D graphics2D, String string, int n, int n2, int n3, int n4, Color color, boolean bl) {
            if (bl) {
                graphics2D.setColor(color);
                graphics2D.fillRoundRect(n, n2, n3, n4, 6, 6);
                graphics2D.setColor(new Color(255, 248, 238, 70));
                graphics2D.drawRoundRect(n + 2, n2 + 2, n3 - 4, n4 - 4, 4, 4);
                ChartPanel.textCenter(graphics2D, string, (float)n + (float)n3 / 2.0f, n2 + 16, ChartPanel.display(13.0f), new Color(255, 248, 238));
            } else {
                graphics2D.setColor(new Color(255, 252, 245, 160));
                graphics2D.fillRoundRect(n, n2, n3, n4, 6, 6);
                graphics2D.setColor(color);
                graphics2D.setStroke(new BasicStroke(1.0f));
                graphics2D.drawRoundRect(n, n2, n3, n4, 6, 6);
                ChartPanel.textCenter(graphics2D, string, (float)n + (float)n3 / 2.0f, n2 + 16, ChartPanel.display(13.0f), color);
            }
        }

        private void drawPalaceMeta(Graphics2D graphics2D, LiuYaoCore.Hexagram hexagram, String string, float f, float f2, Font font) {
            String string2 = hexagram.palaceName() + "宫 · ";
            ChartPanel.text(graphics2D, string2, f, f2, font, MUTED);
            float f3 = f + ChartPanel.width(graphics2D, string2, font);
            String string3 = hexagram.palaceElementName();
            ChartPanel.text(graphics2D, string3, f3, f2, font, ELEMENT_COLORS[hexagram.element]);
            float f4 = f3 + ChartPanel.width(graphics2D, string3, font);
            ChartPanel.text(graphics2D, string, f4, f2, font, MUTED);
        }

        private static void text(Graphics2D graphics2D, String string, float f, float f2, Font font, Color color) {
            graphics2D.setFont(font);
            graphics2D.setColor(color);
            graphics2D.drawString(string, f, f2);
        }

        private static void textCenter(Graphics2D graphics2D, String string, float f, float f2, Font font, Color color) {
            graphics2D.setFont(font);
            graphics2D.setColor(color);
            float f3 = graphics2D.getFontMetrics().stringWidth(string);
            graphics2D.drawString(string, f - f3 / 2.0f, f2);
        }

        private static void textRight(Graphics2D graphics2D, String string, float f, float f2, Font font, Color color) {
            graphics2D.setFont(font);
            graphics2D.setColor(color);
            float f3 = graphics2D.getFontMetrics().stringWidth(string);
            graphics2D.drawString(string, f - f3, f2);
        }

        private static void spacedText(Graphics2D graphics2D, String string, float f, float f2, Font font, Color color, float f3) {
            graphics2D.setFont(font);
            graphics2D.setColor(color);
            FontMetrics fontMetrics = graphics2D.getFontMetrics();
            for (int i = 0; i < string.length(); ++i) {
                char c = string.charAt(i);
                graphics2D.drawString(String.valueOf(c), f, f2);
                f += (float)fontMetrics.charWidth(c) + f3;
            }
        }

        private static float width(Graphics2D graphics2D, String string, Font font) {
            graphics2D.setFont(font);
            return graphics2D.getFontMetrics().stringWidth(string);
        }

        private static String positionName(int n) {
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

        private static int indexOf(String[] stringArray, String string) {
            for (int i = 0; i < stringArray.length; ++i) {
                if (!stringArray[i].equals(string)) continue;
                return i;
            }
            return 0;
        }

        static {
            HashSet<String> hashSet = new HashSet<String>(Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
            BODY_FAMILY = ChartPanel.pick(hashSet, "Microsoft YaHei UI", "微软雅黑", "Noto Sans SC", "Microsoft YaHei", "SimSun", "SansSerif");
            DISPLAY_FAMILY = ChartPanel.pick(hashSet, "楷体", "KaiTi", "STKaiti", "Source Han Serif SC Heavy", "宋体", "SimSun", "Serif");
        }

        static final class ManualDialog
        extends JDialog {
            private static final long serialVersionUID = 1L;
            private final ManualPanel panel;
            private int[] result;

            ManualDialog(Window window, int[] nArray) {
                super(window, Dialog.ModalityType.APPLICATION_MODAL);
                this.setUndecorated(true);
                this.setBackground(PAPER);
                this.setDefaultCloseOperation(0);
                this.panel = new ManualPanel(this, nArray);
                this.setContentPane(this.panel);
                this.setSize(760, 600);
                this.setResizable(false);
                this.setLocationRelativeTo(window);
                ManualDialog.this.addWindowListener(new WindowAdapter(){

                    @Override
                    public void windowOpened(WindowEvent windowEvent) {
                        panel.requestFocusInWindow();
                    }

                    @Override
                    public void windowClosing(WindowEvent windowEvent) {
                        ManualDialog.this.finish(null);
                    }
                });
                this.getRootPane().registerKeyboardAction(actionEvent -> this.finish(null), KeyStroke.getKeyStroke("ESCAPE"), 2);
                this.getRootPane().registerKeyboardAction(actionEvent -> this.finish(this.panel.values), KeyStroke.getKeyStroke("ENTER"), 2);
            }

            int[] showDialog() {
                this.setVisible(true);
                return this.result;
            }

            void finish(int[] nArray) {
                this.result = nArray == null ? null : (int[])nArray.clone();
                this.dispose();
            }
        }

        static final class ManualPanel
        extends JPanel {
            private static final long serialVersionUID = 1L;
            private final ManualDialog dialog;
            final int[] values;
            private final Map<String, Rectangle> spots = new LinkedHashMap<String, Rectangle>();
            private String hovered;
            private Point dragOrigin;
            private Point windowOrigin;
            private int pressX;
            private int pressY;

            ManualPanel(final ManualDialog manualDialog, int[] nArray) {
                this.dialog = manualDialog;
                this.values = (int[])nArray.clone();
                this.setOpaque(true);
                this.setBackground(PAPER);
                this.setFocusable(true);
                ManualPanel.this.addMouseListener(new MouseAdapter(){

                    @Override
                    public void mouseClicked(MouseEvent mouseEvent) {
                        if (!SwingUtilities.isLeftMouseButton(mouseEvent)) {
                            return;
                        }
                        if (Math.abs(mouseEvent.getX() - pressX) > 4 || Math.abs(mouseEvent.getY() - pressY) > 4) {
                            return;
                        }
                        String string = ManualPanel.this.hit(mouseEvent.getPoint());
                        if (string == null) {
                            return;
                        }
                        if (string.startsWith("m:")) {
                            int n;
                            String[] stringArray = string.split(":");
                            int n2 = Integer.parseInt(stringArray[1]);
                            values[n2 - 1] = n = Integer.parseInt(stringArray[2]);
                            ManualPanel.this.repaint();
                        } else if ("manualOk".equals(string)) {
                            manualDialog.finish(values);
                        } else if ("manualCancel".equals(string) || "manualClose".equals(string)) {
                            manualDialog.finish(null);
                        }
                    }

                    @Override
                    public void mousePressed(MouseEvent mouseEvent) {
                        pressX = mouseEvent.getX();
                        pressY = mouseEvent.getY();
                        if (mouseEvent.getY() < 100) {
                            dragOrigin = mouseEvent.getPoint();
                            windowOrigin = manualDialog.getLocation();
                        }
                    }

                    @Override
                    public void mouseReleased(MouseEvent mouseEvent) {
                        dragOrigin = null;
                    }

                    @Override
                    public void mouseExited(MouseEvent mouseEvent) {
                        hovered = null;
                        ManualPanel.this.setCursor(Cursor.getDefaultCursor());
                        ManualPanel.this.repaint();
                    }
                });
                ManualPanel.this.addMouseMotionListener(new MouseAdapter(){

                    @Override
                    public void mouseMoved(MouseEvent mouseEvent) {
                        String string = hovered;
                        hovered = ManualPanel.this.hit(mouseEvent.getPoint());
                        ManualPanel.this.setCursor(hovered == null ? Cursor.getDefaultCursor() : Cursor.getPredefinedCursor(12));
                        if (!Objects.equals(string, hovered)) {
                            ManualPanel.this.repaint();
                        }
                    }

                    @Override
                    public void mouseDragged(MouseEvent mouseEvent) {
                        if (dragOrigin == null) {
                            return;
                        }
                        manualDialog.setLocation(windowOrigin.x + mouseEvent.getX() - dragOrigin.x, windowOrigin.y + mouseEvent.getY() - dragOrigin.y);
                    }
                });
            }

            private String hit(Point point) {
                for (Map.Entry<String, Rectangle> entry : this.spots.entrySet()) {
                    if (!entry.getValue().contains(point)) continue;
                    return entry.getKey();
                }
                return null;
            }

            @Override
            protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                Graphics2D graphics2D = (Graphics2D)graphics.create();
                graphics2D.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                graphics2D.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                graphics2D.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                this.spots.clear();
                this.drawBackground(graphics2D);
                this.drawHeader(graphics2D);
                this.drawRows(graphics2D);
                this.drawFooter(graphics2D);
                graphics2D.dispose();
            }

            private void drawBackground(Graphics2D graphics2D) {
                GradientPaint gradientPaint = new GradientPaint(0.0f, 0.0f, new Color(251, 247, 238), 760.0f, 600.0f, new Color(235, 223, 203));
                graphics2D.setPaint(gradientPaint);
                graphics2D.fillRect(0, 0, 760, 600);
                Random random = new Random(1120L);
                for (int i = 0; i < 380; ++i) {
                    int n = random.nextInt(760);
                    int n2 = random.nextInt(600);
                    graphics2D.setColor(new Color(90, 70, 40, 4 + random.nextInt(9)));
                    graphics2D.fillRect(n, n2, 1, 1);
                }
                graphics2D.setColor(new Color(60, 42, 24, 34));
                graphics2D.fillRoundRect(14, 16, 732, 572, 20, 20);
                graphics2D.setColor(new Color(255, 253, 248));
                graphics2D.fillRoundRect(12, 12, 736, 576, 20, 20);
                graphics2D.setColor(BORDER);
                graphics2D.setStroke(new BasicStroke(1.0f));
                graphics2D.drawRoundRect(12, 12, 736, 576, 20, 20);
            }

            private void drawHeader(Graphics2D graphics2D) {
                graphics2D.setColor(CINNABAR);
                graphics2D.fillRect(32, 37, 3, 30);
                ChartPanel.text(graphics2D, "手动排卦", 48.0f, 58.0f, ChartPanel.display(26.0f), INK);
                ChartPanel.text(graphics2D, "自上而下 · 逐爻点选 · 老变少不变", 48.0f, 80.0f, ChartPanel.body(10.0f), MUTED);
                int n = 700;
                int n2 = 42;
                graphics2D.setColor(new Color(178, 58, 47, 10));
                graphics2D.fillOval(n - 16, n2 - 16, 32, 32);
                graphics2D.setColor(new Color(178, 58, 47, 70));
                graphics2D.setStroke(new BasicStroke(1.0f));
                graphics2D.drawOval(n - 16, n2 - 16, 32, 32);
                ChartPanel.textCenter(graphics2D, "×", n, n2 + 6, ChartPanel.body(17.0f), MUTED);
                this.spots.put("manualClose", new Rectangle(n - 18, n2 - 18, 36, 36));
                graphics2D.setColor(new Color(223, 209, 187, 150));
                graphics2D.fillRect(36, 100, 688, 1);
            }

            private void drawRows(Graphics2D graphics2D) {
                String[] stringArray = new String[]{"上爻", "五爻", "四爻", "三爻", "二爻", "初爻"};
                int[] nArray = new int[]{6, 7, 8, 9};
                String[] stringArray2 = new String[]{"老阴 6", "少阳 7", "少阴 8", "老阳 9"};
                int n = 112;
                int n2 = 64;
                for (int i = 0; i < 6; ++i) {
                    int n3 = 6 - i;
                    int n4 = n + i * n2;
                    int n5 = n4 + n2 / 2;
                    int n6 = this.values[n3 - 1];
                    boolean bl = n6 == 7 || n6 == 9;
                    boolean bl2 = n6 == 6 || n6 == 9;
                    ChartPanel.text(graphics2D, stringArray[i], 48.0f, n5 + 5, ChartPanel.bodyBold(13.0f), MUTED);
                    ChartPanel.drawYao(graphics2D, 200, n5, 130, bl, bl2, false);
                    if (bl2) {
                        ChartPanel.textCenter(graphics2D, bl ? "○" : "×", 278.0f, n5 + 7, ChartPanel.display(18.0f), CINNABAR);
                    }
                    for (int j = 0; j < 4; ++j) {
                        int n7 = nArray[j];
                        int n8 = 310 + j * 100;
                        int n9 = n4 + 12;
                        this.choice(graphics2D, n3, n7, stringArray2[j], n8, n9, 92, 38);
                    }
                    graphics2D.setColor(new Color(223, 209, 187, 95));
                    graphics2D.fillRect(36, n4 + n2 - 1, 688, 1);
                }
            }

            private void choice(Graphics2D graphics2D, int n, int n2, String string, int n3, int n4, int n5, int n6) {
                String string2 = "m:" + n + ":" + n2;
                this.spots.put(string2, new Rectangle(n3, n4, n5, n6));
                boolean bl = this.values[n - 1] == n2;
                boolean bl2 = string2.equals(this.hovered);
                if (bl) {
                    boolean bl3 = n2 == 6 || n2 == 9;
                    Color color = bl3 ? CINNABAR : new Color(138, 116, 74);
                    Color color2 = bl3 ? CINNABAR_DARK : new Color(110, 91, 56);
                    graphics2D.setPaint(new GradientPaint(n3, n4, color, n3, n4 + n6, color2));
                    graphics2D.fillRoundRect(n3, n4, n5, n6, 9, 9);
                    graphics2D.setColor(new Color(255, 246, 236, 55));
                    graphics2D.drawRoundRect(n3 + 1, n4 + 1, n5 - 2, n6 - 2, 8, 8);
                    ChartPanel.textCenter(graphics2D, string, (float)n3 + (float)n5 / 2.0f, n4 + 24, ChartPanel.bodyBold(10.0f), new Color(255, 248, 238));
                } else {
                    graphics2D.setColor(bl2 ? new Color(243, 231, 213) : new Color(250, 245, 234));
                    graphics2D.fillRoundRect(n3, n4, n5, n6, 9, 9);
                    graphics2D.setColor(bl2 ? new Color(178, 58, 47, 100) : new Color(216, 199, 176));
                    graphics2D.drawRoundRect(n3, n4, n5, n6, 9, 9);
                    ChartPanel.textCenter(graphics2D, string, (float)n3 + (float)n5 / 2.0f, n4 + 24, ChartPanel.body(11.0f), bl2 ? CINNABAR : MUTED);
                }
            }

            private void drawFooter(Graphics2D graphics2D) {
                graphics2D.setColor(new Color(223, 209, 187, 150));
                graphics2D.fillRect(36, 504, 688, 1);
                ChartPanel.text(graphics2D, "6/9 为动爻 · 选好后按「按此排卦」", 48.0f, 526.0f, ChartPanel.body(9.0f), FAINT);
                this.button(graphics2D, "manualCancel", 500, 536, 100, 42, "取消", false);
                this.button(graphics2D, "manualOk", 612, 536, 124, 42, "按此排卦", true);
            }

            private void button(Graphics2D graphics2D, String string, int n, int n2, int n3, int n4, String string2, boolean bl) {
                this.spots.put(string, new Rectangle(n, n2, n3, n4));
                boolean bl2 = string.equals(this.hovered);
                if (bl) {
                    graphics2D.setColor(new Color(141, 43, 36, 30));
                    graphics2D.fillRoundRect(n + 1, n2 + 3, n3, n4, 11, 11);
                    graphics2D.setPaint(new GradientPaint(n, n2, bl2 ? new Color(201, 85, 70) : new Color(185, 66, 55), n, n2 + n4, CINNABAR_DARK));
                    graphics2D.fillRoundRect(n, n2, n3, n4, 11, 11);
                    graphics2D.setColor(new Color(255, 246, 236, 50));
                    graphics2D.drawRoundRect(n + 1, n2 + 1, n3 - 2, n4 - 2, 10, 10);
                    ChartPanel.textCenter(graphics2D, string2, (float)n + (float)n3 / 2.0f, n2 + 27, ChartPanel.display(15.0f), new Color(255, 248, 238));
                } else {
                    graphics2D.setColor(bl2 ? new Color(243, 231, 213) : new Color(255, 252, 245, 160));
                    graphics2D.fillRoundRect(n, n2, n3, n4, 11, 11);
                    graphics2D.setColor(new Color(212, 194, 169));
                    graphics2D.setStroke(new BasicStroke(1.0f));
                    graphics2D.drawRoundRect(n, n2, n3, n4, 11, 11);
                    ChartPanel.textCenter(graphics2D, string2, (float)n + (float)n3 / 2.0f, n2 + 27, ChartPanel.body(12.0f), bl2 ? CINNABAR : INK);
                }
            }
        }
    }
}

