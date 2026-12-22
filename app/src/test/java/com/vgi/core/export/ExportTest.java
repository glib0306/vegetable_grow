package com.vgi.core.export;

import com.vgi.domain.report.Report;
import com.vgi.domain.report.ReportPeriod;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import javax.xml.parsers.DocumentBuilderFactory;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** FR-032 export formats. */
public class ExportTest {

    private static Report sample() {
        Report r = new Report("Harvest report");
        r.meta.add("Period: all time");
        r.table("Harvests", "Date", "Crop", "Marketable (kg)")
                .row("2026-12-20", "Tomato, cherry", 5.5)
                .row("2026-12-21", "Say \"hi\" <b>&", 12)
                .row("2026-12-22", null, Double.NaN);
        r.table("Harvests", "Crop", "Total (kg)").row("Tomato", 17.5); // duplicate name on purpose
        return r;
    }

    @Test public void csvQuotesAndEscapes() {
        assertEquals("plain", CsvWriter.escape("plain"));
        assertEquals("\"a,b\"", CsvWriter.escape("a,b"));
        assertEquals("\"say \"\"hi\"\"\"", CsvWriter.escape("say \"hi\""));
        assertEquals("\"two\nlines\"", CsvWriter.escape("two\nlines"));
        assertEquals("", CsvWriter.escape(null));
        assertEquals("5.5", CsvWriter.escape(5.5));
        assertEquals("12", CsvWriter.escape(12.0));
    }

    @Test public void csvNeutralisesFormulaText() {
        assertEquals("'=SUM(A1)", CsvWriter.escape("=SUM(A1)"));
        assertEquals("-3", CsvWriter.escape(-3)); // real numbers stay numbers
    }

    @Test public void csvLayout() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        CsvWriter.write(sample(), out);
        String s = new String(out.toByteArray(), StandardCharsets.UTF_8);
        assertTrue("starts with BOM", s.startsWith("﻿Harvest report\r\n"));
        assertTrue(s.contains("Date,Crop,Marketable (kg)\r\n2026-12-20,\"Tomato, cherry\",5.5\r\n"));
        assertTrue(s.contains("2026-12-22,,\r\n"));
    }

    @Test public void numbersAreLocaleIndependent() {
        assertEquals("1234.5", XlsxWriter.number(1234.5));
        assertEquals("0.333333", XlsxWriter.number(1 / 3.0));
        assertEquals("7", XlsxWriter.number(7L));
    }

    @Test public void columnLetters() {
        assertEquals("A", XlsxWriter.column(0));
        assertEquals("Z", XlsxWriter.column(25));
        assertEquals("AA", XlsxWriter.column(26));
        assertEquals("AZ", XlsxWriter.column(51));
    }

    @Test public void sheetNamesAreValidAndUnique() {
        Set<String> used = new HashSet<>();
        assertEquals("Harvests", XlsxWriter.sheetName("Harvests", used));
        assertEquals("Harvests (2)", XlsxWriter.sheetName("Harvests", used));
        assertEquals("harvests (3)", XlsxWriter.sheetName("harvests", used)); // case-insensitive clash
        assertEquals("a b", XlsxWriter.sheetName("a/b", used));
        String longName = XlsxWriter.sheetName("A very long table name that exceeds the limit", used);
        assertTrue(longName.length() <= 31);
    }

    @Test public void xlsxIsAWellFormedWorkbook() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        XlsxWriter.write(sample(), out);
        Map<String, String> parts = new HashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(out.toByteArray()))) {
            ZipEntry e;
            while ((e = zip.getNextEntry()) != null) {
                ByteArrayOutputStream b = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = zip.read(buf)) > 0) b.write(buf, 0, n);
                parts.put(e.getName(), new String(b.toByteArray(), StandardCharsets.UTF_8));
            }
        }
        for (String required : new String[]{"[Content_Types].xml", "_rels/.rels", "xl/workbook.xml",
                "xl/_rels/workbook.xml.rels", "xl/styles.xml", "xl/worksheets/sheet1.xml",
                "xl/worksheets/sheet2.xml", "xl/worksheets/sheet3.xml"}) {
            assertTrue("missing " + required, parts.containsKey(required));
        }
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        for (Map.Entry<String, String> p : parts.entrySet()) {
            try {
                f.newDocumentBuilder().parse(new ByteArrayInputStream(p.getValue().getBytes(StandardCharsets.UTF_8)));
            } catch (Exception ex) {
                fail(p.getKey() + " is not well-formed XML: " + ex.getMessage());
            }
        }
        String wb = parts.get("xl/workbook.xml");
        assertTrue(wb.contains("name=\"Report\""));
        assertTrue(wb.contains("name=\"Harvests\""));
        assertTrue(wb.contains("name=\"Harvests (2)\""));
        String sheet = parts.get("xl/worksheets/sheet2.xml");
        assertTrue("number cell", sheet.contains("<c r=\"C2\"><v>5.5</v></c>"));
        assertTrue("escaped text", sheet.contains("Say &quot;hi&quot; &lt;b&gt;&amp;"));
        assertTrue("NaN written as empty text, not a number", !sheet.contains("NaN"));
    }

    @Test public void periods() {
        long today = 20_807; // 2026-12-20
        assertTrue(ReportPeriod.ALL_TIME.includes(0, today));
        assertTrue(ReportPeriod.LAST_30_DAYS.includes(today - 29, today));
        assertTrue(!ReportPeriod.LAST_30_DAYS.includes(today - 30, today));
        assertTrue(!ReportPeriod.LAST_30_DAYS.includes(today + 1, today));
        assertEquals(20_454, ReportPeriod.THIS_YEAR.fromDay(today)); // 2026-01-01
    }

    @Test public void pdfNumbersShowOnlyRealPrecision() {
        java.util.Locale old = java.util.Locale.getDefault();
        java.util.Locale.setDefault(java.util.Locale.US);
        try {
            assertEquals("6", PdfReportWriter.number(6));
            assertEquals("8.5", PdfReportWriter.number(8.5));
            assertEquals("29.4", PdfReportWriter.number(29.4));
            assertEquals("4.25", PdfReportWriter.number(4.25));
            assertEquals("0.21", PdfReportWriter.number(3 / 14.0));
            assertEquals("1,234.5", PdfReportWriter.number(1234.5));
            assertEquals("0", PdfReportWriter.number(-0.001));
            assertEquals("", PdfReportWriter.number(Double.NaN));
        } finally {
            java.util.Locale.setDefault(old);
        }
    }
}
