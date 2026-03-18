package com.disksight.util;

public class SizeFormatter {

    private SizeFormatter() {}

    private static final String[] UNITS = {"B", "KB", "MB", "GB", "TB"};

    public static String format(long bytes) {
        if (bytes < 0) return "0 B";
        if (bytes < 1024) return bytes + " B";

        double size = bytes;
        int unitIndex = 0;
        while (size >= 1024 && unitIndex < UNITS.length - 1) {
            size /= 1024;
            unitIndex++;
        }
        return String.format("%.2f %s", size, UNITS[unitIndex]);
    }

    public static String formatDelta(long bytes) {
        String prefix = bytes >= 0 ? "+" : "";
        return prefix + format(Math.abs(bytes));
    }
}
