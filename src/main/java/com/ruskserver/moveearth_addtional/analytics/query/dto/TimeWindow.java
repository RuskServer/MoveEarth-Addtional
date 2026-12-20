package com.ruskserver.moveearth_addtional.analytics.query.dto;

/**
 * 集計対象の窓期間（時間枠）
 */
public enum TimeWindow {
    DAY_1("1day", 86400L),
    DAYS_7("7days", 7 * 86400L),
    DAYS_30("30days", 30 * 86400L),
    ALL_TIME("all_time", Long.MAX_VALUE);

    private final String id;
    private final long seconds;

    TimeWindow(String id, long seconds) {
        this.id = id;
        this.seconds = seconds;
    }

    public static TimeWindow parse(String val) {
        if (val == null) return TimeWindow.DAYS_7;
        return switch (val.toLowerCase(java.util.Locale.ROOT)) {
            case "1d", "1day", "24h" -> TimeWindow.DAY_1;
            case "30d", "30days" -> TimeWindow.DAYS_30;
            case "all", "all_time" -> TimeWindow.ALL_TIME;
            default -> TimeWindow.DAYS_7;
        };
    }

    public String getId() {
        return id;
    }

    public long getSeconds() {
        return seconds;
    }

    /**
     * 現在時刻（エポック秒）から起算した窓期間の開始エポック秒を計算
     */
    public long getStartEpochSec(long currentEpochSec) {
        if (this == ALL_TIME) {
            return 0L;
        }
        return Math.max(0L, currentEpochSec - seconds);
    }
}
