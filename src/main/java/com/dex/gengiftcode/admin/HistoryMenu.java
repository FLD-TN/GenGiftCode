package com.dex.gengiftcode.admin;

import com.dex.gengiftcode.GenGiftCodePlugin;
import com.dex.gengiftcode.code.GiftCode;
import com.dex.gengiftcode.data.Database;
import com.dex.gengiftcode.gui.Icons;
import com.dex.gengiftcode.gui.Menu;
import com.dex.gengiftcode.util.Numbers;
import com.dex.gengiftcode.util.Times;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/** Who redeemed a code, newest first ({@code admin-history.layout}: H heads, B back, &lt; &gt; pages). */
public final class HistoryMenu extends Menu {

    private final GiftCode code;
    private final Menu back;
    private final int page;
    private List<Database.Redeem> rows;

    public HistoryMenu(GenGiftCodePlugin plugin, Player viewer, GiftCode code, Menu back, int page) {
        super(plugin, viewer, "admin-history");
        this.code = code;
        this.back = back;
        this.page = Math.max(0, page);
    }

    @Override
    protected String title() {
        return gui().str(path + ".title", "%code%").replace("%code%", code.name());
    }

    @Override
    protected Menu parent() {
        return back;
    }

    @Override
    public void open() {
        super.open();
        int per = Math.max(1, layout.count('H'));
        plugin.db().recent(code.name(), page * per, per, list -> {
            rows = list;
            redraw();
        });
    }

    @Override
    protected void draw() {
        button('B', "back", Material.ARROW, c -> back());
        int total = plugin.ledger().total(code.name());
        int[] slots = layout.all('H');
        int pages = pages(total, slots.length);
        if (page > 0) button('<', "previous", Material.ARROW, c -> go(new HistoryMenu(plugin, viewer, code, back, page - 1)),
                "page", page, "pages", pages);
        if (page < pages - 1) button('>', "next", Material.ARROW, c -> go(new HistoryMenu(plugin, viewer, code, back, page + 1)),
                "page", page + 2, "pages", pages);
        if (rows == null) {
            set(layout.middle('H'), Icons.of(gui(), path + ".loading", Material.HOPPER), null);
            return;
        }
        if (rows.isEmpty()) {
            set(layout.middle('H'), Icons.of(gui(), path + ".empty", Material.BARRIER), null);
            return;
        }
        for (int i = 0; i < slots.length && i < rows.size(); i++) {
            Database.Redeem r = rows.get(i);
            var icon = Icons.of(gui(), path + ".entry", Material.PLAYER_HEAD, "player", r.name() == null ? "?" : r.name(),
                    "time", Times.show(r.at(), plugin.dates()), "ip", r.ip() == null ? "" : r.ip(),
                    "number", Numbers.format(page * slots.length + i + 1));
            set(slots[i], Icons.head(icon, Bukkit.getOfflinePlayer(r.uuid())), null);
        }
    }
}
