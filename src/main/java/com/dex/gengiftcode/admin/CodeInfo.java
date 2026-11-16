package com.dex.gengiftcode.admin;

import com.dex.gengiftcode.GenGiftCodePlugin;
import com.dex.gengiftcode.code.GiftCode;
import com.dex.gengiftcode.code.RedeemRules;
import com.dex.gengiftcode.milestone.Milestone;
import com.dex.gengiftcode.util.Numbers;
import com.dex.gengiftcode.util.Times;

/** Placeholders of a code for admin icons and {@code /gca info}. */
public final class CodeInfo {

    private CodeInfo() {
    }

    public static RedeemRules.Status status(GenGiftCodePlugin plugin, GiftCode c) {
        return RedeemRules.status(c, System.currentTimeMillis(), plugin.milestones().expiry(c),
                plugin.ledger().total(c.name()));
    }

    /** gui.yml status key: the status, or MILESTONE for a running code of an online milestone. */
    public static String statusKey(GenGiftCodePlugin plugin, GiftCode c) {
        RedeemRules.Status s = status(plugin, c);
        if (s == RedeemRules.Status.ACTIVE && plugin.milestones().milestoneOf(c.name()) != null) return "MILESTONE";
        return s.name();
    }

    public static Object[] of(GenGiftCodePlugin plugin, GiftCode c) {
        String none = plugin.messages().raw("none");
        String unlimited = plugin.messages().raw("unlimited");
        String off = plugin.messages().raw("off");
        long exp = plugin.milestones().expiry(c);
        long now = System.currentTimeMillis();
        Milestone m = plugin.milestones().milestoneOf(c.name());
        String statusName = plugin.gui().str("status." + statusKey(plugin, c) + ".name", statusKey(plugin, c));
        return new Object[]{
                "code", c.name(),
                "status", statusName,
                "enabled", plugin.messages().raw(c.enabled ? "yes" : "no"),
                "used", Numbers.format(plugin.ledger().total(c.name())),
                "max", c.maxUses < 0 ? unlimited : Numbers.format(c.maxUses),
                "player_max", c.playerMaxUses < 0 ? unlimited : Numbers.format(c.playerMaxUses),
                "ip_max", c.ipMaxUses <= 0 ? off : Numbers.format(c.ipMaxUses),
                "playtime", c.requiredPlaytime <= 0 ? off : Times.minutes(c.requiredPlaytime),
                "permission", c.hasPermission() ? c.permission : none,
                "start", c.start <= 0 ? plugin.messages().raw("now") : Times.show(c.start, plugin.dates()),
                "expiry", exp <= 0 ? plugin.messages().raw("never") : Times.show(exp, plugin.dates()),
                "expiry_left", exp <= 0 ? plugin.messages().raw("never")
                        : exp <= now ? plugin.messages().raw("ended") : Times.left(exp - now),
                "listed", plugin.messages().raw(c.listed ? "yes" : "no"),
                "items", c.items.size(),
                "commands", c.commands.size(),
                "messages", c.messages.size(),
                "milestone", m == null ? none : plugin.messages().raw("milestone-of", "target", Numbers.format(m.players()))
        };
    }
}
