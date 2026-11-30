package com.dex.gengiftcode.code;

import com.dex.gengiftcode.GenGiftCodePlugin;
import com.dex.gengiftcode.code.RedeemRules.Result;
import com.dex.gengiftcode.data.Database;
import com.dex.gengiftcode.hook.Papi;
import com.dex.gengiftcode.milestone.Milestone;
import com.dex.gengiftcode.util.Numbers;
import com.dex.gengiftcode.util.Text;
import com.dex.gengiftcode.util.Times;
import org.bukkit.Bukkit;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.net.InetSocketAddress;
import java.util.Map;

/**
 * Redeeming: every check and the use are one main-thread step (spam-proof), then rewards: items (what does not fit
 * drops at the player's feet), console commands, messages.
 */
public final class RedeemService {

    private final GenGiftCodePlugin plugin;

    public RedeemService(GenGiftCodePlugin plugin) {
        this.plugin = plugin;
    }

    /** Play time in seconds from GenPlayTime (set when GenCore is there), -1 = it has none. */
    public static volatile java.util.function.ToLongFunction<Player> playSeconds;

    /** Minutes played: GenPlayTime's play time (no AFK, this season) when installed, else the vanilla statistic. */
    public static long playMinutes(Player p) {
        java.util.function.ToLongFunction<Player> f = playSeconds;
        if (f != null) {
            try {
                long s = f.applyAsLong(p);
                if (s >= 0) return s / 60;
            } catch (Throwable ignored) {
                // vanilla below
            }
        }
        try {
            return p.getStatistic(Statistic.PLAY_ONE_MINUTE) / 1200L;
        } catch (Throwable t) {
            return 0;
        }
    }

    static boolean loopback(Player p) {
        InetSocketAddress a = p.getAddress();
        return a == null || a.getAddress() == null || a.getAddress().isLoopbackAddress();
    }

    public static String ip(Player p) {
        InetSocketAddress a = p.getAddress();
        return a == null || a.getAddress() == null ? "" : a.getAddress().getHostAddress();
    }

    /** The context of a redeem by {@code p} now. */
    public RedeemRules.Context context(Player p, GiftCode c) {
        String name = c.name();
        return new RedeemRules.Context(System.currentTimeMillis(), plugin.milestones().expiry(c),
                plugin.milestones().gate(name), !c.hasPermission() || p.hasPermission(c.permission),
                playMinutes(p), plugin.ledger().total(name), plugin.ledger().of(name, p.getUniqueId()),
                // a proxy without IP forwarding (every player 127.0.0.1) never blocks the whole server
                loopback(p) ? 0 : plugin.ledger().ofIp(name, ip(p)));
    }

    /** {@code /giftcode <input>}: exact name only. */
    public void redeem(Player p, String input) {
        GiftCode c = plugin.codes().get(input);
        if (c == null) {
            plugin.messages().send(p, "redeem.not-found", "code", input);
            plugin.sounds().play(p, "error");
            return;
        }
        RedeemRules.Context x = context(p, c);
        Result r = RedeemRules.check(c, x);
        if (r != Result.OK) {
            fail(p, c, r, x);
            plugin.sounds().play(p, "error");
            return;
        }
        // reserve the use now (same tick as the checks)
        String ip = ip(p);
        plugin.ledger().add(c.name(), p.getUniqueId(), ip);
        plugin.db().insert(new Database.Redeem(c.name(), p.getUniqueId(), p.getName(), ip, x.now()));
        give(p, c);
        if (c.messages.isEmpty()) plugin.messages().send(p, "redeem.success", "code", c.name());
        plugin.sounds().play(p, "redeem");
        plugin.milestones().refresh();
    }

    private void fail(Player p, GiftCode c, Result r, RedeemRules.Context x) {
        String code = c.name();
        switch (r) {
            case DISABLED -> plugin.messages().send(p, "redeem.disabled", "code", code);
            case NOT_STARTED -> plugin.messages().send(p, "redeem.not-started", "code", code,
                    "time", Times.left(c.start - x.now()));
            case EXPIRED -> plugin.messages().send(p, "redeem.expired", "code", code);
            case MILESTONE_LOCKED -> {
                Milestone m = plugin.milestones().milestoneOf(code);
                plugin.messages().send(p, "redeem.milestone-locked", "code", code,
                        "target", m == null ? "?" : Numbers.format(m.players()));
            }
            case NO_PERMISSION -> plugin.messages().send(p, "redeem.no-permission", "code", code);
            case PLAYTIME -> plugin.messages().send(p, "redeem.playtime", "code", code,
                    "need", Times.minutes(c.requiredPlaytime), "have", Times.minutes(x.playMinutes()));
            case EXHAUSTED -> plugin.messages().send(p, "redeem.exhausted", "code", code);
            case PLAYER_LIMIT -> plugin.messages().send(p, c.playerMaxUses <= 1 ? "redeem.already" : "redeem.player-limit",
                    "code", code, "max", c.playerMaxUses);
            case IP_LIMIT -> plugin.messages().send(p, "redeem.ip-limit", "code", code, "max", c.ipMaxUses);
            default -> {
            }
        }
    }

    /** Rewards of a code with no check and no use counted ({@code /gca assign}, like GiftCode24). */
    public void give(Player p, GiftCode c) {
        int dropped = 0;
        for (ItemStack i : c.items) {
            if (i == null || i.getType().isAir()) continue;
            Map<Integer, ItemStack> left = p.getInventory().addItem(i.clone());
            for (ItemStack l : left.values()) {
                p.getWorld().dropItem(p.getLocation(), l).setPickupDelay(0);
                dropped += l.getAmount();
            }
        }
        for (String cmd : c.commands) {
            String line = fill(p, c, cmd).trim();
            if (line.startsWith("/")) line = line.substring(1);
            if (line.isEmpty()) continue;
            try {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), line);
            } catch (Exception e) {
                plugin.getLogger().warning("Code " + c.name() + ": command '" + line + "' failed: " + e.getMessage());
            }
        }
        for (String m : c.messages) p.sendMessage(Text.color(fill(p, c, m)));
        if (dropped > 0) plugin.messages().send(p, "redeem.items-dropped", "count", dropped);
    }

    private static String fill(Player p, GiftCode c, String s) {
        String out = s.replace("%player%", p.getName()).replace("%uuid%", p.getUniqueId().toString())
                .replace("%code%", c.name());
        return Papi.apply(p, out);
    }
}
