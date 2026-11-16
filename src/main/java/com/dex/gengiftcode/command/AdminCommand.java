package com.dex.gengiftcode.command;

import com.dex.gengiftcode.GenGiftCodePlugin;
import com.dex.gengiftcode.admin.BatchInput;
import com.dex.gengiftcode.admin.CodeEditMenu;
import com.dex.gengiftcode.admin.CodeInfo;
import com.dex.gengiftcode.admin.CodeListMenu;
import com.dex.gengiftcode.admin.ItemsMenu;
import com.dex.gengiftcode.admin.MilestoneMenu;
import com.dex.gengiftcode.code.CodeAdmin;
import com.dex.gengiftcode.code.GiftCode;
import com.dex.gengiftcode.util.Numbers;
import com.dex.gengiftcode.util.Times;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * {@code /gcadmin} ({@code /gca}): menu, create (single, {@code -g}, bulk {@code -r [số] [-c mẫu]}), edit, items, del,
 * enable, disable, setperm, assign, info, list, milestone, reload, help. Code names here ignore case (players' not).
 */
public final class AdminCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBS = List.of("create", "edit", "items", "del", "enable", "disable", "setperm",
            "assign", "info", "list", "milestone", "reload", "help");

    private final GenGiftCodePlugin plugin;

    public AdminCommand(GenGiftCodePlugin plugin) {
        this.plugin = plugin;
    }

    private CodeAdmin admin() {
        return new CodeAdmin(plugin);
    }

    @Override
    public boolean onCommand(CommandSender s, Command command, String label, String[] a) {
        if (a.length == 0) {
            if (s instanceof Player p) new CodeListMenu(plugin, p, 0, CodeListMenu.Filter.ALL).open();
            else help(s, label);
            return true;
        }
        String sub = a[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "create" -> create(s, a);
            case "edit" -> withCode(s, a, c -> {
                if (s instanceof Player p) new CodeEditMenu(plugin, p, c, null).open();
                else plugin.messages().send(s, "player-only");
            });
            case "items", "guie" -> withCode(s, a, c -> {
                if (s instanceof Player p) new ItemsMenu(plugin, p, c, null).open();
                else plugin.messages().send(s, "player-only");
            });
            case "del", "delete" -> withCode(s, a, c -> {
                admin().delete(c);
                plugin.messages().send(s, "admin.deleted", "code", c.name());
            });
            case "enable", "disable" -> withCode(s, a, c -> {
                c.enabled = sub.equals("enable");
                plugin.saveCodes();
                plugin.messages().send(s, c.enabled ? "admin.enabled" : "admin.disabled", "code", c.name());
            });
            case "setperm" -> withCode(s, a, c -> {
                if (a.length < 3) {
                    plugin.messages().send(s, "admin.usage", "usage", "/" + label + " setperm <mã> <quyền|none>");
                    return;
                }
                c.permission = a[2].equalsIgnoreCase("none") ? "" : a[2];
                plugin.saveCodes();
                plugin.messages().send(s, "admin.perm-set", "code", c.name(),
                        "permission", c.hasPermission() ? c.permission : plugin.messages().raw("none"));
            });
            case "assign" -> withCode(s, a, c -> {
                if (a.length < 3) {
                    plugin.messages().send(s, "admin.usage", "usage", "/" + label + " assign <mã> <người chơi>");
                    return;
                }
                Player t = Bukkit.getPlayerExact(a[2]);
                if (t == null) {
                    plugin.messages().send(s, "admin.player-offline", "player", a[2]);
                    return;
                }
                plugin.redeem().give(t, c);
                plugin.messages().send(s, "admin.assigned", "code", c.name(), "player", t.getName());
            });
            case "info" -> withCode(s, a, c -> info(s, c));
            case "list" -> list(s);
            case "milestone", "milestones", "moc" -> {
                if (s instanceof Player p) new MilestoneMenu(plugin, p, null).open();
                else plugin.messages().send(s, "player-only");
            }
            case "reload" -> {
                plugin.reload();
                plugin.messages().send(s, "admin.reloaded");
            }
            default -> help(s, label);
        }
        return true;
    }

    private void help(CommandSender s, String label) {
        plugin.messages().send(s, "help-admin", "label", label);
    }

    private void withCode(CommandSender s, String[] a, java.util.function.Consumer<GiftCode> then) {
        if (a.length < 2) {
            plugin.messages().send(s, "admin.usage", "usage", "/gca " + a[0] + " <mã>");
            return;
        }
        GiftCode c = plugin.codes().find(a[1]);
        if (c == null) {
            plugin.messages().send(s, "admin.not-found", "code", a[1]);
            return;
        }
        then.accept(c);
    }

    private void create(CommandSender s, String[] a) {
        if (a.length < 2) {
            plugin.messages().send(s, "admin.usage", "usage", "/gca create <mã> [-g] | <gốc> -r [số] [-c <mẫu>]");
            return;
        }
        String name = a[1];
        boolean gui = false;
        boolean random = false;
        int count = plugin.cfg().num("batch-default", 10);
        GiftCode template = null;
        for (int i = 2; i < a.length; i++) {
            switch (a[i].toLowerCase(Locale.ROOT)) {
                case "-g" -> gui = true;
                case "-r" -> {
                    random = true;
                    if (i + 1 < a.length && Numbers.parse(a[i + 1], -1) > 0) count = Numbers.parse(a[++i], 10);
                }
                case "-c" -> {
                    if (i + 1 >= a.length) {
                        plugin.messages().send(s, "admin.batch-usage");
                        return;
                    }
                    template = plugin.codes().find(a[++i]);
                    if (template == null) {
                        plugin.messages().send(s, "admin.not-found", "code", a[i]);
                        return;
                    }
                }
                default -> {
                }
            }
        }
        if (random) {
            BatchInput.send(plugin, s, admin().batch(s, name, count, template));
            return;
        }
        GiftCode c = admin().create(s, name, template);
        if (c == null) return;
        plugin.messages().send(s, "admin.created", "code", c.name());
        if (s instanceof Player p) {
            if (gui) new ItemsMenu(plugin, p, c, null).open();
            else new CodeEditMenu(plugin, p, c, null).open();
        }
    }

    private void info(CommandSender s, GiftCode c) {
        for (String line : plugin.messages().lines("admin.info", CodeInfo.of(plugin, c))) {
            s.sendMessage(com.dex.gengiftcode.util.Text.color(line));
        }
        plugin.db().recent(c.name(), 0, 10, rows -> {
            if (rows.isEmpty()) return;
            plugin.messages().send(s, "admin.info-recent-header");
            for (var r : rows) {
                plugin.messages().send(s, "admin.info-recent", "player", r.name(), "time",
                        Times.show(r.at(), plugin.dates()), "ip", r.ip());
            }
        });
    }

    private void list(CommandSender s) {
        if (plugin.codes().all().isEmpty()) {
            plugin.messages().send(s, "admin.list-empty");
            return;
        }
        plugin.messages().send(s, "admin.list-header", "count", plugin.codes().all().size());
        for (GiftCode c : plugin.codes().all()) {
            plugin.messages().sendSuggest(s, "admin.list-entry", "/gca edit " + c.name(), CodeInfo.of(plugin, c));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command command, String alias, String[] a) {
        List<String> out = new ArrayList<>();
        if (a.length == 1) {
            for (String sub : SUBS) if (sub.startsWith(a[0].toLowerCase(Locale.ROOT))) out.add(sub);
        } else if (a.length == 2 && !a[0].equalsIgnoreCase("create") && !a[0].equalsIgnoreCase("list")
                && !a[0].equalsIgnoreCase("reload") && !a[0].equalsIgnoreCase("milestone")) {
            for (String n : plugin.codes().names()) if (n.toLowerCase(Locale.ROOT).startsWith(a[1].toLowerCase(Locale.ROOT))) out.add(n);
        } else if (a.length == 3 && a[0].equalsIgnoreCase("assign")) {
            for (Player p : Bukkit.getOnlinePlayers()) if (p.getName().toLowerCase(Locale.ROOT).startsWith(a[2].toLowerCase(Locale.ROOT))) out.add(p.getName());
        } else if (a.length == 3 && a[0].equalsIgnoreCase("setperm")) {
            out.add("none");
        } else if (a[0].equalsIgnoreCase("create") && a.length >= 3) {
            for (String f : List.of("-g", "-r", "-c")) if (f.startsWith(a[a.length - 1])) out.add(f);
            if (a[a.length - 2].equalsIgnoreCase("-c")) out.addAll(plugin.codes().names());
        }
        return out;
    }
}
