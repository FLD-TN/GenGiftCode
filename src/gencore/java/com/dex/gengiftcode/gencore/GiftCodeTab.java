package com.dex.gengiftcode.gencore;

import com.dex.gencore.menu.MenuTab;
import com.dex.gengiftcode.GenGiftCodePlugin;
import com.dex.gengiftcode.gui.Icons;
import com.dex.gengiftcode.gui.Layout;
import com.dex.gengiftcode.player.PlayerView;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * The {@code giftcode} tab of the GenPvP main menu: the same content as the player menu, in the 7 x 5 content area
 * ({@code gencore-tab.layout} of GenGiftCode's gui.yml: H guide, M milestone, I info, E input, C codes). Pages are the
 * main menu's own arrows.
 */
public final class GiftCodeTab implements MenuTab {

    public static final String ID = "giftcode";

    private final GenGiftCodePlugin plugin;

    public GiftCodeTab(GenGiftCodePlugin plugin) {
        this.plugin = plugin;
    }

    private Layout layout() {
        return Layout.tab(plugin.gui(), "gencore-tab");
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public ItemStack icon(Player viewer) {
        return Icons.of(plugin.gui(), "gencore-tab.icon", Material.NAME_TAG);
    }

    @Override
    public String title(Player viewer) {
        return plugin.gui().str("gencore-tab.title", "Giftcode");
    }

    @Override
    public int pages(Player viewer) {
        // no C in the layout (owner 26/11/2026: codes are listed by /giftcode list): one page
        if (layout().count('C') <= 0) return 1;
        int per = layout().count('C');
        int n = new PlayerView(plugin).entries(viewer).size();
        return Math.max(1, (n + per - 1) / per);
    }

    @Override
    public void render(Player viewer, int page, Pane pane) {
        Layout l = layout();
        PlayerView view = new PlayerView(plugin);
        int guideSlot = plugin.gui().num("gencore-tab.guide-slot", -1);
        if (guideSlot >= 0) pane.slot(guideSlot, view.guideIcon(), null);
        else put(pane, l, 'H', view.guideIcon(), null);
        put(pane, l, 'M', view.milestoneIcon(), null);
        put(pane, l, 'I', view.infoIcon(viewer), null);
        put(pane, l, 'E', view.inputIcon(), c -> {
            if (c != ClickType.LEFT && c != ClickType.RIGHT) return;
            Bukkit.getScheduler().runTask(plugin, () -> {
                viewer.closeInventory();
                view.askCode(viewer);
            });
        });
        int[] slots = l.all('C');
        List<PlayerView.Entry> list = view.entries(viewer);
        if (list.isEmpty() && slots.length > 0) {
            pane.content(l.middle('C'), view.emptyIcon(), null);
            return;
        }
        for (int i = 0; i < slots.length; i++) {
            int idx = page * slots.length + i;
            if (idx >= list.size()) break;
            pane.content(slots[i], view.icon(viewer, list.get(idx)), null);
        }
    }

    private static void put(Pane pane, Layout l, char c, ItemStack item, com.dex.gencore.gui.Gui.Handler h) {
        for (int s : l.all(c)) pane.content(s, item, h);
    }
}
