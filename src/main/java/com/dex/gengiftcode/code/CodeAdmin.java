package com.dex.gengiftcode.code;

import com.dex.gengiftcode.GenGiftCodePlugin;
import com.dex.gengiftcode.config.Yaml;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.List;

/** Making, renaming and removing codes (the same for /gca and the menus). */
public final class CodeAdmin {

    private final GenGiftCodePlugin plugin;

    public CodeAdmin(GenGiftCodePlugin plugin) {
        this.plugin = plugin;
    }

    /** A new code with config.yml {@code defaults}. */
    public GiftCode fresh(String name) {
        Yaml c = plugin.cfg();
        GiftCode g = new GiftCode(name);
        g.enabled = c.bool("defaults.enabled", true);
        g.maxUses = c.num("defaults.max-uses", 100);
        g.playerMaxUses = c.num("defaults.player-max-uses", 1);
        g.ipMaxUses = c.num("defaults.ip-max-uses", 1);
        g.requiredPlaytime = Math.max(0, c.num("defaults.required-playtime", 0));
        g.listed = c.bool("defaults.listed", true);
        return g;
    }

    /** Sends why a name cannot be used; true when it can. */
    public boolean usable(CommandSender to, String name) {
        CodeNames.Problem p = CodeNames.check(name, plugin.codes().names());
        switch (p) {
            case INVALID -> plugin.messages().send(to, "admin.name-invalid", "code", name);
            case RESERVED -> plugin.messages().send(to, "admin.name-reserved", "code", name);
            case TAKEN -> plugin.messages().send(to, "admin.name-taken", "code", name);
            default -> {
                return true;
            }
        }
        return false;
    }

    /** Creates a code (a copy of {@code template} when given); null when the name is not usable. */
    public GiftCode create(CommandSender by, String name, GiftCode template) {
        if (!usable(by, name)) return null;
        GiftCode c = template == null ? fresh(name) : template.copy(name);
        plugin.codes().add(c);
        plugin.saveCodes();
        return c;
    }

    /** {@code root} + 8 random characters, {@code count} times. */
    public List<String> batch(CommandSender by, String root, int count, GiftCode template) {
        List<String> made = new ArrayList<>();
        if (root.length() > 24 || !root.matches("[A-Za-z0-9_-]*")) {
            plugin.messages().send(by, "admin.name-invalid", "code", root);
            return made;
        }
        int n = Math.max(1, Math.min(plugin.cfg().num("batch-max", 500), count));
        int tries = 0;
        while (made.size() < n && tries++ < n * 20) {
            String name = CodeNames.random(root);
            if (CodeNames.check(name, plugin.codes().names()) != CodeNames.Problem.OK) continue;
            plugin.codes().add(template == null ? fresh(name) : template.copy(name));
            made.add(name);
        }
        plugin.saveCodes();
        return made;
    }

    public void delete(GiftCode c) {
        plugin.codes().remove(c.name());
        plugin.ledger().clear(c.name());
        plugin.db().deleteCode(c.name());
        plugin.saveCodes();
    }

    public boolean rename(CommandSender by, GiftCode c, String to) {
        String from = c.name();
        if (from.equals(to)) return true;
        java.util.List<String> others = new ArrayList<>(plugin.codes().names());
        others.remove(from);
        CodeNames.Problem p = CodeNames.check(to, others);
        if (p != CodeNames.Problem.OK) {
            usable(by, to);
            return false;
        }
        plugin.codes().rename(c, to);
        plugin.ledger().rename(from, to);
        plugin.db().renameCode(from, to);
        plugin.milestones().renamed(from, to);
        plugin.saveCodes();
        return true;
    }

    public void resetUses(GiftCode c) {
        plugin.ledger().clear(c.name());
        plugin.db().deleteCode(c.name());
        plugin.milestones().refresh();
    }
}
