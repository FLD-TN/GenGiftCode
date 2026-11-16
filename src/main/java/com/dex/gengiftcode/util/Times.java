package com.dex.gengiftcode.util;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dates of codes ({@code yyyy-MM-dd HH:mm} in the server's time zone), what admins type ({@code 7d}, {@code 12h30m},
 * {@code 2026-12-31 23:59}, {@code 31/12/2026 23:59}, {@code none}) and how long is left ({@code 2 ngày 3 giờ}).
 */
public final class Times {

    /** How dates are stored in codes.yml. */
    public static final DateTimeFormatter STORE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ROOT);
    private static final List<DateTimeFormatter> INPUT = List.of(
            STORE,
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT),
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT),
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm", Locale.ROOT),
            DateTimeFormatter.ofPattern("d/M/yyyy HH:mm", Locale.ROOT),
            DateTimeFormatter.ofPattern("d/M/yyyy H:mm", Locale.ROOT));
    private static final Pattern PART = Pattern.compile("(\\d+)\\s*(d|h|m|s|ngay|gio|phut|giay)");

    private static volatile ZoneId zone = ZoneId.systemDefault();
    private static volatile String[] units = {"ngày", "giờ", "phút", "giây"};

    private Times() {
    }

    public static void zone(ZoneId z) {
        zone = z;
    }

    public static ZoneId zone() {
        return zone;
    }

    /** Unit words of {@link #left} (config). */
    public static void units(String day, String hour, String minute, String second) {
        units = new String[]{day, hour, minute, second};
    }

    /** A stored / typed date; 0 = empty or {@code none}; -1 = unreadable. */
    public static long parseDate(String s) {
        if (s == null) return 0;
        String t = s.trim();
        if (t.isEmpty() || t.equalsIgnoreCase("none") || t.equalsIgnoreCase("khong")) return 0;
        for (DateTimeFormatter f : INPUT) {
            try {
                return LocalDateTime.parse(t, f).atZone(zone).toInstant().toEpochMilli();
            } catch (DateTimeParseException ignored) {
            }
        }
        return -1;
    }

    /**
     * What an admin typed for a start / expiry: a date, or a length from now ({@code 7d}, {@code 12h30m});
     * 0 = none, -1 = unreadable.
     */
    public static long parseInput(String s, long now) {
        if (s == null) return -1;
        String t = s.trim().toLowerCase(Locale.ROOT);
        if (t.isEmpty()) return -1;
        long len = parseLength(t);
        if (len > 0) return now + len;
        return parseDate(s);
    }

    /** {@code 1d2h30m10s} in milliseconds; 0 when it is not a length. */
    public static long parseLength(String s) {
        String t = s.trim().toLowerCase(Locale.ROOT).replace(" ", "");
        if (t.isEmpty()) return 0;
        Matcher m = PART.matcher(t);
        long total = 0;
        int end = 0;
        while (m.find()) {
            if (m.start() != end) return 0;
            end = m.end();
            long n = Long.parseLong(m.group(1));
            switch (m.group(2)) {
                case "d", "ngay" -> total += n * 86_400_000L;
                case "h", "gio" -> total += n * 3_600_000L;
                case "m", "phut" -> total += n * 60_000L;
                default -> total += n * 1000L;
            }
        }
        return end == t.length() ? total : 0;
    }

    /** A date for codes.yml ({@code ""} for 0). */
    public static String store(long ms) {
        if (ms <= 0) return "";
        return STORE.format(Instant.ofEpochMilli(ms).atZone(zone));
    }

    /** A date shown to players. */
    public static String show(long ms, DateTimeFormatter f) {
        if (ms <= 0) return "";
        return f.format(Instant.ofEpochMilli(ms).atZone(zone));
    }

    /** {@code 2 ngày 3 giờ}: the two biggest units, at least 1 giây. */
    public static String left(long ms) {
        long s = Math.max(1, (ms + 999) / 1000);
        long d = s / 86400, h = s % 86400 / 3600, m = s % 3600 / 60, sec = s % 60;
        long[] v = {d, h, m, sec};
        StringBuilder out = new StringBuilder();
        int shown = 0;
        for (int i = 0; i < 4 && shown < 2; i++) {
            if (v[i] == 0 && shown == 0) continue;
            if (v[i] == 0) break;
            if (out.length() > 0) out.append(' ');
            out.append(v[i]).append(' ').append(units[i]);
            shown++;
        }
        return out.toString();
    }

    /** Minutes as {@code 1 giờ 30 phút} / {@code 45 phút}. */
    public static String minutes(long minutes) {
        if (minutes <= 0) return "0 " + units[2];
        return left(minutes * 60_000L);
    }
}
