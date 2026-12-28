package com.example.azotamini.teacher.teacher;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Lớp hỗ trợ xuất báo cáo bảng điểm và phân tích kết quả thi ra tập tin Excel (.xlsx).
 * Tự động ghi cấu trúc file Office Open XML nén Zip với các Sheet: Bảng điểm, Tổng quan, Từng câu.
 */
final class ExcelReport {
    private static final String SHEET = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";
    private static final String REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";
    private static final String RELS = "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">";
    private static final String MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.";
    private static final String[] NAMES = {"Bảng điểm", "Tổng quan", "Từng câu"};

    private ExcelReport() {}

    static void write(OutputStream target, RoomReport report) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(target)) {
            StringBuilder types = new StringBuilder("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                    + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                    + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                    + type("workbook.xml", "sheet.main") + type("styles.xml", "styles"));
            StringBuilder rels = new StringBuilder(RELS);
            StringBuilder book = new StringBuilder("<workbook xmlns=\"" + SHEET + "\" xmlns:r=\"" + REL + "\"><sheets>");
            for (int i = 1; i <= NAMES.length; i++) {
                String file = "worksheets/sheet" + i + ".xml";
                types.append(type(file, "worksheet"));
                rels.append(relation(i, "worksheet", file));
                book.append("<sheet name=\"").append(NAMES[i-1]).append("\" sheetId=\"").append(i)
                        .append("\" r:id=\"rId").append(i).append("\"/>");
            }
            rels.append(relation(4, "styles", "styles.xml"));
            entry(zip, "[Content_Types].xml", types + "</Types>");
            entry(zip, "_rels/.rels", RELS + relation(1, "officeDocument", "xl/workbook.xml") + "</Relationships>");
            entry(zip, "xl/workbook.xml", book + "</sheets></workbook>");
            entry(zip, "xl/_rels/workbook.xml.rels", rels + "</Relationships>");
            entry(zip, "xl/styles.xml", "<styleSheet xmlns=\"" + SHEET + "\">"
                    + "<fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font><font><b/><color rgb=\"FFFFFFFF\"/></font></fonts>"
                    + "<fills count=\"3\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill>"
                    + "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF514095\"/><bgColor indexed=\"64\"/></patternFill></fill></fills>"
                    + "<borders count=\"1\"><border/></borders><cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>"
                    + "<cellXfs count=\"2\"><xf xfId=\"0\"/><xf xfId=\"0\" fontId=\"1\" fillId=\"2\" applyFont=\"1\" applyFill=\"1\"/></cellXfs>"
                    + "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles></styleSheet>");
            sheet(zip, 1, new String[]{"STT","Họ tên","Email","Trạng thái","Điểm","Số đúng","Tổng câu","Vi phạm","Bắt đầu","Nộp bài"},
                    new int[]{8,30,36,18,12,12,12,12,26,26}, report.grades);
            sheet(zip, 2, new String[]{"Chỉ số","Giá trị"}, new int[]{32,40}, report.summary());
            List<Object[]> rows = new ArrayList<>();
            for (RoomReport.QuestionStat q : report.hardestFirst()) {
                rows.add(new Object[]{q.id, q.label, q.count, q.correct, q.wrong(), q.blank,
                        Math.round(q.percent() * 100.0) / 100.0});
            }
            sheet(zip, 3, new String[]{"Mã câu","Nội dung","Số bài","Đúng","Sai","Bỏ trống","Tỷ lệ đúng (%)"},
                    new int[]{14,72,12,12,12,15,20}, rows);
        }
    }

    private static String type(String file, String type) {
        return "<Override PartName=\"/xl/" + file + "\" ContentType=\"" + MIME + type + "+xml\"/>";
    }

    private static String relation(int id, String type, String file) {
        return "<Relationship Id=\"rId" + id + "\" Type=\"" + REL + "/" + type + "\" Target=\"" + file + "\"/>";
    }

    private static void entry(ZipOutputStream zip, String path, String xml) throws IOException {
        zip.putNextEntry(new ZipEntry(path));
        zip.write(xml.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private static void sheet(ZipOutputStream zip, int index, String[] labels, int[] widths, List<Object[]> data) throws IOException {
        zip.putNextEntry(new ZipEntry("xl/worksheets/sheet" + index + ".xml"));
        Writer out = new BufferedWriter(new OutputStreamWriter(zip, StandardCharsets.UTF_8));
        out.write("<worksheet xmlns=\"" + SHEET + "\"><sheetViews><sheetView workbookViewId=\"0\">"
                + "<pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/>"
                + "</sheetView></sheetViews><cols>");
        for (int i = 0; i < widths.length; i++) {
            out.write("<col min=\"" + (i+1) + "\" max=\"" + (i+1) + "\" width=\"" + widths[i] + "\" customWidth=\"1\"/>");
        }
        out.write("</cols><sheetData>");
        for (int n = 0; n <= data.size(); n++) {
            Object[] row = n == 0 ? labels : data.get(n-1);
            out.write("<row r=\"" + (n+1) + "\">");
            for (int col = 0; col < row.length; col++) {
                Object value = row[col];
                if (value == null) continue;
                String address = String.valueOf((char) ('A' + col)) + (n+1);
                out.write("<c r=\"" + address + "\" s=\"" + (n == 0 ? 1 : 0) + "\"");
                if (value instanceof Number) out.write("><v>" + value + "</v></c>");
                else out.write(" t=\"inlineStr\"><is><t xml:space=\"preserve\">" + xml(value.toString()) + "</t></is></c>");
            }
            out.write("</row>");
        }
        out.write("</sheetData><autoFilter ref=\"A1:" + (char)('A'+labels.length-1) + (data.size()+1) + "\"/></worksheet>");
        out.flush();
        zip.closeEntry();
    }

    private static String xml(String value) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < value.length() && out.length() < 32767;) {
            int cp = value.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == 9 || cp == 10 || cp == 13 || (cp >= 32 && cp <= 0xd7ff)
                    || (cp >= 0xe000 && cp <= 0xfffd) || (cp > 0xffff && out.length() < 32766)) out.appendCodePoint(cp);
        }
        return out.toString().replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");
    }
}
