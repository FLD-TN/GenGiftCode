package com.dex.gengiftcode.admin;

import com.dex.gengiftcode.GenGiftCodePlugin;
import com.dex.gengiftcode.code.GiftCode;
import com.dex.gengiftcode.gui.Icons;
import com.dex.gengiftcode.gui.Menu;
import com.dex.gengiftcode.milestone.Milestone;
import com.dex.gengiftcode.milestone.MilestoneService;
import com.dex.gengiftcode.util.Numbers;
import com.dex.gengiftcode.util.Times;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * {@code /gca milestone} ({@code admin-milestones.layout}): T on / off, M milestones in run order (left edit, right up,
 * shift + left down, shift + right delete), A add, K end the current one now, B back, &lt; &gt; pages.
 */
public final class MilestoneMenu extends Menu {

    private final Menu back;
    private int page;

    public MilestoneMenu(GenGiftCodePlugin plugin, Player viewer, Menu back) {
        super(plugin, viewer, "admin-milestones");
        this.back = back;
    }

    @Override
    protected Menu parent() {
        return back;
    }

    @Override
    protected void draw() {
        MilestoneService ms = plugin.milestones();
        button('T', ms.enabled() ? "toggle-on" : "toggle-off", ms.enabled() ? Material.LIME_DYE : Material.GRAY_DYE,
                c -> {
                    ms.setEnabled(!ms.enabled());
                    redraw();
                }, "online", Numbers.format(ms.online()));
        List<Milestone> list = ms.list();
        int[] slots = layout.all('M');
        int pages = pages(list.size(), slots.length);
        page = Math.max(0, Math.min(page, pages - 1));
        if (list.isEmpty()) set(layout.middle('M'), Icons.of(gui(), path + ".empty", Material.BARRIER), null);
        Milestone cur = ms.current();
        for (int i = 0; i < slots.length; i++) {
            int idx = page * slots.length + i;
            if (idx >= list.size()) break;
            Milestone m = list.get(idx);
            String state = cur != null && cur.id().equals(m.id()) ? (ms.shown() ? "SHOWN" : "CURRENT")
                    : ms.done(m.id()) ? "DONE" : "WAITING";
            set(slots[i], icon(m, state, idx + 1), c -> {
                switch (c) {
                    case LEFT -> go(new MilestoneEditMenu(plugin, viewer, m.id(), this));
                    case RIGHT -> {
                        ms.move(m.id(), -1);
                        redraw();
                    }
                    case SHIFT_LEFT -> {
                        ms.move(m.id(), 1);
                        redraw();
                    }
                    case SHIFT_RIGHT -> go(new ConfirmMenu(plugin, viewer,
                            plugin.messages().raw("action.delete-milestone", "target", Numbers.format(m.players())),
                            () -> ms.remove(m.id()), this));
                    default -> {
                    }
                }
            });
        }
        arrows(page, pages, p -> {
            page = p;
            redraw();
        });
        button('A', "add", Material.EMERALD, c -> ask("input.milestone-add", text -> {
            String[] w = text.trim().split("\\s+");
            int players = w.length > 0 ? Numbers.parse(w[0], -1) : -1;
            if (players <= 0 || w.length < 2) {
                plugin.messages().send(viewer, "admin.milestone-usage");
                return;
            }
            GiftCode code = plugin.codes().find(w[1]);
            if (code == null) {
                plugin.messages().send(viewer, "admin.not-found", "code", w[1]);
                return;
            }
            ms.add(players, code.name());
            plugin.messages().send(viewer, "admin.milestone-added", "target", Numbers.format(players), "code", code.name());
        }, this));
        button('K', "skip", Material.SHEARS, c -> {
            if (ms.current() == null) {
                plugin.messages().send(viewer, "admin.milestone-none");
                return;
            }
            go(new ConfirmMenu(plugin, viewer, plugin.messages().raw("action.skip-milestone",
                    "target", Numbers.format(ms.current().players())), ms::skipCurrent, this));
        });
        button('B', "back", Material.ARROW, c -> back());
    }

    private org.bukkit.inventory.ItemStack icon(Milestone m, String state, int number) {
        MilestoneService ms = plugin.milestones();
        GiftCode c = plugin.codes().get(m.code());
        long first = ms.firstRevealOf(m.id());
        Material mat = Icons.material(gui().str(path + ".states." + state + ".material", ""), Material.CLOCK);
        return Icons.of(mat, gui().str(path + ".milestone.name", "%target%"), gui().list(path + ".milestone.lore"), false,
                "number", number, "target", Numbers.format(m.players()), "code", m.code(),
                "state", gui().str(path + ".states." + state + ".name", state),
                "left", c == null ? plugin.messages().raw("code-missing") : ms.usesLeft(c),
                "first", first <= 0 ? plugin.messages().raw("never-shown") : Times.show(first, plugin.dates()),
                "expire", m.expireAfterReveal() <= 0 ? plugin.messages().raw("off") : Times.minutes(m.expireAfterReveal()),
                "color", m.color(), "revealed_color", m.revealedColor());
    }
}
