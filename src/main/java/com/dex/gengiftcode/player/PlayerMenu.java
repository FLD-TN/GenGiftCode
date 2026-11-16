package com.dex.gengiftcode.player;

import com.dex.gengiftcode.GenGiftCodePlugin;
import com.dex.gengiftcode.gui.Menu;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.util.List;

/**
 * {@code /giftcode} without GenCore: guide, current milestone, open codes (view only: clicking does not redeem, the
 * player types {@code /giftcode <mã>}), the "Nhập mã" button and the player's info. Letters of gui.yml
 * {@code player-menu.layout}: H guide, M milestone, I info, E input, C codes, &lt; &gt; pages, # filler.
 */
public final class PlayerMenu extends Menu {

    private final PlayerView view;
    private int page;

    public PlayerMenu(GenGiftCodePlugin plugin, Player viewer, int page) {
        super(plugin, viewer, "player-menu");
        this.view = new PlayerView(plugin);
        this.page = page;
    }

    @Override
    protected void draw() {
        set('H', view.guideIcon(), null);
        set('M', view.milestoneIcon(), null);
        set('I', view.infoIcon(viewer), null);
        set('E', view.inputIcon(), c -> {
            if (c == ClickType.LEFT || c == ClickType.RIGHT) closeThen(() -> view.askCode(viewer));
        });
        int[] slots = layout.all('C');
        List<PlayerView.Entry> list = view.entries(viewer);
        int pages = pages(list.size(), slots.length);
        page = Math.max(0, Math.min(page, pages - 1));
        if (list.isEmpty()) {
            set(layout.middle('C'), view.emptyIcon(), null);
        }
        for (int i = 0; i < slots.length; i++) {
            int idx = page * slots.length + i;
            if (idx >= list.size()) break;
            set(slots[i], view.icon(viewer, list.get(idx)), null);
        }
        arrows(page, pages, p -> {
            page = p;
            redraw();
        });
    }
}
