import com.sun.net.httpserver.HttpExchange;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 网页版六爻排盘：静态页面 + 排盘/导出/AI/导入接口。
 * 复用桌面版 LiuYaoCore / LiuYaoAux / LiuYaoText / LiuYaoHistory / LiuYaoSheets。
 */
final class LiuYaoWeb {
    private LiuYaoWeb() {
    }

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    static boolean isApi(String path) {
        return "/api/chart".equals(path) || "/api/resolve-code".equals(path) || "/api/hexagrams".equals(path)
                || "/api/export".equals(path) || "/api/ai".equals(path) || "/api/import".equals(path)
                || "/api/xlsx-export".equals(path);
    }

    // ------------------------------------------------------------ 静态页面
    static void staticFile(HttpExchange ex, String path) {
        String res;
        String type;
        if ("/".equals(path) || "/index.html".equals(path)) {
            res = "/web/index.html";
            type = "text/html; charset=UTF-8";
        } else if ("/app.js".equals(path)) {
            res = "/web/app.js";
            type = "application/javascript; charset=UTF-8";
        } else if ("/style.css".equals(path)) {
            res = "/web/style.css";
            type = "text/css; charset=UTF-8";
        } else {
            LiuYaoServer.out(ex, 404, "text/plain; charset=UTF-8", "Not Found");
            return;
        }
        try (InputStream in = LiuYaoWeb.class.getResourceAsStream(res)) {
            if (in == null) {
                LiuYaoServer.out(ex, 404, "text/plain; charset=UTF-8", "Not Found");
                return;
            }
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                bos.write(buf, 0, n);
            }
            byte[] data = bos.toByteArray();
            ex.getResponseHeaders().set("Content-Type", type);
            ex.getResponseHeaders().set("Cache-Control", "no-cache");
            ex.sendResponseHeaders(200, data.length);
            ex.getResponseBody().write(data);
            ex.close();
        } catch (Exception e) {
            LiuYaoServer.out(ex, 500, "text/plain; charset=UTF-8", "error: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------ API 分发
    static void handleApi(HttpExchange ex, String path, String method, String body) {
        try {
            if ("/api/chart".equals(path)) {
                chart(ex, body);
            } else if ("/api/resolve-code".equals(path)) {
                resolveCode(ex, body);
            } else if ("/api/hexagrams".equals(path)) {
                hexagrams(ex);
            } else if ("/api/export".equals(path)) {
                exportChart(ex, body);
            } else if ("/api/ai".equals(path)) {
                ai(ex, body);
            } else if ("/api/import".equals(path)) {
                importData(ex, body);
            } else if ("/api/xlsx-export".equals(path)) {
                xlsxExport(ex, body);
            } else {
                LiuYaoServer.out(ex, 200, "application/json; charset=UTF-8", "{\"ok\":false,\"error\":\"未知接口\"}");
            }
        } catch (Exception e) {
            String msg = js("服务器错误: " + e.getMessage());
            LiuYaoServer.out(ex, 200, "application/json; charset=UTF-8", "{\"ok\":false,\"error\":" + msg + "}");
        }
    }

    // ------------------------------------------------------------ 起卦上下文
    static final class Ctx {
        LocalDateTime time;
        int[] values;
        int yongPos;
        String question = "";
        String name = "";
        String gender = "";
        String comment = "";
        LiuYaoCore.Chart chart;
        LiuYaoAux.Analysis analysis;
    }

    static Ctx buildCtx(Map<String, String> req) {
        Ctx c = new Ctx();
        c.time = parseTime(req.get("time"));
        c.values = parseValues(req.get("values"));
        c.yongPos = Math.max(0, Math.min(6, parseInt(req.get("yongPos"), 0)));
        c.question = nz(req.get("question"));
        c.name = nz(req.get("name"));
        c.gender = nz(req.get("gender"));
        c.comment = nz(req.get("comment"));
        LiuYaoAux.showRiYueHai = flag(req, "riYueHai", false);
        LiuYaoAux.showFuFanYin = flag(req, "fuFanYin", true);
        LiuYaoAux.tombMonthOn = flag(req, "tombMonth", true);
        LiuYaoAux.showSanHe = flag(req, "sanHe", true);
        c.chart = LiuYaoCore.chart(c.time, c.values);
        c.analysis = new LiuYaoAux.Analysis(c.chart, c.yongPos, false);
        return c;
    }

    static String chart(HttpExchange ex, String body) {
        Map<String, String> req = LiuYaoServer.parseFlatJson(body);
        Ctx c = buildCtx(req);
        String json = chartJson(c);
        LiuYaoServer.out(ex, 200, "application/json; charset=UTF-8", json);
        return json;
    }

    static void resolveCode(HttpExchange ex, String body) {
        Map<String, String> req = LiuYaoServer.parseFlatJson(body);
        int[] v = LiuYaoCore.valuesOfChartCode(req.get("code"));
        if (v == null) {
            LiuYaoServer.out(ex, 200, "application/json; charset=UTF-8", "{\"ok\":false,\"error\":\"编码不正确，应为 4 位数字，可加 1 位用神码 a-f\"}");
            return;
        }
        StringBuilder sb = new StringBuilder("{\"ok\":true,\"values\":[");
        for (int i = 0; i < 6; i++) {
            if (i > 0) sb.append(',');
            sb.append(v[i]);
        }
        sb.append("],\"yongPos\":").append(v[6]).append("}");
        LiuYaoServer.out(ex, 200, "application/json; charset=UTF-8", sb.toString());
    }

    static void hexagrams(HttpExchange ex) {
        StringBuilder sb = new StringBuilder("{\"ok\":true,\"items\":[");
        boolean first = true;
        for (int bits = 0; bits < 64; bits++) {
            int upper = bits >> 3 & 7;
            int lower = bits & 7;
            String name = LiuYaoCore.NAME_BY_BITS[upper][lower];
            if (name == null) continue;
            if (!first) sb.append(',');
            first = false;
            sb.append("{\"bits\":").append(bits).append(",\"name\":").append(js(name)).append('}');
        }
        sb.append("]}");
        LiuYaoServer.out(ex, 200, "application/json; charset=UTF-8", sb.toString());
    }

    // ------------------------------------------------------------ 盘面 JSON
    static String chartJson(Ctx c) {
        LiuYaoCore.Chart chart = c.chart;
        LiuYaoAux.Analysis an = c.analysis;
        StringBuilder sb = new StringBuilder("{");
        sb.append("\"ok\":true,");
        sb.append("\"time\":").append(js(chart.time.format(FMT))).append(',');
        sb.append("\"weekday\":").append(js(LiuYaoCore.weekday(chart.time))).append(',');
        sb.append("\"code4\":").append(js(LiuYaoCore.chartCode(chart))).append(',');
        sb.append("\"yongCode\":").append(js(LiuYaoCore.yongCode(c.yongPos))).append(',');
        sb.append("\"yongPos\":").append(c.yongPos).append(',');
        sb.append("\"xunKong\":").append(js(chart.xunKong)).append(',');
        sb.append("\"hasMoving\":").append(chart.hasMoving).append(',');
        sb.append("\"movingText\":").append(js(chart.movingText())).append(',');
        sb.append("\"pillars\":{");
        sb.append("\"year\":").append(pillarJson(chart.pillars.year)).append(',');
        sb.append("\"month\":").append(pillarJson(chart.pillars.month)).append(',');
        sb.append("\"day\":").append(pillarJson(chart.pillars.day)).append(',');
        sb.append("\"hour\":").append(pillarJson(chart.pillars.hour)).append("},");
        sb.append("\"ben\":").append(hexJson(chart.ben)).append(',');
        sb.append("\"bian\":").append(hexJson(chart.bian)).append(',');
        sb.append("\"guaTi\":").append(js(an.guaTi)).append(',');
        sb.append("\"shiYing\":").append(js(an.shiYing)).append(',');
        sb.append("\"yongText\":").append(js(an.yongText)).append(',');
        sb.append("\"yongDetail\":").append(js(an.yongDetail)).append(',');
        sb.append("\"chartNotes\":").append(strList(an.chartNotes)).append(',');
        sb.append("\"rows\":[");
        for (int i = 0; i < 6; i++) {
            if (i > 0) sb.append(',');
            LiuYaoCore.Row r = chart.rows.get(i);
            LiuYaoAux.RowNote rn = an.rows[i];
            sb.append('{');
            sb.append("\"pos\":").append(r.position).append(',');
            sb.append("\"shen\":").append(js(r.shen)).append(',');
            sb.append("\"rel\":").append(js(r.relation)).append(',');
            sb.append("\"naJia\":").append(js(r.naJia.text())).append(',');
            sb.append("\"el\":").append(js(LiuYaoCore.WUXING[r.naJia.element])).append(',');
            sb.append("\"branch\":").append(r.naJia.branchIndex).append(',');
            sb.append("\"yang\":").append(r.yang).append(',');
            sb.append("\"moving\":").append(r.moving).append(',');
            sb.append("\"kong\":").append(r.kong).append(',');
            sb.append("\"monthBroken\":").append(r.monthBroken).append(',');
            sb.append("\"dayClash\":").append(r.dayClash).append(',');
            sb.append("\"dayBroken\":").append(r.dayBroken).append(',');
            sb.append("\"anDong\":").append(r.anDong).append(',');
            sb.append("\"tombDay\":").append(r.tombDay).append(',');
            sb.append("\"tombMonth\":").append(r.tombMonth).append(',');
            sb.append("\"bRel\":").append(js(r.bianRelation)).append(',');
            sb.append("\"bNaJia\":").append(js(r.bianNaJia.text())).append(',');
            sb.append("\"bEl\":").append(js(LiuYaoCore.WUXING[r.bianNaJia.element])).append(',');
            sb.append("\"bYang\":").append(r.bianYang).append(',');
            sb.append("\"relTag\":").append(js(rn.relTag)).append(',');
            sb.append("\"wangShuai\":").append(js(rn.wangShuai)).append(',');
            sb.append("\"fu\":[");
            for (int k = 0; k < r.fuShen.size(); k++) {
                if (k > 0) sb.append(',');
                LiuYaoCore.FuShen f = r.fuShen.get(k);
                sb.append("{\"rel\":").append(js(f.relation)).append(",\"naJia\":").append(js(f.naJia))
                        .append(",\"el\":").append(js(f.elementName)).append(",\"pos\":").append(f.position).append('}');
            }
            sb.append("],\"line\":[");
            for (int k = 0; k < rn.line.size(); k++) {
                if (k > 0) sb.append(',');
                LiuYaoAux.Note note = rn.line.get(k);
                sb.append("{\"t\":").append(js(note.text)).append(",\"k\":").append(note.kind).append('}');
            }
            sb.append("],\"detail\":").append(strList(rn.detail));
            sb.append(",\"shenSha\":").append(strList(rn.shenSha));
            sb.append('}');
        }
        sb.append("]}");
        return sb.toString();
    }

    static String pillarJson(LiuYaoCore.Pillar p) {
        return "{\"text\":" + js(p.text()) + ",\"el\":" + js(p.elementName()) + "}";
    }

    static String hexJson(LiuYaoCore.Hexagram h) {
        return "{\"name\":" + js(h.name) + ",\"palace\":" + js(h.palaceName()) + ",\"el\":" + js(h.palaceElementName())
                + ",\"seq\":" + js(h.sequenceLabel()) + ",\"shi\":" + h.shi + ",\"ying\":" + h.ying
                + ",\"bits\":" + h.bits + "}";
    }

    // ------------------------------------------------------------ 导出
    static void exportChart(HttpExchange ex, String body) {
        Map<String, String> req = LiuYaoServer.parseFlatJson(body);
        Ctx c = buildCtx(req);
        String format = nz(req.get("format")).toLowerCase();
        String content;
        String filename;
        String stem = "六爻排盘_" + c.time.format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm"));
        if ("md".equals(format)) {
            content = LiuYaoText.markdown(c.chart, c.analysis, c.question, c.name, c.gender, c.comment);
            filename = stem + ".md";
        } else if ("html".equals(format) || "htm".equals(format)) {
            content = LiuYaoText.html(c.chart, c.analysis, c.question, c.name, c.gender, c.comment);
            filename = stem + ".html";
        } else if ("txt".equals(format) || "plain".equals(format)) {
            content = LiuYaoText.plain(c.chart, c.analysis, c.question, c.name, c.gender, c.comment);
            filename = stem + ".txt";
        } else if ("code".equals(format)) {
            content = LiuYaoCore.chartCode(c.chart) + LiuYaoCore.yongCode(c.yongPos);
            filename = "六爻编码_" + c.time.format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm")) + ".txt";
        } else {
            LiuYaoServer.out(ex, 200, "application/json; charset=UTF-8", "{\"ok\":false,\"error\":\"不支持的导出格式\"}");
            return;
        }
        StringBuilder sb = new StringBuilder("{\"ok\":true,\"filename\":").append(js(filename))
                .append(",\"content\":").append(js(content)).append('}');
        LiuYaoServer.out(ex, 200, "application/json; charset=UTF-8", sb.toString());
    }

    static void ai(HttpExchange ex, String body) {
        Map<String, String> req = LiuYaoServer.parseFlatJson(body);
        Ctx c = buildCtx(req);
        String plain = LiuYaoText.plain(c.chart, c.analysis, c.question, c.name, c.gender, c.comment);
        String prompt = "你是一位精通传统纳甲六爻的断卦师。下面是一盘六爻卦，请按传统方法分析：\n"
                + "1) 先定卦体、世应、用神（及其原神/忌神/仇神）；\n"
                + "2) 结合月建、日辰、旬空、月破、日冲、入墓、动变、合冲刑害判断旺衰与生克；\n"
                + "3) 给出明确结论（吉凶/趋势/应期参考），并说明依据；\n"
                + "4) 若信息不足请指出需要补充的条件，不要编造。\n\n" + plain;
        StringBuilder json = new StringBuilder();
        json.append("{\"app\":\"六爻排盘\",\"version\":").append(js("v0.0.39"))
                .append(",\"time\":").append(js(c.time.format(FMT)))
                .append(",\"question\":").append(js(c.question))
                .append(",\"name\":").append(js(c.name))
                .append(",\"gender\":").append(js(c.gender))
                .append(",\"comment\":").append(js(c.comment))
                .append(",\"chart\":").append(chartJson(c)).append('}');
        StringBuilder sb = new StringBuilder("{\"ok\":true,\"prompt\":").append(js(prompt))
                .append(",\"json\":").append(js(json.toString()))
                .append(",\"filename\":").append(js("六爻排盘_" + c.time.format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm")) + "_AI.json"))
                .append('}');
        LiuYaoServer.out(ex, 200, "application/json; charset=UTF-8", sb.toString());
    }

    // ------------------------------------------------------------ 导入
    static void importData(HttpExchange ex, String body) {
        Map<String, String> req = LiuYaoServer.parseFlatJson(body);
        String name = nz(req.get("name"));
        List<String> entries = new ArrayList<String>();
        List<String> errors = new ArrayList<String>();
        try {
            if (name.toLowerCase().endsWith(".xlsx") || !nz(req.get("xlsx")).isEmpty()) {
                byte[] bytes = Base64.getDecoder().decode(nz(req.get("xlsx")));
                Path tmp = Files.createTempFile("liuyao-import-", ".xlsx");
                try {
                    Files.write(tmp, bytes);
                    List<LiuYaoHistory.Entry> list = LiuYaoSheets.readEntries(tmp.toFile());
                    for (LiuYaoHistory.Entry e : list) {
                        if (e.values == null || e.values.length < 6) {
                            continue;
                        }
                        entries.add(entryJson(e));
                    }
                } finally {
                    try { Files.deleteIfExists(tmp); } catch (Exception ignored) { }
                }
            } else {
                String content = nz(req.get("content"));
                parseTextEntries(content, entries, errors);
            }
            if (entries.isEmpty()) {
                String err = errors.isEmpty() ? "没有找到可导入的记录" : String.join("；", errors.subList(0, Math.min(4, errors.size())));
                LiuYaoServer.out(ex, 200, "application/json; charset=UTF-8", "{\"ok\":false,\"error\":" + js(err) + "}");
                return;
            }
            StringBuilder sb = new StringBuilder("{\"ok\":true,\"entries\":[");
            for (int i = 0; i < entries.size(); i++) {
                if (i > 0) sb.append(',');
                sb.append(entries.get(i));
            }
            sb.append("]}");
            LiuYaoServer.out(ex, 200, "application/json; charset=UTF-8", sb.toString());
        } catch (Exception e) {
            LiuYaoServer.out(ex, 200, "application/json; charset=UTF-8", "{\"ok\":false,\"error\":" + js("导入失败：" + e.getMessage()) + "}");
        }
    }

    static String entryJson(LiuYaoHistory.Entry e) {
        StringBuilder sb = new StringBuilder("{");
        sb.append("\"time\":").append(js(e.datetime == null ? e.time().format(FMT) : e.datetime));
        sb.append(",\"values\":[");
        for (int i = 0; i < 6; i++) {
            if (i > 0) sb.append(',');
            sb.append(e.values[i]);
        }
        sb.append(']');
        int yongPos = LiuYaoCore.yongPosOfCode(e.yong == null ? "" : e.yong);
        if (yongPos == 0 && e.code != null && e.code.length() > 4) {
            yongPos = LiuYaoCore.yongPosOfCode(e.code.substring(4));
        }
        sb.append(",\"yongPos\":").append(yongPos);
        sb.append(",\"code\":").append(js(e.code == null ? "" : e.code));
        sb.append(",\"name\":").append(js(e.name == null ? "" : e.name));
        sb.append(",\"gender\":").append(js(e.gender == null ? "" : e.gender));
        sb.append(",\"question\":").append(js(e.question == null ? "" : e.question));
        sb.append(",\"comment\":").append(js(e.comment == null ? "" : e.comment));
        sb.append(",\"daiZhan\":").append(e.daiZhan);
        sb.append(",\"category\":").append(js(e.category == null ? "" : e.category));
        sb.append(",\"guaShi\":").append(js(e.guaShi == null ? "" : e.guaShi));
        sb.append(",\"fee\":").append(js(e.fee == null ? "" : e.fee));
        sb.append(",\"contact\":").append(js(e.contact == null ? "" : e.contact));
        sb.append(",\"extra\":").append(js(e.extra == null ? "" : e.extra));
        sb.append(",\"verified\":").append(js(e.verified == null ? "" : e.verified));
        sb.append('}');
        return sb.toString();
    }

    static void parseTextEntries(String content, List<String> out, List<String> errors) {
        // 1) 【记录】 块
        String[] lines = content.split("\\r?\\n");
        java.util.Set<String> seen = new java.util.HashSet<String>();
        int i = 0;
        boolean anyBlock = false;
        while (i < lines.length) {
            if (!lines[i].trim().equals("【记录】")) {
                i++;
                continue;
            }
            anyBlock = true;
            i++;
            Map<String, String> map = new LinkedHashMap<String, String>();
            while (i < lines.length) {
                String s = lines[i].trim();
                if (s.isEmpty() || s.startsWith("【") || s.startsWith("```")) break;
                int p = s.indexOf('=');
                if (p > 0) map.put(s.substring(0, p), s.substring(p + 1));
                i++;
            }
            if (!map.containsKey("时间") || !map.containsKey("编码")) {
                errors.add("记录块缺少时间/编码");
                continue;
            }
            String want = map.get("校验");
            String got = LiuYaoText.checksum(map.get("时间"), map.get("编码"), map.get("卦主"), map.get("性别"),
                    map.get("占问"), map.get("解评"));
            if (want != null && !want.equalsIgnoreCase(got)) {
                errors.add("校验码不符: " + map.get("时间"));
                continue;
            }
            int[] v = LiuYaoCore.valuesOfChartCode(map.get("编码"));
            if (v == null) {
                errors.add("编码非法: " + map.get("编码"));
                continue;
            }
            LiuYaoHistory.Entry e = entryFrom(map.get("时间"), v, map.get("卦主"), map.get("性别"), map.get("占问"),
                    map.get("解评"), map.getOrDefault("是否代占", ""), map.getOrDefault("大类", ""),
                    map.getOrDefault("卦师", ""), map.getOrDefault("卦金", ""), map.getOrDefault("联系方式", ""),
                    map.getOrDefault("其他补充", ""), map.getOrDefault("是否应验", ""), errors);
            if (e != null) {
                String key = map.get("时间") + "|" + map.get("编码");
                if (seen.add(key)) out.add(entryJson(e));
            }
        }
        if (!out.isEmpty()) return;
        // 2) 编码行 / 历史摘要行
        java.util.regex.Pattern codePat = java.util.regex.Pattern.compile(
                "^(\\d{4}[-/]\\d{2}[-/]\\d{2}[ T]\\d{2}:\\d{2})\\s+(\\d{4}[a-fA-F]?)\\s*$");
        java.util.regex.Pattern histPat = java.util.regex.Pattern.compile(
                "^[-*]\\s*(\\d{4}[-/]\\d{1,2}[-/]\\d{1,2}[ T]\\d{1,2}:\\d{2})[\\s\\u3000]+([\\u4e00-\\u9fa5]{2,5})"
                        + "(?:[\\s\\u3000]*→[\\s\\u3000]*([\\u4e00-\\u9fa5]{2,5}))?[\\s\\u3000]+动[：:]\\s*([^\\s\\u3000]+)\\s*$");
        for (String line : lines) {
            String s = line.trim();
            if (s.isEmpty()) continue;
            java.util.regex.Matcher mc = codePat.matcher(s);
            if (mc.matches()) {
                int[] v = LiuYaoCore.valuesOfChartCode(mc.group(2));
                if (v == null) {
                    errors.add("编码非法: " + mc.group(2));
                    continue;
                }
                LiuYaoHistory.Entry e = entryFrom(mc.group(1), v, "", "", "", "", "", "", "", "", "", "", "", errors);
                if (e != null) out.add(entryJson(e));
                continue;
            }
            java.util.regex.Matcher mh = histPat.matcher(s);
            if (mh.matches()) {
                int bits = bitsByName(mh.group(2));
                if (bits < 0) {
                    errors.add("未知卦名: " + mh.group(2));
                    continue;
                }
                boolean[] moving = new boolean[6];
                String mov = mh.group(4) == null ? "" : mh.group(4).trim();
                if (!mov.isEmpty() && !"无".equals(mov)) {
                    for (String part : mov.split("[、,，]")) {
                        int idx = movingIndexOf(part);
                        if (idx >= 0) moving[idx] = true;
                        else errors.add("动爻格式不对: " + part);
                    }
                }
                int[] vals = new int[6];
                for (int k = 0; k < 6; k++) {
                    boolean yang = ((bits >> k) & 1) == 1;
                    vals[k] = moving[k] ? (yang ? 9 : 6) : (yang ? 7 : 8);
                }
                LiuYaoHistory.Entry e = entryFrom(mh.group(1), vals, "", "", "", "", "", "", "", "", "", "", "", errors);
                if (e != null) out.add(entryJson(e));
            }
        }
        if (!anyBlock && out.isEmpty() && errors.isEmpty()) {
            errors.add("没有找到可导入的记录");
        }
    }

    static LiuYaoHistory.Entry entryFrom(String time, int[] v, String name, String gender, String question, String comment,
                                         String daiZhan, String category, String guaShi, String fee, String contact,
                                         String extra, String verified, List<String> errors) {
        LocalDateTime t = parseTime(time);
        try {
            LiuYaoCore.Chart chart = LiuYaoCore.chart(t, new int[]{v[0], v[1], v[2], v[3], v[4], v[5]});
            LiuYaoHistory.Entry e = LiuYaoHistory.of(chart, question, name, gender, v.length > 6 ? v[6] : 0, comment);
            e.daiZhan = "是".equals(daiZhan) || "true".equalsIgnoreCase(daiZhan);
            e.category = category;
            e.guaShi = guaShi;
            e.fee = fee;
            e.contact = contact;
            e.extra = extra;
            e.verified = verified == null || verified.isEmpty() ? "未知" : verified;
            return e;
        } catch (Exception ex) {
            errors.add("时间格式不对: " + time);
            return null;
        }
    }

    static int bitsByName(String name) {
        for (int upper = 0; upper < 8; upper++) {
            for (int lower = 0; lower < 8; lower++) {
                if (LiuYaoCore.NAME_BY_BITS[upper][lower] != null && LiuYaoCore.NAME_BY_BITS[upper][lower].equals(name)) {
                    return (upper << 3) | lower;
                }
            }
        }
        return -1;
    }

    static int movingIndexOf(String label) {
        String s = label.trim();
        if (s.startsWith("初")) return 0;
        if (s.startsWith("上")) return 5;
        if (s.endsWith("二")) return 1;
        if (s.endsWith("三")) return 2;
        if (s.endsWith("四")) return 3;
        if (s.endsWith("五")) return 4;
        return -1;
    }

    // ------------------------------------------------------------ xlsx 导出（本地历史）
    static void xlsxExport(HttpExchange ex, String body) {
        Map<String, String> req = LiuYaoServer.parseFlatJson(body);
        String rows = nz(req.get("rows"));
        List<LiuYaoHistory.Entry> list = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        for (String line : rows.split("\\r?\\n")) {
            if (line.trim().isEmpty()) continue;
            String[] p = line.split("\t", -1);
            if (p.length < 3) continue;
            try {
                int[] vals = parseValues(p[1]);
                LiuYaoCore.Chart chart = LiuYaoCore.chart(parseTime(p[0]), vals);
                LiuYaoHistory.Entry e = LiuYaoHistory.of(chart, p.length > 5 ? p[5] : "", p.length > 3 ? p[3] : "",
                        p.length > 4 ? p[4] : "", p.length > 2 ? parseInt(p[2], 0) : 0,
                        p.length > 6 ? p[6] : "");
                e.daiZhan = p.length > 7 && "1".equals(p[7]);
                e.guaShi = p.length > 8 ? p[8] : "";
                e.category = p.length > 9 ? p[9] : "";
                e.fee = p.length > 10 ? p[10] : "";
                e.contact = p.length > 11 ? p[11] : "";
                e.extra = p.length > 12 ? p[12] : "";
                e.verified = p.length > 13 && !p[13].isEmpty() ? p[13] : "未知";
                list.add(e);
            } catch (Exception e) {
                errors.add("第 " + (list.size() + 1) + " 条格式不正确");
            }
        }
        if (list.isEmpty()) {
            LiuYaoServer.out(ex, 200, "application/json; charset=UTF-8", "{\"ok\":false,\"error\":\"没有可导出的记录\"}");
            return;
        }
        try {
            Path tmp = Files.createTempFile("liuyao-sheet-", ".xlsx");
            try {
                LiuYaoSheets.write(tmp.toFile(), list);
                byte[] bytes = Files.readAllBytes(tmp);
                String b64 = Base64.getEncoder().encodeToString(bytes);
                LiuYaoServer.out(ex, 200, "application/json; charset=UTF-8", "{\"ok\":true,\"xlsx\":" + js(b64)
                        + ",\"filename\":" + js("六爻排盘_历史_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm")) + ".xlsx") + "}");
            } finally {
                try { Files.deleteIfExists(tmp); } catch (Exception ignored) { }
            }
        } catch (Exception e) {
            LiuYaoServer.out(ex, 200, "application/json; charset=UTF-8", "{\"ok\":false,\"error\":" + js("导出失败：" + e.getMessage()) + "}");
        }
    }

    // ------------------------------------------------------------ 工具
    static String js(String s) {
        if (s == null) return "\"\"";
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\': sb.append("\\\\"); break;
                case '"': sb.append("\\\""); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        return sb.append('"').toString();
    }

    static String strList(List<String> list) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(js(list.get(i)));
        }
        return sb.append(']').toString();
    }

    static String nz(String s) {
        return s == null ? "" : s;
    }

    static int parseInt(String s, int def) {
        try {
            return Integer.parseInt(s == null ? "" : s.trim());
        } catch (Exception e) {
            return def;
        }
    }

    static boolean flag(Map<String, String> req, String name, boolean def) {
        String v = req.get(name);
        if (v == null) return def;
        return "1".equals(v) || "true".equalsIgnoreCase(v);
    }

    static LocalDateTime parseTime(String s) {
        String v = nz(s).trim().replace('T', ' ');
        if (v.isEmpty()) return LocalDateTime.now().withSecond(0).withNano(0);
        String[] pats = {"yyyy-MM-dd HH:mm", "yyyy-MM-dd HH:mm:ss", "yyyy/MM/dd HH:mm", "yyyy-MM-dd"};
        for (String p : pats) {
            try {
                if ("yyyy-MM-dd".equals(p)) {
                    return java.time.LocalDate.parse(v).atTime(LocalDateTime.now().getHour(), LocalDateTime.now().getMinute());
                }
                return LocalDateTime.parse(v, DateTimeFormatter.ofPattern(p));
            } catch (Exception ignored) { }
        }
        return LocalDateTime.now().withSecond(0).withNano(0);
    }

    static int[] parseValues(String s) {
        String[] p = nz(s).split(",");
        if (p.length != 6) throw new IllegalArgumentException("values 需要 6 个爻值");
        int[] v = new int[6];
        for (int i = 0; i < 6; i++) {
            int x = Integer.parseInt(p[i].trim());
            if (x < 6 || x > 9) throw new IllegalArgumentException("爻值必须是 6/7/8/9");
            v[i] = x;
        }
        return v;
    }
}
