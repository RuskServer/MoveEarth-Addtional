package com.ruskserver.moveearth_addtional.client;

import org.junit.jupiter.api.Test;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class S2UpkeepDeadlineTest {
    private static long at(String time) { return Instant.parse(time).toEpochMilli(); }

    @Test void showsTodayAndTomorrowInJapanTimeRegardlessOfDefaultTimezone() {
        long received = at("2026-11-15T10:00:00Z"); // 19:00 JST
        var today = S2UpkeepDeadline.describe(received, 3 * 3_600_000L, received);
        assertEquals("today", today.dayKey());
        assertEquals("22:00", today.time());
        assertTrue(today.duringOpening());
        var tomorrow = S2UpkeepDeadline.describe(received, 24 * 3_600_000L, received);
        assertEquals("tomorrow", tomorrow.dayKey());
        assertEquals("19:00", tomorrow.time());
        assertTrue(tomorrow.duringOpening());
    }

    @Test void deadlineDoesNotMoveWithRenderingAndClosedHoursAreNotDeferred() {
        long received = at("2026-11-15T13:00:00Z"); // 22:00 JST
        var due = S2UpkeepDeadline.describe(received, 3 * 3_600_000L, received + 60_000L);
        assertEquals("tomorrow", due.dayKey());
        assertEquals("01:00", due.time());
        assertFalse(due.duringOpening());
        assertEquals(179, due.minutes());
        var later = S2UpkeepDeadline.describe(received, 3 * 3_600_000L, received + 120_000L);
        assertEquals(due.time(), later.time());
        assertEquals(178, later.minutes());
    }

    @Test void exactClosingBoundaryAndNewYearUseActualCalendarDates() {
        long received = at("2026-12-31T13:00:00Z");
        var closed = S2UpkeepDeadline.describe(received, 3_600_000, received);
        assertEquals("23:00", closed.time());
        assertFalse(closed.duringOpening());
        var nextYear = S2UpkeepDeadline.describe(received, 48 * 3_600_000L, received);
        assertEquals("date", nextYear.dayKey());
        assertEquals("2027/01/02", nextYear.date());
        assertTrue(S2UpkeepDeadline.describe(received, -1, received).reached());
    }
}
