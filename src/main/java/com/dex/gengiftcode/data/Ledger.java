package com.dex.gengiftcode.data;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Uses of every code, in memory (filled from the database at start). Checking and reserving a use happen in the same
 * main-thread step, so spamming {@code /giftcode} can never redeem twice or go over a limit.
 */
public final class Ledger {

    private static final class Counts {
        int total;
        final Map<UUID, Integer> players = new HashMap<>();
        final Map<String, Integer> ips = new HashMap<>();
    }

    private final Map<String, Counts> byCode = new HashMap<>();

    public int total(String code) {
        Counts c = byCode.get(code);
        return c == null ? 0 : c.total;
    }

    public int of(String code, UUID player) {
        Counts c = byCode.get(code);
        return c == null ? 0 : c.players.getOrDefault(player, 0);
    }

    public int ofIp(String code, String ip) {
        Counts c = byCode.get(code);
        return c == null || ip == null ? 0 : c.ips.getOrDefault(ip, 0);
    }

    public void add(String code, UUID player, String ip) {
        Counts c = byCode.computeIfAbsent(code, k -> new Counts());
        c.total++;
        if (player != null) c.players.merge(player, 1, Integer::sum);
        if (ip != null && !ip.isEmpty()) c.ips.merge(ip, 1, Integer::sum);
    }

    public void clear(String code) {
        byCode.remove(code);
    }

    public void rename(String from, String to) {
        Counts c = byCode.remove(from);
        if (c != null) byCode.put(to, c);
    }

    /** How many different codes a player redeemed. */
    public int codesOf(UUID player) {
        int n = 0;
        for (Counts c : byCode.values()) if (c.players.containsKey(player)) n++;
        return n;
    }

    public void reset() {
        byCode.clear();
    }
}
