package com.dex.gengiftcode.admin;

import com.dex.gengiftcode.GenGiftCodePlugin;
import com.dex.gengiftcode.code.GiftCode;
import com.dex.gengiftcode.gui.Icons;
import com.dex.gengiftcode.gui.Menu;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * Console commands or messages of a code ({@code admin-lines.layout}): L one paper per line (left edit, right up,
 * shift + left down, shift + right delete), A add a line, I variables, B back, &lt; &gt; pages.
 */
public final class LinesMenu extends Menu {

    private final GiftCode code;
    private final boolean commands;
    private final Menu back;
    private int page;

    public LinesMenu(GenGiftCodePlugin plugin, Player viewer, GiftCode code, boolean commands, Menu back, int page) {
        super(plugin, viewer, "admin-lines");
        this.code = code;
        this.commands = commands;
        this.back = back;
        this.page = page;
    }

    private List<String> lines() {
        return commands ? code.commands : code.messages;
    }

    private String kind() {
        return gui().str(path + (commands ? ".kind-commands" : ".kind-messages"), commands ? "Lệnh" : "Tin nhắn");
    }

    @Override
    protected String title() {
        return gui().str(path + ".title", "%kind% - %code%").replace("%kind%", kind()).replace("%code%", code.name());
    }

    @Override
    protected Menu parent() {
        return back;
    }

    @Override
    protected void draw() {
        List<String> lines = lines();
        int[] slots = layout.all('L');
        int pages = pages(lines.size(), slots.length);
        page = Math.max(0, Math.min(page, pages - 1));
        if (lines.isEmpty()) set(layout.middle('L'), Icons.of(gui(), path + ".empty", Material.BARRIER, "kind", kind()), null);
        for (int i = 0; i < slots.length; i++) {
            int idx = page * slots.length + i;
            if (idx >= lines.size()) break;
            String raw = lines.get(idx);
            // the line as typed (no colours applied: & codes visible)
            String shown = raw.replace("§", "&").replace("&", "&​");
            var icon = Icons.of(Icons.material(gui().str(path + ".line.material", ""), commands
                            ? Material.PAPER : Material.MAP), gui().str(path + ".line.name", "&f#%number%"),
                    gui().list(path + ".line.lore"), false, "number", idx + 1, "line", shown, "kind", kind());
            set(slots[i], icon, c -> {
                switch (c) {
                    case LEFT -> ask("input.line-edit", text -> {
                        if (idx < lines.size()) lines.set(idx, text);
                        plugin.saveCodes();
                    }, this, "line", shown);
                    case RIGHT -> {
                        if (idx > 0) {
                            lines.add(idx - 1, lines.remove(idx));
                            plugin.saveCodes();
                            redraw();
                        }
                    }
                    case SHIFT_LEFT -> {
                        if (idx < lines.size() - 1) {
                            lines.add(idx + 1, lines.remove(idx));
                            plugin.saveCodes();
                            redraw();
                        }
                    }
                    case SHIFT_RIGHT -> {
                        if (idx < lines.size()) {
                            lines.remove(idx);
                            plugin.saveCodes();
                            redraw();
                        }
                    }
                    default -> {
                    }
                }
            });
        }
        arrows(page, pages, p -> {
            page = p;
            redraw();
        });
        button('A', "add", Material.EMERALD, c -> ask(commands ? "input.command" : "input.message", text -> {
            lines.add(commands && text.startsWith("/") ? text.substring(1) : text);
            plugin.saveCodes();
            page = Integer.MAX_VALUE;
        }, this), "kind", kind());
        button('I', commands ? "info-commands" : "info-messages", Material.BOOK, null);
        button('B', "back", Material.ARROW, c -> back());
    }
}
