package com.disksight.util;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public class TimeFormatter {

    private TimeFormatter() {}

    private static final DateTimeFormatter DATETIME_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter SNAPSHOT_ID_FMT =
            DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    public static String format(long epochMillis) {
        if (epochMillis <= 0) return "-";
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneId.systemDefault())
                .format(DATETIME_FMT);
    }

    public static String formatDate(long epochMillis) {
        if (epochMillis <= 0) return "-";
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneId.systemDefault())
                .format(DATE_FMT);
    }

    public static String snapshotId() {
        return "scan_" + LocalDateTime.now().format(SNAPSHOT_ID_FMT);
    }
}
