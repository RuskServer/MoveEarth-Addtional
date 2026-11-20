package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.ServerSchedule;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

/** Projects the existing relative server snapshot onto JST once, without moving its deadline each frame. */
final class S2UpkeepDeadline {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    private S2UpkeepDeadline() { }

    static View describe(long receivedAt, long remainingMillis, long now) {
        var due = Instant.ofEpochMilli(Math.addExact(receivedAt, remainingMillis)).atZone(ServerSchedule.ZONE);
        var today = Instant.ofEpochMilli(now).atZone(ServerSchedule.ZONE).toLocalDate();
        long days = ChronoUnit.DAYS.between(today, due.toLocalDate());
        String dayKey = days == 0 ? "today" : days == 1 ? "tomorrow" : "date";
        long left = Math.max(0, due.toInstant().toEpochMilli() - now);
        long minutes = left / 60_000 + (left % 60_000 == 0 ? 0 : 1);
        return new View(dayKey, DATE.format(due), TIME.format(due), ServerSchedule.isOpenHour(due.getHour()),
                minutes, due.toInstant().toEpochMilli() <= now);
    }

    record View(String dayKey, String date, String time, boolean duringOpening, long minutes, boolean reached) { }
}
