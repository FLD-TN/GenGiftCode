package com.dex.gengiftcode.admin;

import com.dex.gengiftcode.GenGiftCodePlugin;
import com.dex.gengiftcode.code.GiftCode;
import com.dex.gengiftcode.gui.Menu;
import com.dex.gengiftcode.milestone.Milestone;
import com.dex.gengiftcode.milestone.MilestoneService;
import com.dex.gengiftcode.util.Numbers;
import com.dex.gengiftcode.util.Times;
import org.bukkit.Material;
import org.bukkit.boss.BarColor;
import org.bukkit.entity.Player;

/**
 * One milestone ({@code admin-milestone-edit.layout}): N header, P players (left / right ±1, shift ±10, Q type),
 * C code, X minutes the code lasts after it first shows, O bar colour while hidden, R colour while shown,
 * Z run again (reopen), Y delete, B back.
 */
public final class MilestoneEditMenu extends Menu {

    private final String id;
    private final Menu back;

    public MilestoneEditMenu(GenGiftCodePlugin plugin, Player viewer, String id, Menu back) {
        super(plugin, viewer, "admin-milestone-edit");
        this.id = id;
        this.back = back;
    }

    @Override
    protected Menu parent() {
        return back;
    }

    @Override
    protected void draw() {
        MilestoneService ms = plugin.milestones();
        Milestone m = ms.find(id);
        if (m == null) {
            back();
            return;
        }
        GiftCode code = plugin.codes().get(m.code());
        Object[] kv = {"target", Numbers.format(m.players()), "code", m.code(), "players", m.players(),
                "left", code == null ? plugin.messages().raw("code-missing") : ms.usesLeft(code),
                "expire", m.expireAfterReveal() <= 0 ? plugin.messages().raw("off") : Times.minutes(m.expireAfterReveal()),
                "color", m.color(), "revealed_color", m.revealedColor(),
                "state", plugin.messages().raw(ms.done(id) ? "milestone-done" : "milestone-open")};
        button('N', "header", Material.CLOCK, null, kv);
        button('P', "players", Material.PLAYER_HEAD, c -> {
            int v = m.players();
            switch (c) {
                case LEFT -> v++;
                case RIGHT -> v--;
                case SHIFT_LEFT -> v += 10;
                case SHIFT_RIGHT -> v -= 10;
                case DROP, CONTROL_DROP -> {
                    ask("input.number", text -> {
                        int n = Numbers.parse(text, -1);
                        if (n <= 0) {
                            plugin.messages().send(viewer, "admin.bad-number", "input", text);
                            return;
                        }
                        update(m.withPlayers(n));
                    }, this);
                    return;
                }
                default -> {
                    return;
                }
            }
            update(m.withPlayers(v));
            redraw();
        }, kv);
        button('C', "code", Material.NAME_TAG, c -> ask("input.milestone-code", text -> {
            GiftCode g = plugin.codes().find(text.trim().split(" ")[0]);
            if (g == null) {
                plugin.messages().send(viewer, "admin.not-found", "code", text.trim());
                return;
            }
            Milestone now = ms.find(id);
            if (now != null) update(now.withCode(g.name()));
        }, this), kv);
        button('X', "expire", Material.RECOVERY_COMPASS, c -> {
            int v = m.expireAfterReveal();
            switch (c) {
                case LEFT -> v += 5;
                case RIGHT -> v -= 5;
                case SHIFT_LEFT -> v += 60;
                case SHIFT_RIGHT -> v -= 60;
                case DROP, CONTROL_DROP -> {
                    ask("input.minutes", text -> {
                        long len = Times.parseLength(text);
                        int n = len > 0 ? (int) (len / 60_000L) : Numbers.parse(text, -1);
                        if (n < 0) {
                            plugin.messages().send(viewer, "admin.bad-number", "input", text);
                            return;
                        }
                        Milestone now = ms.find(id);
                        if (now != null) update(now.withExpireAfterReveal(n));
                    }, this);
                    return;
                }
                default -> {
                    return;
                }
            }
            update(m.withExpireAfterReveal(v));
            redraw();
        }, kv);
        button('O', "color", Material.YELLOW_STAINED_GLASS, c -> {
            update(m.withColor(next(m.color(), c.isRightClick())));
            redraw();
        }, kv);
        button('R', "revealed-color", Material.LIME_STAINED_GLASS, c -> {
            update(m.withRevealedColor(next(m.revealedColor(), c.isRightClick())));
            redraw();
        }, kv);
        button('Z', "reopen", Material.SPYGLASS, c -> go(new ConfirmMenu(plugin, viewer,
                plugin.messages().raw("action.reopen-milestone", "target", Numbers.format(m.players())),
                () -> ms.reopen(id), this)), kv);
        button('Y', "delete", Material.BARRIER, c -> go(new ConfirmMenu(plugin, viewer,
                plugin.messages().raw("action.delete-milestone", "target", Numbers.format(m.players())),
                () -> ms.remove(id), back)), kv);
        button('B', "back", Material.ARROW, c -> back());
    }

    private void update(Milestone m) {
        plugin.milestones().update(m);
    }

    private static String next(String color, boolean backwards) {
        BarColor[] all = BarColor.values();
        BarColor now = MilestoneService.color(color, BarColor.YELLOW);
        int i = (now.ordinal() + (backwards ? all.length - 1 : 1)) % all.length;
        return all[i].name();
    }
}
