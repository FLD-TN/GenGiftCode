package com.dex.gengiftcode.admin;

import com.dex.gengiftcode.GenGiftCodePlugin;
import com.dex.gengiftcode.code.GiftCode;
import com.dex.gengiftcode.code.RedeemRules;
import com.dex.gengiftcode.gui.Icons;
import com.dex.gengiftcode.gui.Menu;
import com.dex.gengiftcode.util.Numbers;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code /gca}: every code (C), N new code, B bulk codes, F filter, M online milestones, R reload, &lt; &gt; pages.
 * Left click edits, right click turns on / off, shift + right click deletes (confirm).
 */
public final class CodeListMenu extends Menu {

    public enum Filter { ALL, RUNNING, ENDED }

    private int page;
    private Filter filter;

    public CodeListMenu(GenGiftCodePlugin plugin, Player viewer, int page, Filter filter) {
        super(plugin, viewer, "admin-list");
        this.page = page;
        this.filter = filter;
    }

    private List<GiftCode> codes() {
        List<GiftCode> out = new ArrayList<>();
        for (GiftCode c : plugin.codes().all()) {
            RedeemRules.Status s = CodeInfo.status(plugin, c);
            boolean running = s == RedeemRules.Status.ACTIVE || s == RedeemRules.Status.NOT_STARTED;
            if (filter == Filter.RUNNING && !running) continue;
            if (filter == Filter.ENDED && running) continue;
            out.add(c);
        }
        return out;
    }

    @Override
    protected String title() {
        return gui().str(path + ".title", "Giftcode").replace("%count%", Numbers.format(plugin.codes().all().size()));
    }

    @Override
    protected void draw() {
        int[] slots = layout.all('C');
        List<GiftCode> list = codes();
        int pages = pages(list.size(), slots.length);
        page = Math.max(0, Math.min(page, pages - 1));
        if (list.isEmpty()) set(layout.middle('C'), Icons.of(gui(), path + ".empty", Material.BARRIER), null);
        for (int i = 0; i < slots.length; i++) {
            int idx = page * slots.length + i;
            if (idx >= list.size()) break;
            GiftCode c = list.get(idx);
            String key = CodeInfo.statusKey(plugin, c);
            Material m = Icons.material(gui().str("status." + key + ".material", ""), Material.PAPER);
            var icon = Icons.of(m, gui().str(path + ".code.name", "%code%"), gui().list(path + ".code.lore"),
                    false, CodeInfo.of(plugin, c));
            set(slots[i], icon, click -> {
                if (click == ClickType.LEFT) go(new CodeEditMenu(plugin, viewer, c, this));
                else if (click == ClickType.RIGHT) {
                    c.enabled = !c.enabled;
                    plugin.saveCodes();
                    redraw();
                } else if (click == ClickType.SHIFT_RIGHT) {
                    go(new ConfirmMenu(plugin, viewer, plugin.messages().raw("action.delete", "code", c.name()),
                            () -> {
                                new com.dex.gengiftcode.code.CodeAdmin(plugin).delete(c);
                                plugin.messages().send(viewer, "admin.deleted", "code", c.name());
                            }, this));
                }
            });
        }
        arrows(page, pages, p -> {
            page = p;
            redraw();
        });
        button('N', "new", Material.EMERALD, c -> ask("input.new-code", text -> {
            String name = text.split(" ")[0];
            GiftCode made = new com.dex.gengiftcode.code.CodeAdmin(plugin).create(viewer, name, null);
            if (made != null) {
                plugin.messages().send(viewer, "admin.created", "code", name);
                new CodeEditMenu(plugin, viewer, made, this).open();
            } else {
                open();
            }
        }, null));
        button('B', "batch", Material.CHEST, c -> ask("input.batch", text -> {
            BatchInput.run(plugin, viewer, text, null);
            open();
        }, null));
        button('F', "filter", Material.HOPPER, c -> {
            filter = Filter.values()[(filter.ordinal() + 1) % Filter.values().length];
            page = 0;
            redraw();
        }, "filter", gui().str(path + ".filters." + filter.name(), filter.name()));
        button('M', "milestones", Material.CLOCK, c -> go(new MilestoneMenu(plugin, viewer, this)),
                "state", plugin.messages().raw(plugin.milestones().enabled() ? "on" : "off"),
                "count", plugin.milestones().list().size());
        button('R', "reload", Material.COMPARATOR, c -> {
            plugin.reload();
            plugin.messages().send(viewer, "admin.reloaded");
            go(new CodeListMenu(plugin, viewer, page, filter));
        });
        button('X', "close", Material.BARRIER, c -> back());
    }
}
