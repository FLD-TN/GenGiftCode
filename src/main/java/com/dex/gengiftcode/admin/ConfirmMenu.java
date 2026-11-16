package com.dex.gengiftcode.admin;

import com.dex.gengiftcode.GenGiftCodePlugin;
import com.dex.gengiftcode.gui.Menu;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** "Bạn chắc chứ?": Y yes, N no, I what will happen ({@code confirm.layout}). */
public final class ConfirmMenu extends Menu {

    private final String what;
    private final Runnable yes;
    private final Menu back;

    public ConfirmMenu(GenGiftCodePlugin plugin, Player viewer, String what, Runnable yes, Menu back) {
        super(plugin, viewer, "confirm");
        this.what = what;
        this.yes = yes;
        this.back = back;
    }

    @Override
    protected void draw() {
        button('I', "info", Material.PAPER, null, "action", what);
        button('Y', "yes", Material.LIME_CONCRETE, c -> {
            yes.run();
            plugin.sounds().play(viewer, "success");
            back();
        }, "action", what);
        button('N', "no", Material.RED_CONCRETE, c -> back(), "action", what);
    }

    @Override
    protected Menu parent() {
        return back;
    }
}
