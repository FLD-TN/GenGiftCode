package com.dex.gengiftcode.admin;

import com.dex.gengiftcode.GenGiftCodePlugin;
import com.dex.gengiftcode.code.CodeAdmin;
import com.dex.gengiftcode.code.GiftCode;
import com.dex.gengiftcode.gui.Icons;
import com.dex.gengiftcode.gui.Menu;
import com.dex.gengiftcode.util.Numbers;
import com.dex.gengiftcode.util.Times;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.util.Locale;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * Editing one code ({@code admin-edit.layout}): N header; settings E enabled, U total uses, P uses per player,
 * I uses per IP, T playtime, Q permission, S start, X expiry, L listed; rewards V items, K commands, G messages;
 * tools A give to a player, D duplicate, R rename, W bulk copies, H who redeemed, Z reset uses, Y delete; B back.
 * Numbers: left +, right -, shift = bigger step, Q (drop key) = type the number.
 */
public final class CodeEditMenu extends Menu {

    private final GiftCode code;
    private final Menu back;

    public CodeEditMenu(GenGiftCodePlugin plugin, Player viewer, GiftCode code, Menu back) {
        super(plugin, viewer, "admin-edit");
        this.code = code;
        this.back = back;
    }

    @Override
    protected String title() {
        return gui().str(path + ".title", "%code%").replace("%code%", code.name());
    }

    @Override
    protected Menu parent() {
        return back;
    }

    private void changed() {
        plugin.saveCodes();
        redraw();
    }

    private boolean gone() {
        if (plugin.codes().get(code.name()) == code) return false;
        plugin.messages().send(viewer, "admin.not-found", "code", code.name());
        back();
        return true;
    }

    @Override
    protected void draw() {
        if (plugin.codes().get(code.name()) != code) {
            back();
            return;
        }
        Object[] kv = CodeInfo.of(plugin, code);
        String key = CodeInfo.statusKey(plugin, code);
        set('N', Icons.of(Icons.material(gui().str("status." + key + ".material", ""), Material.PAPER),
                gui().str(path + ".header.name", "%code%"), gui().list(path + ".header.lore"), false, kv), null);

        button('E', code.enabled ? "enabled-on" : "enabled-off", code.enabled ? Material.LIME_DYE : Material.GRAY_DYE,
                c -> {
                    code.enabled = !code.enabled;
                    changed();
                }, kv);
        number('U', "max-uses", () -> code.maxUses, v -> code.maxUses = v, -1, 1, 10, kv);
        number('P', "player-max-uses", () -> code.playerMaxUses, v -> code.playerMaxUses = v, -1, 1, 10, kv);
        number('I', "ip-max-uses", () -> code.ipMaxUses, v -> code.ipMaxUses = v, 0, 1, 10, kv);
        number('T', "playtime", () -> code.requiredPlaytime, v -> code.requiredPlaytime = v, 0, 10, 60, kv);
        button('Q', "permission", Material.TRIPWIRE_HOOK, c -> ask("input.permission", text -> {
            if (gone()) return;
            String t = text.trim();
            code.permission = t.equalsIgnoreCase("none") || t.equalsIgnoreCase("khong") ? "" : t.split(" ")[0];
            plugin.saveCodes();
        }, this), kv);
        button('S', "start", Material.CLOCK, c -> {
            if (c == ClickType.SHIFT_RIGHT) {
                code.start = 0;
                changed();
                return;
            }
            ask("input.start", text -> date(text, true), this);
        }, kv);
        button('X', "expiry", Material.RECOVERY_COMPASS, c -> {
            if (c == ClickType.SHIFT_RIGHT) {
                code.expiry = 0;
                changed();
                return;
            }
            ask("input.expiry", text -> date(text, false), this);
        }, kv);
        button('L', code.listed ? "listed-on" : "listed-off", code.listed ? Material.ENDER_EYE : Material.ENDER_PEARL,
                c -> {
                    code.listed = !code.listed;
                    changed();
                }, kv);

        button('V', "items", Material.CHEST, c -> go(new ItemsMenu(plugin, viewer, code, this)), kv);
        button('K', "commands", Material.COMMAND_BLOCK, c -> go(new LinesMenu(plugin, viewer, code, true, this, 0)), kv);
        button('G', "messages", Material.OAK_SIGN, c -> go(new LinesMenu(plugin, viewer, code, false, this, 0)), kv);

        button('A', "assign", Material.PLAYER_HEAD, c -> ask("input.assign", text -> {
            if (gone()) return;
            Player target = Bukkit.getPlayerExact(text.trim().split(" ")[0]);
            if (target == null) {
                plugin.messages().send(viewer, "admin.player-offline", "player", text.trim());
                return;
            }
            plugin.redeem().give(target, code);
            plugin.messages().send(viewer, "admin.assigned", "code", code.name(), "player", target.getName());
        }, this), kv);
        button('D', "duplicate", Material.PAPER, c -> ask("input.duplicate", text -> {
            if (gone()) return;
            GiftCode made = new CodeAdmin(plugin).create(viewer, text.trim().split(" ")[0], code);
            if (made != null) plugin.messages().send(viewer, "admin.duplicated", "code", code.name(), "new", made.name());
        }, this), kv);
        button('R', "rename", Material.NAME_TAG, c -> ask("input.rename", text -> {
            if (gone()) return;
            String old = code.name();
            if (new CodeAdmin(plugin).rename(viewer, code, text.trim().split(" ")[0])) {
                plugin.messages().send(viewer, "admin.renamed", "code", old, "new", code.name());
            }
        }, this), kv);
        button('W', "batch", Material.ENDER_CHEST, c -> ask("input.batch-from", text -> {
            if (gone()) return;
            BatchInput.run(plugin, viewer, text, code);
        }, this), kv);
        button('H', "history", Material.WRITABLE_BOOK, c -> go(new HistoryMenu(plugin, viewer, code, this, 0)), kv);
        button('Z', "reset-uses", Material.LAVA_BUCKET, c -> go(new ConfirmMenu(plugin, viewer,
                plugin.messages().raw("action.reset-uses", "code", code.name()), () -> {
            new CodeAdmin(plugin).resetUses(code);
            plugin.messages().send(viewer, "admin.uses-reset", "code", code.name());
        }, this)), kv);
        button('Y', "delete", Material.BARRIER, c -> go(new ConfirmMenu(plugin, viewer,
                plugin.messages().raw("action.delete", "code", code.name()), () -> {
            new CodeAdmin(plugin).delete(code);
            plugin.messages().send(viewer, "admin.deleted", "code", code.name());
        }, back)), kv);
        button('B', "back", Material.ARROW, c -> back());
    }

    private void date(String text, boolean start) {
        if (gone()) return;
        long t = Times.parseInput(text, System.currentTimeMillis());
        if (t < 0) {
            plugin.messages().send(viewer, "admin.bad-date", "input", text);
            return;
        }
        if (start) code.start = t;
        else code.expiry = t;
        plugin.saveCodes();
    }

    private void number(char letter, String key, IntSupplier get, IntConsumer put, int min, int step, int big,
                        Object[] kv) {
        button(letter, key, Material.PAPER, c -> {
            int v = get.getAsInt();
            switch (c) {
                case LEFT -> v += step;
                case RIGHT -> v -= step;
                case SHIFT_LEFT -> v += big;
                case SHIFT_RIGHT -> v -= big;
                case DROP, CONTROL_DROP -> {
                    ask("input.number", text -> {
                        if (gone()) return;
                        String t = text.trim().toLowerCase(Locale.ROOT);
                        int n = t.equals("-1") || t.startsWith("khong") || t.equals("vo-han") ? -1
                                : Numbers.parse(t, Integer.MIN_VALUE);
                        if (n == Integer.MIN_VALUE) {
                            plugin.messages().send(viewer, "admin.bad-number", "input", text);
                            return;
                        }
                        put.accept(Math.max(min, n));
                        plugin.saveCodes();
                    }, this);
                    return;
                }
                default -> {
                    return;
                }
            }
            put.accept(Math.max(min, v));
            changed();
        }, kv);
    }
}
