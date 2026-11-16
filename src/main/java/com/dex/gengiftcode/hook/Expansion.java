package com.dex.gengiftcode.hook;

import com.dex.gengiftcode.GenGiftCodePlugin;
import com.dex.gengiftcode.code.GiftCode;
import com.dex.gengiftcode.milestone.Milestone;
import com.dex.gengiftcode.milestone.MilestoneService;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;

/**
 * {@code %gengiftcode_online%}, {@code _milestone_target%}, {@code _milestone_code%} ({@code ********} while hidden),
 * {@code _milestone_uses_left%}, {@code _milestone_shown%} (true / false), {@code _redeemed%} (codes the player used).
 * Values are what the bossbar shows (updated every second on the main thread).
 */
public final class Expansion extends PlaceholderExpansion {

    private final GenGiftCodePlugin plugin;

    public Expansion(GenGiftCodePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getIdentifier() {
        return "gengiftcode";
    }

    @Override
    public String getAuthor() {
        return "Dex";
    }

    @Override
    public String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, String params) {
        try {
            return value(player, params);
        } catch (RuntimeException e) {
            // read from another thread (TAB) while the main thread changed something: next refresh is fine
            return "";
        }
    }

    private String value(OfflinePlayer player, String params) {
        MilestoneService ms = plugin.milestones();
        Milestone m = ms.current();
        GiftCode c = m == null ? null : plugin.codes().get(m.code());
        return switch (params.toLowerCase(java.util.Locale.ROOT)) {
            case "online" -> String.valueOf(ms.online());
            case "milestone_target" -> m == null ? "" : String.valueOf(m.players());
            case "milestone_code" -> m == null ? "" : ms.shown() ? m.code() : MilestoneService.MASK;
            case "milestone_uses_left" -> c == null ? "" : ms.usesLeft(c);
            case "milestone_shown" -> String.valueOf(ms.shown());
            case "redeemed" -> player == null ? "0" : String.valueOf(plugin.ledger().codesOf(player.getUniqueId()));
            default -> null;
        };
    }
}
