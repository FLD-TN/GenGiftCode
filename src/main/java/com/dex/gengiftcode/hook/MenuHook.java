package com.dex.gengiftcode.hook;

import org.bukkit.entity.Player;

/** The giftcode tab in GenCore's main menu (implemented in the gencore source set). */
public interface MenuHook {

    /** Opens the main menu on the giftcode tab; false when GenCore could not. */
    boolean open(Player p);

    void reload();

    void unregister();
}
