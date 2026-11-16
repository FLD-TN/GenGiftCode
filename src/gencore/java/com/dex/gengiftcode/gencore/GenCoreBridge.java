package com.dex.gengiftcode.gencore;

import com.dex.gencore.api.GenMenuApi;
import com.dex.gengiftcode.GenGiftCodePlugin;
import com.dex.gengiftcode.hook.MenuHook;
import org.bukkit.entity.Player;

/**
 * Called by reflection only when GenCore is enabled (this source set is Java 21 / Paper 1.21 API): registers the tab in
 * the group of config.yml {@code gencore-tab.group} (default Progression; GenCore's menu.yml can move it like any tab).
 */
public final class GenCoreBridge implements MenuHook {

    private GenCoreBridge() {
    }

    public static MenuHook register(GenGiftCodePlugin plugin) {
        GenMenuApi.registerTab(plugin.cfg().str("gencore-tab.group", "progression"), new GiftCodeTab(plugin));
        return new GenCoreBridge();
    }

    @Override
    public boolean open(Player p) {
        return GenMenuApi.openTab(p, GiftCodeTab.ID);
    }

    @Override
    public void reload() {
        // the tab reads gui.yml every time it draws
    }

    @Override
    public void unregister() {
        GenMenuApi.unregisterTab(GiftCodeTab.ID);
    }
}
