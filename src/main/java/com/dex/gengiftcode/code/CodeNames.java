package com.dex.gengiftcode.code;

import java.security.SecureRandom;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** What a code may be called; random suffixes for codes made in bulk. */
public final class CodeNames {

    private static final Pattern VALID = Pattern.compile("[A-Za-z0-9_-]{1,32}");
    /** Words of /giftcode itself. */
    public static final List<String> RESERVED = List.of("list", "danhsach", "help");
    private static final String CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private CodeNames() {
    }

    public enum Problem { OK, INVALID, RESERVED, TAKEN }

    /**
     * Whether {@code name} can be a new code: letters, digits, {@code _ -}, at most 32; not a word of /giftcode; no code
     * with the same letters in another case (players would mix them up).
     */
    public static Problem check(String name, Collection<String> existing) {
        if (name == null || !VALID.matcher(name).matches()) return Problem.INVALID;
        String low = name.toLowerCase(Locale.ROOT);
        if (RESERVED.contains(low)) return Problem.RESERVED;
        for (String e : existing) if (e.equalsIgnoreCase(name)) return Problem.TAKEN;
        return Problem.OK;
    }

    /** {@code root} + 8 random letters / digits (no 0 O 1 l I, easy to read). */
    public static String random(String root) {
        StringBuilder b = new StringBuilder(root);
        for (int i = 0; i < 8; i++) b.append(CHARS.charAt(RANDOM.nextInt(CHARS.length())));
        return b.toString();
    }
}
