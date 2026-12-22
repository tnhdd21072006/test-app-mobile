package com.example.azotamini.teacher.teacher;

import static org.junit.Assert.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import org.junit.Test;
import org.w3c.dom.Document;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import javax.xml.parsers.DocumentBuilderFactory;

public class RoomReportTest {
    private JsonObject question(String id, boolean correct, boolean blank) {
        JsonObject row = new JsonObject();
        row.addProperty("question_id", id);
        row.addProperty("content", "Câu " + id + " <&>");
        row.addProperty("is_correct", correct);
        if (!blank) row.addProperty("selected_option_id", "3");
        return row;
    }

    private RoomReport sample() {
        RoomReport data = new RoomReport("Phòng A & B", "001267");
        JsonArray a = new JsonArray();
        a.add(question("1", true, false));
        a.add(question("2", false, false));
        JsonArray b = new JsonArray();
        b.add(question("2", false, true));
        b.add(question("1", true, false));
        data.add("Nguyễn An", "an@example.org", true, 5.0, 1, 2, 0, "", "", a);
        data.add("=2+3", "", true, 5.0, 1, 2, 1, "", "", b);
        data.add("Bình", "", false, null, null, null, null, "", "", null);
        return data;
    }

    @Test public void groupsByQuestionIdAndKeepsMissingScoresOutOfAverage() {
        RoomReport data = sample();
        assertEquals(2, data.submitted);
        assertEquals(5.0, data.average(), 0.001);
        assertEquals("2", data.hardestFirst().get(0).id);
        assertEquals(1, data.questions.get("2").wrong());
        assertEquals(1, data.questions.get("2").blank);
        assertEquals(100.0, data.questions.get("1").percent(), 0.001);
        assertEquals(2, data.bands[1]);
        assertNull(new RoomReport("", "").average());
    }

    @Test public void exportsThreeXmlSheetsWithNumericScoresAndLiteralNames() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ExcelReport.write(bytes, sample());
        Map<String, Document> parts = new HashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null;) {
                byte[] xml = zip.readAllBytes();
                parts.put(entry.getName(), DocumentBuilderFactory.newInstance()
                        .newDocumentBuilder().parse(new ByteArrayInputStream(xml)));
            }
        }
        assertEquals(3, parts.get("xl/workbook.xml").getElementsByTagName("sheet").getLength());
        Document grades = parts.get("xl/worksheets/sheet1.xml");
        assertEquals(0, grades.getElementsByTagName("f").getLength());
        assertTrue(grades.getDocumentElement().getTextContent().contains("=2+3"));
        assertTrue(grades.getDocumentElement().getTextContent().contains("Nguyễn An"));
        assertEquals(4, grades.getElementsByTagName("row").getLength());
        assertEquals(3, parts.get("xl/worksheets/sheet3.xml").getElementsByTagName("row").getLength());
        File output = new File("build/reports/bang-diem-mau.xlsx");
        Files.createDirectories(output.toPath().getParent());
        Files.write(output.toPath(), bytes.toByteArray());
    }
}
