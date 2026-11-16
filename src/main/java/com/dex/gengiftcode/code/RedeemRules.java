package com.dex.gengiftcode.code;

/**
 * The checks of a redeem, in order (no server needed, so it is tested): enabled, open, not expired, milestone gate,
 * permission, playtime, total uses, the player's uses, the IP's uses.
 */
public final class RedeemRules {

    private RedeemRules() {
    }

    public enum Gate {
        /** Not a code of an online milestone. */
        NONE,
        /** The current milestone, and its target was reached at least once. */
        OPEN,
        /** A milestone code that is not playable yet (not the current milestone, or the target never reached). */
        LOCKED
    }

    public enum Result {
        OK, DISABLED, NOT_STARTED, EXPIRED, MILESTONE_LOCKED, NO_PERMISSION, PLAYTIME, EXHAUSTED, PLAYER_LIMIT, IP_LIMIT
    }

    /**
     * @param expiry       the code's expiry, or earlier when its milestone ends it (0 = never)
     * @param playMinutes  the player's playtime in minutes
     * @param used         uses of the code so far
     * @param usedByPlayer uses by this player
     * @param usedByIp     uses from this player's IP
     */
    public record Context(long now, long expiry, Gate gate, boolean permitted, long playMinutes, int used,
                          int usedByPlayer, int usedByIp) {
    }

    public static Result check(GiftCode c, Context x) {
        if (!c.enabled) return Result.DISABLED;
        if (c.start > 0 && x.now() < c.start) return Result.NOT_STARTED;
        if (x.expiry() > 0 && x.now() >= x.expiry()) return Result.EXPIRED;
        if (x.gate() == Gate.LOCKED) return Result.MILESTONE_LOCKED;
        if (c.hasPermission() && !x.permitted()) return Result.NO_PERMISSION;
        if (c.requiredPlaytime > 0 && x.playMinutes() < c.requiredPlaytime) return Result.PLAYTIME;
        if (c.maxUses >= 0 && x.used() >= c.maxUses) return Result.EXHAUSTED;
        if (c.playerMaxUses >= 0 && x.usedByPlayer() >= c.playerMaxUses) return Result.PLAYER_LIMIT;
        if (c.ipMaxUses > 0 && x.usedByIp() >= c.ipMaxUses) return Result.IP_LIMIT;
        return Result.OK;
    }

    /** Status of a code for menus and lists. */
    public enum Status { ACTIVE, DISABLED, NOT_STARTED, EXPIRED, EXHAUSTED }

    public static Status status(GiftCode c, long now, long expiry, int used) {
        if (!c.enabled) return Status.DISABLED;
        if (expiry > 0 && now >= expiry) return Status.EXPIRED;
        if (c.maxUses >= 0 && used >= c.maxUses) return Status.EXHAUSTED;
        if (c.start > 0 && now < c.start) return Status.NOT_STARTED;
        return Status.ACTIVE;
    }
}
