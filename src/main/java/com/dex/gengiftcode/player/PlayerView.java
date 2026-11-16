package com.dex.gengiftcode.player;

import com.dex.gengiftcode.GenGiftCodePlugin;
import com.dex.gengiftcode.code.GiftCode;
import com.dex.gengiftcode.code.RedeemRules;
import com.dex.gengiftcode.code.RedeemService;
import com.dex.gengiftcode.config.Yaml;
import com.dex.gengiftcode.gui.Icons;
import com.dex.gengiftcode.milestone.Milestone;
import com.dex.gengiftcode.milestone.MilestoneService;
import com.dex.gengiftcode.util.Numbers;
import com.dex.gengiftcode.util.Times;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * What a player sees of the codes, the same in {@code /giftcode list}, the player menu and the GenCore tab:
 * open codes (enabled, started, not expired, uses left, {@code listed}, permission held), the current milestone
 * code ({@code ********} while hidden; later milestones not shown), and "Đã nhập" for codes the player used up.
 * Icons come from gui.yml {@code player.*}.
 */
public final class PlayerView {

    /** One code of the list. */
    public record Entry(GiftCode code, boolean milestone, boolean hidden, boolean redeemed) {
        public String shown() {
            return hidden ? MilestoneService.MASK : code.name();
        }
    }

    private final GenGiftCodePlugin plugin;

    public PlayerView(GenGiftCodePlugin plugin) {
        this.plugin = plugin;
    }

    public List<Entry> entries(Player p) {
        long now = System.currentTimeMillis();
        List<Entry> out = new ArrayList<>();
        MilestoneService ms = plugin.milestones();
        Milestone cur = ms.current();
        GiftCode mc = cur == null ? null : plugin.codes().get(cur.code());
        if (mc != null && visible(p, mc, now, true)) {
            out.add(new Entry(mc, true, !ms.shown(), redeemed(p, mc)));
        }
        for (GiftCode c : plugin.codes().all()) {
            if (c == mc || !c.listed) continue;
            if (ms.gate(c.name()) != RedeemRules.Gate.NONE) continue;
            if (!visible(p, c, now, false)) continue;
            out.add(new Entry(c, false, false, redeemed(p, c)));
        }
        return out;
    }

    private boolean visible(Player p, GiftCode c, long now, boolean milestone) {
        RedeemRules.Status s = RedeemRules.status(c, now, plugin.milestones().expiry(c), plugin.ledger().total(c.name()));
        if (s != RedeemRules.Status.ACTIVE) return false;
        return !c.hasPermission() || p.hasPermission(c.permission);
    }

    private boolean redeemed(Player p, GiftCode c) {
        return c.playerMaxUses >= 0 && plugin.ledger().of(c.name(), p.getUniqueId()) >= c.playerMaxUses;
    }

    private Yaml gui() {
        return plugin.gui();
    }

    public String expiryText(GiftCode c) {
        long exp = plugin.milestones().expiry(c);
        if (exp <= 0) return plugin.messages().raw("never");
        return Times.left(exp - System.currentTimeMillis());
    }

    /** The icon of a code in the player menu / tab. */
    public ItemStack icon(Player p, Entry e) {
        GiftCode c = e.code();
        String key = e.redeemed() ? "player.code-redeemed" : e.milestone() ? "player.code-milestone" : "player.code";
        List<String> cond = new ArrayList<>();
        if (c.requiredPlaytime > 0) {
            long have = RedeemService.playMinutes(p);
            cond.add(gui().str(have >= c.requiredPlaytime ? "player.condition-playtime-ok" : "player.condition-playtime",
                    "").replace("%need%", Times.minutes(c.requiredPlaytime)).replace("%have%", Times.minutes(have)));
        }
        if (c.playerMaxUses > 1) {
            cond.add(gui().str("player.condition-uses", "").replace("%used%",
                    String.valueOf(plugin.ledger().of(c.name(), p.getUniqueId()))).replace("%max%",
                    String.valueOf(c.playerMaxUses)));
        }
        Milestone m = e.milestone() ? plugin.milestones().current() : null;
        return Icons.of(gui(), key, e.milestone() ? Material.CLOCK : Material.NAME_TAG, "%conditions%", cond,
                "code", e.shown(), "left", plugin.milestones().usesLeft(c), "expiry", expiryText(c),
                "target", m == null ? "" : Numbers.format(m.players()),
                "online", Numbers.format(plugin.milestones().online()));
    }

    public ItemStack milestoneIcon() {
        MilestoneService ms = plugin.milestones();
        Milestone m = ms.current();
        if (m == null) return Icons.of(gui(), "player.milestone-none", Material.CLOCK);
        GiftCode c = plugin.codes().get(m.code());
        String key = ms.shown() ? "player.milestone-shown" : "player.milestone-waiting";
        int need = Math.max(0, m.players() - ms.online());
        return Icons.of(gui(), key, Material.CLOCK, "online", Numbers.format(ms.online()),
                "target", Numbers.format(m.players()), "need", Numbers.format(need),
                "code", ms.shown() ? m.code() : MilestoneService.MASK,
                "left", c == null ? "?" : ms.usesLeft(c));
    }

    public ItemStack guideIcon() {
        return Icons.of(gui(), "player.guide", Material.BOOK);
    }

    public ItemStack inputIcon() {
        return Icons.of(gui(), "player.input", Material.WRITABLE_BOOK);
    }

    public ItemStack emptyIcon() {
        return Icons.of(gui(), "player.empty", Material.BARRIER);
    }

    public ItemStack infoIcon(Player p) {
        ItemStack i = Icons.of(gui(), "player.info", Material.PLAYER_HEAD, "player", p.getName(),
                "playtime", Times.minutes(RedeemService.playMinutes(p)),
                "redeemed", Numbers.format(plugin.ledger().codesOf(p.getUniqueId())));
        return Icons.head(i, p);
    }

    /** The "Nhập mã" button: type the code in chat. */
    public void askCode(Player p) {
        plugin.input().ask(p, "input.code", text -> plugin.redeem().redeem(p, text.split(" ")[0]), () -> {
        });
    }

    /** {@code /giftcode list}: one clickable line per code. */
    public void sendList(Player p) {
        List<Entry> list = entries(p);
        if (list.isEmpty()) {
            plugin.messages().send(p, "list.empty");
            return;
        }
        plugin.messages().send(p, "list.header", "count", list.size());
        MilestoneService ms = plugin.milestones();
        for (Entry e : list) {
            GiftCode c = e.code();
            String key;
            if (e.redeemed()) key = "list.entry-redeemed";
            else if (e.milestone() && e.hidden()) key = "list.entry-milestone-hidden";
            else if (e.milestone()) key = "list.entry-milestone";
            else if (plugin.milestones().expiry(c) > 0) key = "list.entry";
            else key = "list.entry-no-expiry";
            Milestone m = e.milestone() ? ms.current() : null;
            String cmd = e.hidden() ? "/giftcode " : "/giftcode " + c.name();
            plugin.messages().sendSuggest(p, key, cmd, "code", e.shown(), "left", ms.usesLeft(c),
                    "max", c.maxUses < 0 ? plugin.messages().raw("unlimited") : Numbers.format(c.maxUses),
                    "time", expiryText(c), "online", Numbers.format(ms.online()),
                    "target", m == null ? "" : Numbers.format(m.players()));
        }
        plugin.messages().send(p, "list.footer");
    }
}
