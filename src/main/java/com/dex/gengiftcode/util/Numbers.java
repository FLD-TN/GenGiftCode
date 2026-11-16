package com.dex.gengiftcode.util;

/** {@code 1.250}: dot thousands like the rest of the server. */
public final class Numbers {

    private Numbers() {
    }

    public static String format(long n) {
        String s = Long.toString(Math.abs(n));
        StringBuilder out = new StringBuilder();
        int c = 0;
        for (int i = s.length() - 1; i >= 0; i--) {
            out.append(s.charAt(i));
            if (++c % 3 == 0 && i > 0) out.append('.');
        }
        if (n < 0) out.append('-');
        return out.reverse().toString();
    }

    /** Parses an int; {@code fallback} when it is not one. */
    public static int parse(String s, int fallback) {
        try {
            return Integer.parseInt(s.trim().replace(".", ""));
        } catch (NumberFormatException | NullPointerException e) {
            return fallback;
        }
    }
}
