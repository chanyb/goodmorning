package kr.co.kworks.goodmorning.utils;

import org.junit.Test;

import java.time.Instant;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

import static org.junit.Assert.assertEquals;

public class CalendarHandlerTest {
    @Test
    public void timestampsUseExplicitTimeZonesAndCalendar() {
        TimeZone originalZone = TimeZone.getDefault();
        Locale originalFormatLocale = Locale.getDefault(Locale.Category.FORMAT);
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"));
            Locale.setDefault(Locale.Category.FORMAT, Locale.forLanguageTag("th-TH"));

            CalendarHandler handler = new CalendarHandler();
            String utcTimestamp = "2026-12-03T18:30:00Z";
            long timestamp = Instant.parse(utcTimestamp).toEpochMilli();

            assertEquals("20261204033000", handler.getDatetimeStringFromTimeMillis(timestamp));
            assertEquals(timestamp, handler.convertToCalendar("20261204033000").getTimeInMillis());

            Calendar utc = handler.convertCalendarFromUtcTimeString(utcTimestamp);
            assertEquals("UTC", utc.getTimeZone().getID());
            assertEquals("20261203183000", handler.convertToStringDatetime(utc));
        } finally {
            TimeZone.setDefault(originalZone);
            Locale.setDefault(Locale.Category.FORMAT, originalFormatLocale);
        }
    }
}
