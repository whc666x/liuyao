import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * 简道云「问卜记录档案总表」xlsx 导出 / 导入（不依赖第三方库，手写最小 OOXML）。
 * 列（表格1）：
 *  data_id, 占卜编号, 占卜时间, 姓, 名, 性别, 卦主联系方式, 是否代占, 卦师, 大类,
 *  具体问题, 卦象, 卦金, 解卦内容, 其他补充, 保密级别, 是否应验, 更新时间
 * 姓名的约定：App 内姓名输入「完整姓名」，导出时自动拆成 姓/名，导入时自动合并。
 */
public final class LiuYaoSheets {
    public static final String[] HEADERS = {"data_id", "占卜编号", "占卜时间", "姓", "名", "性别", "卦主联系方式",
            "是否代占", "卦师", "大类", "具体问题", "卦象", "卦金", "解卦内容", "其他补充", "保密级别", "是否应验", "更新时间"};
    private static final DateTimeFormatter OUT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter MIN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String[] COMPOUND = {"欧阳", "太史", "端木", "上官", "司马", "东方", "独孤", "南宫", "万俟", "闻人",
            "夏侯", "诸葛", "尉迟", "公羊", "赫连", "澹台", "皇甫", "宗政", "濮阳", "公冶", "太叔", "申屠", "公孙", "慕容",
            "仲孙", "钟离", "长孙", "宇文", "司徒", "鲜于", "司空", "闾丘", "子车", "亓官", "司寇", "巫马", "公西", "颛孙",
            "壤驷", "公良", "漆雕", "乐正", "宰父", "谷梁", "拓跋", "夹谷", "轩辕", "令狐", "段干", "百里", "呼延", "东郭",
            "南门", "羊舌", "微生", "梁丘", "左丘", "西门", "东门", "南荣", "第五"};

    private LiuYaoSheets() {
    }

    /** 完整姓名 → {姓, 名}。 */
    public static String[] splitName(String full) {
        String name = full == null ? "" : full.trim();
        if (name.isEmpty()) {
            return new String[]{"", ""};
        }
        for (String c : COMPOUND) {
            if (name.length() > 2 && name.startsWith(c)) {
                return new String[]{c, name.substring(2)};
            }
        }
        return new String[]{name.substring(0, 1), name.substring(1)};
    }

    /** {姓, 名} → 完整姓名。 */
    public static String mergeName(String surname, String given) {
        String s = surname == null ? "" : surname.trim();
        String g = given == null ? "" : given.trim();
        return s + g;
    }

    // ------------------------------------------------------------ 卦象解析
    private static int resolveHex(String token) {
        if (token == null) {
            return -1;
        }
        String t = token.trim();
        if (t.isEmpty()) {
            return -1;
        }
        // 全名精确匹配
        for (int u = 0; u < 8; u++) {
            for (int l = 0; l < 8; l++) {
                if (t.equals(LiuYaoCore.NAME_BY_BITS[u][l])) {
                    return (u << 3) | l;
                }
            }
        }
        // 简名 / 简称：包含匹配，唯一才用
        int found = -1;
        int count = 0;
        for (int u = 0; u < 8; u++) {
            for (int l = 0; l < 8; l++) {
                String n = LiuYaoCore.NAME_BY_BITS[u][l];
                if (n != null && n.contains(t)) {
                    found = (u << 3) | l;
                    count++;
                }
            }
        }
        if (count == 1) {
            return found;
        }
        // 以 token 结尾的优先
        found = -1;
        count = 0;
        for (int u = 0; u < 8; u++) {
            for (int l = 0; l < 8; l++) {
                String n = LiuYaoCore.NAME_BY_BITS[u][l];
                if (n != null && n.endsWith(t)) {
                    found = (u << 3) | l;
                    count++;
                }
            }
        }
        return count == 1 ? found : -1;
    }

    /** 由「本卦(之变卦)」文本恢复六爻值；无法解析返回 null。 */
    public static int[] valuesFromGuaText(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        String t = text.trim();
        if (t.contains("未知")) {
            return null;
        }
        int at = t.indexOf('之');
        String benName = at > 0 ? t.substring(0, at) : t;
        String bianName = at > 0 ? t.substring(at + 1) : t;
        int ben = resolveHex(benName);
        int bian = resolveHex(bianName);
        if (ben < 0 || bian < 0) {
            return null;
        }
        int[] values = new int[6];
        for (int i = 0; i < 6; i++) {
            int b1 = ben >> i & 1;
            int b2 = bian >> i & 1;
            if (b1 == b2) {
                values[i] = b1 == 1 ? 7 : 8;
            } else {
                values[i] = b1 == 1 ? 9 : 6;
            }
        }
        return values;
    }

    /** 卦象文本：本卦名（有动爻则 之 + 变卦名）。 */
    public static String guaText(String gua, String bian) {
        String g = gua == null ? "" : gua.trim();
        String b = bian == null ? "" : bian.trim();
        return b.isEmpty() ? g : g + "之" + b;
    }

    // ------------------------------------------------------------ 导出
    public static void write(File file, List<LiuYaoHistory.Entry> entries) throws IOException {
        String now = LocalDateTime.now().format(OUT);
        StringBuilder sheet = new StringBuilder();
        sheet.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
        sheet.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>");
        sheet.append("<row r=\"1\">");
        for (int c = 0; c < HEADERS.length; c++) {
            sheet.append(cell(c, 1, HEADERS[c]));
        }
        sheet.append("</row>");
        int r = 2;
        for (LiuYaoHistory.Entry e : entries) {
            String[] nm = splitName(e.name);
            String gua = guaText(e.gua, e.bian);
            String[] cells = new String[]{
                    e.dataId == null ? "" : e.dataId,
                    e.serial == null ? "" : e.serial,
                    e.datetime == null ? "" : (e.datetime.length() == 16 ? e.datetime + ":00" : e.datetime),
                    nm[0],
                    nm[1],
                    e.gender == null ? "" : e.gender,
                    e.contact == null ? "" : e.contact,
                    e.daiZhan ? "是" : "不是",
                    e.guaShi == null ? "" : e.guaShi,
                    e.category == null ? "" : e.category,
                    e.question == null ? "" : e.question,
                    gua,
                    e.fee == null ? "" : e.fee,
                    e.comment == null ? "" : e.comment,
                    e.extra == null ? "" : e.extra,
                    "公开",
                    e.verified == null || e.verified.isEmpty() ? "未知" : e.verified,
                    now
            };
            sheet.append("<row r=\"").append(r).append("\">");
            for (int c = 0; c < cells.length; c++) {
                sheet.append(cell(c, r, cells[c]));
            }
            sheet.append("</row>");
            r++;
        }
        sheet.append("</sheetData></worksheet>");

        String ct = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                + "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>"
                + "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"
                + "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>"
                + "</Types>";
        String rels = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>"
                + "</Relationships>";
        String workbook = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" "
                + "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">"
                + "<sheets><sheet name=\"问卜记录档案总表\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>";
        String wbRels = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>"
                + "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>"
                + "</Relationships>";
        String styles = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
                + "<fonts count=\"1\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font></fonts>"
                + "<fills count=\"1\"><fill><patternFill patternType=\"none\"/></fill></fills>"
                + "<borders count=\"1\"><border/></borders>"
                + "<cellStyleXfs count=\"1\"><xf/></cellStyleXfs>"
                + "<cellXfs count=\"1\"><xf xfId=\"0\"/></cellXfs></styleSheet>";

        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(file.toPath()))) {
            put(zos, "[Content_Types].xml", ct);
            put(zos, "_rels/.rels", rels);
            put(zos, "xl/workbook.xml", workbook);
            put(zos, "xl/_rels/workbook.xml.rels", wbRels);
            put(zos, "xl/styles.xml", styles);
            put(zos, "xl/worksheets/sheet1.xml", sheet.toString());
        }
    }

    private static String cell(int col, int row, String value) {
        String ref = colName(col) + row;
        return "<c r=\"" + ref + "\" t=\"inlineStr\"><is><t xml:space=\"preserve\">" + xml(value) + "</t></is></c>";
    }

    private static String colName(int col) {
        StringBuilder sb = new StringBuilder();
        int c = col;
        while (c >= 0) {
            sb.insert(0, (char) ('A' + c % 26));
            c = c / 26 - 1;
        }
        return sb.toString();
    }

    private static void put(ZipOutputStream zos, String name, String content) throws IOException {
        zos.putNextEntry(new ZipEntry(name));
        zos.write(content.getBytes(StandardCharsets.UTF_8));
        zos.closeEntry();
    }

    private static String xml(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&':
                    sb.append("&amp;");
                    break;
                case '<':
                    sb.append("&lt;");
                    break;
                case '>':
                    sb.append("&gt;");
                    break;
                case '"':
                    sb.append("&quot;");
                    break;
                case '\n':
                    sb.append("&#10;");
                    break;
                case '\r':
                    break;
                default:
                    if (c < 0x20 && c != '\t') {
                        // 控制字符丢弃
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.toString();
    }

    // ------------------------------------------------------------ 导入
    public static List<LiuYaoHistory.Entry> readEntries(File file) throws IOException {
        List<String[]> rows = readRows(file);
        List<LiuYaoHistory.Entry> out = new ArrayList<>();
        if (rows.isEmpty()) {
            return out;
        }
        Map<String, Integer> header = new LinkedHashMap<>();
        String[] head = rows.get(0);
        for (int i = 0; i < head.length; i++) {
            header.put(head[i] == null ? "" : head[i].trim(), i);
        }
        for (int r = 1; r < rows.size(); r++) {
            String[] row = rows.get(r);
            if (row == null || row.length == 0) {
                continue;
            }
            boolean allEmpty = true;
            for (String v : row) {
                if (v != null && !v.trim().isEmpty()) {
                    allEmpty = false;
                    break;
                }
            }
            if (allEmpty) {
                continue;
            }
            try {
                LiuYaoHistory.Entry e = new LiuYaoHistory.Entry();
                String timeText = get(row, header, "占卜时间");
                LocalDateTime dt = parseDateTime(timeText);
                if (dt == null) {
                    continue;
                }
                e.millis = dt.atZone(LiuYaoCore.ZONE).toInstant().toEpochMilli();
                e.datetime = dt.format(MIN);
                String surname = get(row, header, "姓");
                String given = get(row, header, "名");
                e.name = mergeName(surname, given);
                if (e.name.isEmpty()) {
                    e.name = get(row, header, "姓名");
                }
                e.gender = get(row, header, "性别");
                String guaText = get(row, header, "卦象");
                int[] values = valuesFromGuaText(guaText);
                if (values != null) {
                    LiuYaoCore.Chart chart = LiuYaoCore.chart(dt, values);
                    e.values = values;
                    e.gua = chart.ben.name;
                    e.bian = chart.hasMoving ? chart.bian.name : "";
                    e.moving = chart.movingText();
                    e.code = LiuYaoCore.chartCode(chart);
                } else {
                    e.gua = guaText;
                    e.bian = "";
                    e.moving = "";
                }
                e.question = get(row, header, "具体问题");
                e.guaShi = get(row, header, "卦师");
                e.category = get(row, header, "大类");
                e.fee = get(row, header, "卦金");
                e.contact = get(row, header, "卦主联系方式");
                e.daiZhan = "是".equals(get(row, header, "是否代占").trim());
                e.comment = get(row, header, "解卦内容");
                e.extra = get(row, header, "其他补充");
                e.verified = get(row, header, "是否应验");
                if (e.verified.isEmpty()) {
                    e.verified = "未知";
                }
                e.dataId = get(row, header, "data_id");
                e.serial = get(row, header, "占卜编号");
                out.add(e);
            } catch (RuntimeException ignored) {
                // 跳过坏行
            }
        }
        return out;
    }

    private static String get(String[] row, Map<String, Integer> header, String col) {
        Integer i = header.get(col);
        if (i == null || i >= row.length || row[i] == null) {
            return "";
        }
        return row[i].trim();
    }

    private static LocalDateTime parseDateTime(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        String t = text.trim();
        // Excel 序列号（如 45825 / 45825.5）
        if (t.matches("\\d+(\\.\\d+)?")) {
            try {
                double serial = Double.parseDouble(t);
                if (serial > 20000 && serial < 80000) {
                    long days = (long) Math.floor(serial);
                    double frac = serial - days;
                    LocalDateTime base = LocalDateTime.of(1899, 12, 30, 0, 0).plusDays(days);
                    return base.plusSeconds(Math.round(frac * 86400));
                }
            } catch (RuntimeException ignored) { }
        }
        String[] patterns = {"yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy-M-d H:mm:ss", "yyyy-M-d H:mm",
                "yyyy/M/d H:mm:ss", "yyyy/M/d H:mm", "yyyy-MM-dd", "yyyy/M/d", "yyyy.MM.dd", "yyyy.MM.dd HH:mm",
                "yyyy-MM-dd'T'HH:mm:ss"};
        for (String p : patterns) {
            try {
                return LocalDateTime.parse(t, DateTimeFormatter.ofPattern(p));
            } catch (RuntimeException ignored) { }
        }
        return null;
    }

    /** 读取 sheet 的单元格文本（按文本/内联/共享字符串/数字）。 */
    private static List<String[]> readRows(File file) throws IOException {
        List<String[]> rows = new ArrayList<>();
        try (ZipFile zip = new ZipFile(file)) {
            List<String> shared = new ArrayList<>();
            ZipEntry ss = zip.getEntry("xl/sharedStrings.xml");
            if (ss == null) {
                ss = zip.getEntry("xl/SharedStrings.xml");
            }
            if (ss != null) {
                String xml = readText(zip, ss);
                Matcher m = Pattern.compile("<si>(.*?)</si>", Pattern.DOTALL).matcher(xml);
                while (m.find()) {
                    shared.add(plainText(m.group(1)));
                }
            }
            ZipEntry sheet = null;
            String sheetName = "xl/worksheets/sheet1.xml";
            sheet = zip.getEntry(sheetName);
            if (sheet == null) {
                Enumeration<? extends ZipEntry> en = zip.entries();
                while (en.hasMoreElements()) {
                    ZipEntry ze = en.nextElement();
                    if (ze.getName().startsWith("xl/worksheets/") && ze.getName().endsWith(".xml")) {
                        sheet = ze;
                        break;
                    }
                }
            }
            if (sheet == null) {
                return rows;
            }
            String xml = readText(zip, sheet);
            Matcher rm = Pattern.compile("<row[^>]*>(.*?)</row>", Pattern.DOTALL).matcher(xml);
            while (rm.find()) {
                String rowXml = rm.group(1);
                String[] cells = new String[0];
                Matcher cm = Pattern.compile("<c\\s+([^>]*?)(?:/>|>(.*?)</c>)", Pattern.DOTALL).matcher(rowXml);
                while (cm.find()) {
                    String attrs = cm.group(1) == null ? "" : cm.group(1);
                    String inner = cm.group(2) == null ? "" : cm.group(2);
                    Matcher refM = Pattern.compile("r=\"([A-Z]+)\\d+\"").matcher(attrs);
                    int col = 0;
                    if (refM.find()) {
                        col = colIndex(refM.group(1));
                    }
                    String type = "";
                    Matcher tm = Pattern.compile("t=\"([^\"]+)\"").matcher(attrs);
                    if (tm.find()) {
                        type = tm.group(1);
                    }
                    String value = "";
                    if ("inlineStr".equals(type)) {
                        value = plainText(inner);
                    } else {
                        Matcher vm = Pattern.compile("<v>(.*?)</v>", Pattern.DOTALL).matcher(inner);
                        if (vm.find()) {
                            value = decode(vm.group(1));
                            if ("s".equals(type)) {
                                try {
                                    int idx = Integer.parseInt(value.trim());
                                    if (idx >= 0 && idx < shared.size()) {
                                        value = shared.get(idx);
                                    }
                                } catch (RuntimeException ignored) { }
                            }
                        } else {
                            value = plainText(inner);
                        }
                    }
                    if (cells.length <= col) {
                        String[] bigger = new String[col + 1];
                        System.arraycopy(cells, 0, bigger, 0, cells.length);
                        cells = bigger;
                    }
                    cells[col] = value;
                }
                rows.add(cells);
            }
        }
        return rows;
    }

    private static int colIndex(String letters) {
        int n = 0;
        for (int i = 0; i < letters.length(); i++) {
            n = n * 26 + (letters.charAt(i) - 'A' + 1);
        }
        return n - 1;
    }

    private static String readText(ZipFile zip, ZipEntry entry) throws IOException {
        try (InputStream in = zip.getInputStream(entry)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** 取 XML 片段里所有 <t> 的文本（拼接）。 */
    private static String plainText(String xml) {
        StringBuilder sb = new StringBuilder();
        Matcher m = Pattern.compile("<t[^>]*>(.*?)</t>", Pattern.DOTALL).matcher(xml);
        while (m.find()) {
            sb.append(decode(m.group(1)));
        }
        if (sb.length() == 0 && !xml.contains("<")) {
            sb.append(decode(xml));
        }
        return sb.toString();
    }

    private static String decode(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
                .replace("&apos;", "'").replace("&#10;", "\n").replace("&#13;", "")
                .replace("&amp;", "&");
    }
}
