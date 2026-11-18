package com.dex.gengiftcode;

import com.dex.gengiftcode.code.CodeStore;
import com.dex.gengiftcode.code.RedeemService;
import com.dex.gengiftcode.command.AdminCommand;
import com.dex.gengiftcode.command.GiftCodeCommand;
import com.dex.gengiftcode.config.Messages;
import com.dex.gengiftcode.config.Yaml;
import com.dex.gengiftcode.data.Database;
import com.dex.gengiftcode.data.Ledger;
import com.dex.gengiftcode.gui.ChatInput;
import com.dex.gengiftcode.gui.Icons;
import com.dex.gengiftcode.gui.MenuListener;
import com.dex.gengiftcode.hook.MenuHook;
import com.dex.gengiftcode.hook.Papi;
import com.dex.gengiftcode.milestone.MilestoneService;
import com.dex.gengiftcode.util.Sounds;
import com.dex.gengiftcode.util.Times;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.SQLException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.logging.Level;

/**
 * GenGiftCode: giftcodes made and edited in menus (items, console commands, messages), playtime / permission / IP
 * limits, a list for players, and online milestones on one bossbar. Runs on Paper 1.20.1+; adds a tab to the GenPvP
 * main menu when GenCore is installed.
 */
public final class GenGiftCodePlugin extends JavaPlugin {

    private Yaml cfg;
    private Yaml gui;
    private Messages messages;
    private Sounds sounds;
    private CodeStore codes;
    private final Ledger ledger = new Ledger();
    private Database db;
    private RedeemService redeem;
    private MilestoneService milestones;
    private ChatInput input;
    private MenuHook menuHook;
    private DateTimeFormatter dates = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @Override
    public void onEnable() {
        Icons.logger(getLogger());
        loadFiles();
        db = new Database(this, new File(getDataFolder(), "data"));
        try {
            db.open();
            db.load(ledger);
        } catch (SQLException e) {
            getLogger().log(Level.SEVERE, "Could not open data/gengiftcode.db, plugin disabled", e);
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        if (!new File(getDataFolder(), "codes.yml").exists()) saveResource("codes.yml", false);
        codes = new CodeStore(new File(getDataFolder(), "codes.yml"), getLogger());
        codes.load();
        redeem = new RedeemService(this);
        milestones = new MilestoneService(this);
        milestones.load();
        input = new ChatInput(this);

        var pm = Bukkit.getPluginManager();
        pm.registerEvents(new MenuListener(), this);
        pm.registerEvents(input, this);
        pm.registerEvents(milestones, this);

        GiftCodeCommand player = new GiftCodeCommand(this);
        AdminCommand admin = new AdminCommand(this);
        bind("giftcode", player, player);
        bind("gcadmin", admin, admin);

        Papi.detect();
        if (Papi.on()) {
            try {
                new com.dex.gengiftcode.hook.Expansion(this).register();
            } catch (Throwable t) {
                getLogger().log(Level.WARNING, "PlaceholderAPI hook failed", t);
            }
        }
        hookGenCore();
        milestones.start();
        getLogger().info("GenGiftCode " + getDescription().getVersion() + " enabled (" + codes.all().size() + " codes"
                + (menuHook != null ? ", GenCore tab" : "") + ")");
    }

    private void bind(String name, org.bukkit.command.CommandExecutor ex, org.bukkit.command.TabCompleter tab) {
        PluginCommand c = getCommand(name);
        if (c == null) return;
        c.setExecutor(ex);
        c.setTabCompleter(tab);
    }

    /** GenCore present: the giftcode tab in the main menu (classes built for Java 21, only loaded here). */
    private void hookGenCore() {
        if (Bukkit.getPluginManager().isPluginEnabled("GenCore")) {
            try {
                Class.forName("com.dex.gengiftcode.gencore.PlaytimeBridge").getMethod("install").invoke(null);
            } catch (Throwable t) {
                getLogger().log(Level.WARNING, "GenPlayTime play time could not be read (" + t + "), using the vanilla one");
            }
        }
        if (!cfg.bool("gencore-tab.enabled", true) || !Bukkit.getPluginManager().isPluginEnabled("GenCore")) return;
        try {
            Class<?> c = Class.forName("com.dex.gengiftcode.gencore.GenCoreBridge");
            menuHook = (MenuHook) c.getMethod("register", GenGiftCodePlugin.class).invoke(null, this);
        } catch (Throwable t) {
            menuHook = null;
            getLogger().log(Level.WARNING, "GenCore tab could not be added (" + t + "), /giftcode opens its own menu");
        }
    }

    private void loadFiles() {
        cfg = Yaml.load(this, "config.yml");
        gui = Yaml.load(this, "gui.yml");
        messages = new Messages(Yaml.load(this, "messages.yml"));
        if (sounds == null) sounds = new Sounds(cfg);
        else sounds.reload(cfg);
        try {
            Times.zone(ZoneId.of(cfg.str("timezone", "Asia/Ho_Chi_Minh")));
        } catch (Exception e) {
            getLogger().warning("config.yml timezone is not valid, using the system zone");
            Times.zone(ZoneId.systemDefault());
        }
        Times.units(messages.raw("units.day"), messages.raw("units.hour"), messages.raw("units.minute"),
                messages.raw("units.second"));
        try {
            dates = DateTimeFormatter.ofPattern(cfg.str("date-format", "dd/MM/yyyy HH:mm"), Locale.ROOT);
        } catch (IllegalArgumentException e) {
            dates = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        }
    }

    /** {@code /gca reload}: every file and the database counts. */
    public void reload() {
        loadFiles();
        codes.load();
        db.flush();
        try {
            db.load(ledger);
        } catch (SQLException e) {
            getLogger().log(Level.SEVERE, "Could not reload redeems", e);
        }
        milestones.load();
        milestones.start();
        if (menuHook != null) menuHook.reload();
    }

    @Override
    public void onDisable() {
        if (milestones != null) milestones.stop();
        if (input != null) input.clear();
        if (menuHook != null) {
            try {
                menuHook.unregister();
            } catch (Throwable ignored) {
            }
        }
        if (db != null) db.close();
    }

    public void saveCodes() {
        codes.save();
        if (milestones != null) milestones.refresh();
    }

    public Yaml cfg() {
        return cfg;
    }

    public Yaml gui() {
        return gui;
    }

    public Messages messages() {
        return messages;
    }

    public Sounds sounds() {
        return sounds;
    }

    public CodeStore codes() {
        return codes;
    }

    public Ledger ledger() {
        return ledger;
    }

    public Database db() {
        return db;
    }

    public RedeemService redeem() {
        return redeem;
    }

    public MilestoneService milestones() {
        return milestones;
    }

    public ChatInput input() {
        return input;
    }

    /** The GenCore tab, null without GenCore. */
    public MenuHook menuHook() {
        return menuHook;
    }

    public DateTimeFormatter dates() {
        return dates;
    }
}
