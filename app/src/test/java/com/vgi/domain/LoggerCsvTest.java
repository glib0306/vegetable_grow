package com.vgi.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.vgi.domain.models.EnvMetric;
import com.vgi.domain.models.EnvReading;
import com.vgi.domain.usecases.LoggerCsv;

import org.junit.Test;

import java.io.IOException;
import java.io.StringReader;

public class LoggerCsvTest {

    private static final long TODAY = 20_811;   // 2026-12-24

    private static LoggerCsv.Result parse(String csv) throws IOException {
        return LoggerCsv.parse(new StringReader(csv), 7, TODAY);
    }

    @Test
    public void typicalLoggerExport() throws IOException {
        LoggerCsv.Result r = parse("﻿Timestamp,Temperature (°C),RH (%),CO2 ppm,Battery level\n"
                + "2026-12-20 14:30,21.5,63,850,98\n"
                + "2026-12-20T14:45:00,22.0,61,,97\n"
                + "\n"
                + "2026-12-20 15:00,99,60,900,97\n");                 // 99 °C is outside the range
        assertNull(r.error);
        assertEquals(3, r.columns.size());                          // battery is ignored
        assertEquals(EnvMetric.AIR_TEMP, r.columns.get(1));
        assertEquals(EnvMetric.HUMIDITY, r.columns.get(2));
        assertEquals(EnvMetric.CO2, r.columns.get(3));
        assertEquals(3, r.rows);
        assertEquals(7, r.readings.size());                         // 3 + 2 + 2
        assertEquals(1, r.skippedValues);
        EnvReading first = r.readings.get(0);
        assertEquals(20_807, first.day);                            // 2026-12-20
        assertEquals(14 * 60 + 30, first.minute);
        assertEquals(7, first.locationId);
        assertEquals("CSV", first.source);
        assertEquals(20_807, r.firstDay);
    }

    @Test
    public void semicolonsDecimalCommasAndQuotes() throws IOException {
        LoggerCsv.Result r = parse("Date;\"Water temp\";pH;EC (mS/cm)\n2026/12/19 08:00;\"19,5\";5,9;1,8\n");
        assertNull(r.error);
        assertEquals(EnvMetric.WATER_TEMP, r.columns.get(1));
        assertEquals(3, r.readings.size());
        assertEquals(19.5, r.readings.get(0).value, 1e-9);
        assertEquals(1.8, r.readings.get(2).value, 1e-9);
    }

    @Test
    public void badFilesAndRowsAreExplained() throws IOException {
        assertNotNull(parse("").error);
        assertTrue(parse("Temperature,RH\n21,60\n").error.contains("date or time"));
        assertTrue(parse("Time,Battery,Signal\n2026-12-20 10:00,90,3\n").error.contains("matched"));
        LoggerCsv.Result r = parse("Time,Temperature\nyesterday,20\n2030-01-01 10:00,20\n2026-12-20 10:00,abc\n");
        assertEquals(2, r.skippedRows);                             // not a date; future date
        assertEquals(1, r.skippedValues);                           // not a number
        assertEquals(3, r.problems.size());
        assertNotNull(r.error);                                      // nothing usable
    }

    @Test
    public void datesAcrossLeapYears() throws IOException {
        LoggerCsv.Result r = parse("Time,Temperature\n1970-01-01 00:00,20\n2000-02-29 12:00,20\n2000-03-01,20\n");
        assertEquals(0, r.readings.get(0).day);
        assertEquals(11_016, r.readings.get(1).day);
        assertEquals(720, r.readings.get(1).minute);
        assertEquals(11_017, r.readings.get(2).day);
        assertEquals(0, r.readings.get(2).minute);                 // a date without a time is midnight
    }

    @Test
    public void dayFirstDatesAreFoundFromADayAbove12() throws IOException {
        LoggerCsv.Result r = parse("Date,Temperature\n13/12/2026 08:00,18\n20/12/2026 14:30,21\n");
        assertNull(r.error);
        assertEquals(LoggerCsv.DateOrder.DAY_FIRST, r.order);
        assertEquals(20_800, r.readings.get(0).day);               // 2026-12-13
        assertEquals(20_807, r.readings.get(1).day);               // 2026-12-20
        assertEquals(14 * 60 + 30, r.readings.get(1).minute);
    }

    @Test
    public void monthFirstDatesWithTwoDigitYearsAndAmPm() throws IOException {
        LoggerCsv.Result r = parse("Date Time,Temp\n12/20/26 02:30:00 PM,21\n12/20/26 12:15 AM,17\n12/19/2026 12:00 pm,19\n");
        assertNull(r.error);
        assertEquals(LoggerCsv.DateOrder.MONTH_FIRST, r.order);
        assertEquals(20_807, r.readings.get(0).day);
        assertEquals(14 * 60 + 30, r.readings.get(0).minute);
        assertEquals(15, r.readings.get(1).minute);                // 12:15 AM is just after midnight
        assertEquals(20_806, r.readings.get(2).day);
        assertEquals(12 * 60, r.readings.get(2).minute);           // 12:00 PM is noon
    }

    @Test
    public void ambiguousDatesAreAskedNotGuessed() throws IOException {
        String csv = "Time,Temperature\n03/04/2026 10:00,20\n05/04/2026 10:00,21\n";
        LoggerCsv.Result r = parse(csv);
        assertTrue(r.needsOrder);
        assertTrue(r.readings.isEmpty());
        LoggerCsv.Result day = LoggerCsv.parse(new StringReader(csv), 7, TODAY, LoggerCsv.DateOrder.DAY_FIRST);
        LoggerCsv.Result month = LoggerCsv.parse(new StringReader(csv), 7, TODAY, LoggerCsv.DateOrder.MONTH_FIRST);
        assertEquals(20_546, day.readings.get(0).day);             // 3 April 2026
        assertEquals(20_516, month.readings.get(0).day);           // 4 March 2026
        assertTrue(parse("Time,Temperature\n13/01/2026,20\n01/13/2026,20\n").error.contains("mix"));
    }

    @Test
    public void fahrenheitColumnsAreConverted() throws IOException {
        LoggerCsv.Result r = parse("Time,Temp (°F),Water temp F,Temperature~2026-12-20 10:00,68,59,20~".replace("~", "\n"));
        assertEquals(2, r.fahrenheit.size());
        assertEquals(20.0, r.readings.get(0).value, 1e-9);         // 68 °F
        assertEquals(15.0, r.readings.get(1).value, 1e-9);         // 59 °F
        assertEquals(EnvMetric.WATER_TEMP, r.readings.get(1).metric);
        assertTrue(LoggerCsv.parse(new StringReader("Time,Temp (°F)~2026-12-20 10:00,200~".replace("~", "\n")), 7, TODAY)
                .problems.get(0).contains("outside"));              // 93 °C is out of range
    }
}
