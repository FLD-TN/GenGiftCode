package com.dex.gengiftcode.milestone;

/**
 * One online milestone of milestones.yml: when {@code players} are online the code {@code code} shows on the bossbar.
 *
 * @param expireAfterReveal minutes after the code first showed, 0 = the code's own expiry only
 */
public record Milestone(String id, int players, String code, String color, String revealedColor,
                        int expireAfterReveal) {

    public Milestone withPlayers(int p) {
        return new Milestone(id, Math.max(1, p), code, color, revealedColor, expireAfterReveal);
    }

    public Milestone withCode(String c) {
        return new Milestone(id, players, c, color, revealedColor, expireAfterReveal);
    }

    public Milestone withColor(String c) {
        return new Milestone(id, players, code, c, revealedColor, expireAfterReveal);
    }

    public Milestone withRevealedColor(String c) {
        return new Milestone(id, players, code, color, c, expireAfterReveal);
    }

    public Milestone withExpireAfterReveal(int m) {
        return new Milestone(id, players, code, color, revealedColor, Math.max(0, m));
    }
}
