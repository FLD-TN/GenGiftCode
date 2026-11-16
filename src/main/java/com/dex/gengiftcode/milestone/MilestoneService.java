package com.dex.gengiftcode.milestone;

import com.dex.gengiftcode.GenGiftCodePlugin;
import com.dex.gengiftcode.code.GiftCode;
import com.dex.gengiftcode.code.RedeemRules;
import com.dex.gengiftcode.data.Database;
import com.dex.gengiftcode.util.Numbers;
import com.dex.gengiftcode.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.metadata.MetadataValue;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;

/**
 * Online milestones (milestones.yml): one bossbar, one milestone at a time in list order. The code shows when enough
 * players are online, turns back to {@code ********} below the target (still redeemable once it showed), and the next
 * milestone comes only after this code ran out of uses or expired. Done milestones and the first time each code showed
 * are kept in the database.
 */
public final class MilestoneService implements Listener {

    public static final String MASK = "********";

    private final GenGiftCodePlugin plugin;
    private final File file;
    private YamlConfiguration yml = new YamlConfiguration();
    private YamlConfiguration bundled = new YamlConfiguration();
    private boolean enabled;
    private final List<Milestone> list = new ArrayList<>();
    private final Map<String, Database.MilestoneState> state = new HashMap<>();
    private final Set<String> warned = new HashSet<>();

    private BossBar bar;
    private BukkitTask task;
    private int current = -1;
    private boolean shown;
    private int online;
    private long lastAgain;

    public MilestoneService(GenGiftCodePlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "milestones.yml");
    }

    // ------------------------------------------------------------------ file

    public void load() {
        if (!file.exists()) plugin.saveResource("milestones.yml", false);
        bundled = new YamlConfiguration();
        try (InputStream in = plugin.getResource("milestones.yml")) {
            if (in != null) bundled.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException | InvalidConfigurationException ignored) {
        }
        yml = new YamlConfiguration();
        try {
            yml.load(file);
        } catch (IOException | InvalidConfigurationException e) {
            plugin.getLogger().severe("milestones.yml is broken (YAML error), milestones are off: " + e.getMessage());
            yml = null;
        }
        list.clear();
        enabled = false;
        if (yml != null) {
            enabled = yml.getBoolean("enabled", false);
            ConfigurationSection s = yml.getConfigurationSection("list");
            if (s != null) {
                for (String id : s.getKeys(false)) {
                    ConfigurationSection m = s.getConfigurationSection(id);
                    if (m == null) continue;
                    list.add(new Milestone(id, Math.max(1, m.getInt("players", 1)), m.getString("code", ""),
                            m.getString("color", str("default-color", "YELLOW")),
                            m.getString("revealed-color", str("default-revealed-color", "GREEN")),
                            Math.max(0, m.getInt("expire-after-reveal", 0))));
                }
            }
        }
        state.clear();
        try {
            state.putAll(plugin.db().milestones());
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not read milestone state", e);
        }
        current = -1;
        shown = false;
    }

    private String str(String path, String def) {
        if (yml != null && yml.contains(path)) return yml.getString(path, def);
        return bundled.getString(path, def);
    }

    private int num(String path, int def) {
        if (yml != null && yml.contains(path)) return yml.getInt(path, def);
        return bundled.getInt(path, def);
    }

    private boolean bool(String path, boolean def) {
        if (yml != null && yml.contains(path)) return yml.getBoolean(path, def);
        return bundled.getBoolean(path, def);
    }

    /** Writes enabled + the list back (comments of the file stay). */
    public void save() {
        if (yml == null) {
            plugin.getLogger().warning("milestones.yml was broken when read: not saved");
            return;
        }
        yml.set("enabled", enabled);
        yml.set("list", null);
        for (Milestone m : list) {
            String p = "list." + m.id();
            yml.set(p + ".players", m.players());
            yml.set(p + ".code", m.code());
            yml.set(p + ".color", m.color());
            yml.set(p + ".revealed-color", m.revealedColor());
            yml.set(p + ".expire-after-reveal", m.expireAfterReveal());
        }
        try {
            yml.save(file);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not save milestones.yml", e);
        }
    }

    // ------------------------------------------------------------------ running

    public void start() {
        stop();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, Math.max(5, num("update-ticks", 20)));
    }

    public void stop() {
        if (task != null) task.cancel();
        task = null;
        if (bar != null) {
            bar.removeAll();
            bar = null;
        }
    }

    /** Updates at once (after a redeem, an edit). */
    public void refresh() {
        if (task != null) tick();
    }

    public int countOnline() {
        boolean vanish = bool("count.exclude-vanished", true);
        boolean perm = bool("count.exclude-permission", true);
        int n = 0;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (vanish && vanished(p)) continue;
            if (perm && p.hasPermission("gengiftcode.milestone.ignore")) continue;
            n++;
        }
        return n;
    }

    private static boolean vanished(Player p) {
        for (MetadataValue v : p.getMetadata("vanished")) if (v.asBoolean()) return true;
        return false;
    }

    private void tick() {
        online = countOnline();
        if (!enabled || list.isEmpty()) {
            current = -1;
            hideBar();
            return;
        }
        long now = System.currentTimeMillis();
        MilestonePlan.Result r = MilestonePlan.plan(list, doneIds(), m -> {
            boolean missing = plugin.codes().get(m.code()) == null;
            if (missing && warned.add(m.id())) {
                plugin.getLogger().warning("milestones.yml " + m.id() + ": code '" + m.code() + "' does not exist, skipped");
            }
            return missing;
        }, m -> ended(m, now));
        for (String id : r.newlyDone()) {
            Database.MilestoneState old = state.getOrDefault(id, new Database.MilestoneState(false, 0));
            Database.MilestoneState s = new Database.MilestoneState(true, old.firstReveal());
            state.put(id, s);
            plugin.db().saveMilestone(id, s);
        }
        int before = current;
        current = r.current();
        if (current < 0) {
            if (!r.newlyDone().isEmpty()) broadcast("milestone.all-done");
            hideBar();
            return;
        }
        Milestone m = list.get(current);
        if (before != current) {
            shown = false;
            if (before >= 0 && !r.newlyDone().isEmpty()) {
                broadcast("milestone.next", "target", Numbers.format(m.players()));
            }
        }
        boolean nowShown = online >= m.players();
        if (nowShown && !shown) {
            if (firstReveal(m) == 0) {
                Database.MilestoneState s = new Database.MilestoneState(false, now);
                state.put(m.id(), s);
                plugin.db().saveMilestone(m.id(), s);
                reveal(m, "milestone.reveal");
            } else if (now - lastAgain >= num("again-cooldown", 60) * 1000L) {
                lastAgain = now;
                reveal(m, "milestone.again");
            }
        }
        shown = nowShown;
        showBar(m);
    }

    private Set<String> doneIds() {
        Set<String> out = new HashSet<>();
        for (Map.Entry<String, Database.MilestoneState> e : state.entrySet()) if (e.getValue().done()) out.add(e.getKey());
        return out;
    }

    private boolean ended(Milestone m, long now) {
        GiftCode c = plugin.codes().get(m.code());
        if (c == null) return false;
        if (c.maxUses >= 0 && plugin.ledger().total(c.name()) >= c.maxUses) return true;
        long exp = expiryOf(m, c);
        return exp > 0 && now >= exp;
    }

    private long firstReveal(Milestone m) {
        Database.MilestoneState s = state.get(m.id());
        return s == null ? 0 : s.firstReveal();
    }

    /** The code's expiry, earlier when the milestone ends it ({@code expire-after-reveal}). */
    private long expiryOf(Milestone m, GiftCode c) {
        long exp = c.expiry;
        long first = firstReveal(m);
        if (m.expireAfterReveal() > 0 && first > 0) {
            long end = first + m.expireAfterReveal() * 60_000L;
            exp = exp <= 0 ? end : Math.min(exp, end);
        }
        return exp;
    }

    private void reveal(Milestone m, String key) {
        GiftCode c = plugin.codes().get(m.code());
        Object[] kv = {"code", m.code(), "target", Numbers.format(m.players()), "online", Numbers.format(online),
                "left", c == null ? "?" : usesLeft(c), "command", "/giftcode " + m.code()};
        for (Player p : Bukkit.getOnlinePlayers()) {
            for (String line : plugin.messages().lines(key + "-chat", kv)) {
                if (line.isEmpty()) continue;
                p.sendMessage(Text.component(line).clickEvent(
                        net.kyori.adventure.text.event.ClickEvent.suggestCommand("/giftcode " + m.code())));
            }
            String title = plugin.messages().raw(key + "-title", kv);
            String sub = plugin.messages().raw(key + "-subtitle", kv);
            if (!title.isEmpty() || !sub.isEmpty()) {
                p.showTitle(net.kyori.adventure.title.Title.title(Text.component(title), Text.component(sub)));
            }
            plugin.sounds().play(p, key.endsWith("again") ? "milestone-again" : "milestone-reveal");
        }
    }

    private void broadcast(String key, Object... kv) {
        for (Player p : Bukkit.getOnlinePlayers()) plugin.messages().send(p, key, kv);
    }

    public String usesLeft(GiftCode c) {
        if (c.maxUses < 0) return plugin.messages().raw("unlimited");
        return Numbers.format(Math.max(0, c.maxUses - plugin.ledger().total(c.name())));
    }

    private void showBar(Milestone m) {
        GiftCode c = plugin.codes().get(m.code());
        if (c == null) {
            hideBar();
            return;
        }
        boolean everShown = firstReveal(m) > 0;
        String key = shown ? (c.maxUses < 0 ? "bossbar.revealed-unlimited" : "bossbar.revealed")
                : everShown ? "bossbar.hidden" : "bossbar.waiting";
        int need = Math.max(0, m.players() - online);
        String title = plugin.messages().get(key, "online", Numbers.format(online), "target", Numbers.format(m.players()),
                "need", Numbers.format(need), "code", shown ? m.code() : MASK, "left", usesLeft(c),
                "max", Numbers.format(Math.max(0, c.maxUses)));
        double progress;
        if (shown) {
            progress = c.maxUses <= 0 ? 1.0
                    : Math.max(0, c.maxUses - plugin.ledger().total(c.name())) / (double) c.maxUses;
        } else {
            progress = Math.min(1.0, online / (double) Math.max(1, m.players()));
        }
        BarColor color = color(shown ? m.revealedColor() : m.color(), shown ? BarColor.GREEN : BarColor.YELLOW);
        if (bar == null) {
            bar = Bukkit.createBossBar(title, color, style());
        }
        bar.setTitle(title);
        bar.setColor(color);
        bar.setStyle(style());
        bar.setProgress(Math.max(0, Math.min(1, progress)));
        bar.setVisible(true);
        for (Player p : Bukkit.getOnlinePlayers()) if (!bar.getPlayers().contains(p)) bar.addPlayer(p);
    }

    private BarStyle style() {
        try {
            return BarStyle.valueOf(str("bossbar-style", "SOLID").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return BarStyle.SOLID;
        }
    }

    public static BarColor color(String s, BarColor def) {
        try {
            return BarColor.valueOf(s.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException | NullPointerException e) {
            return def;
        }
    }

    private void hideBar() {
        if (bar != null) {
            bar.removeAll();
            bar.setVisible(false);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        if (bar != null && bar.isVisible()) bar.addPlayer(e.getPlayer());
    }

    // ------------------------------------------------------------------ queries

    /** Whether a code is a milestone code, and playable. */
    public RedeemRules.Gate gate(String code) {
        Milestone m = milestoneOf(code);
        if (m == null) return RedeemRules.Gate.NONE;
        Milestone cur = current();
        if (enabled && cur != null && cur.code().equals(code) && firstReveal(cur) > 0) return RedeemRules.Gate.OPEN;
        return RedeemRules.Gate.LOCKED;
    }

    /** The milestone using this code (the current one first). */
    public Milestone milestoneOf(String code) {
        Milestone cur = current();
        if (cur != null && cur.code().equals(code)) return cur;
        for (Milestone m : list) if (m.code().equals(code)) return m;
        return null;
    }

    /** A code's expiry with its milestone's {@code expire-after-reveal}. */
    public long expiry(GiftCode c) {
        long exp = c.expiry;
        for (Milestone m : list) {
            if (!m.code().equals(c.name())) continue;
            long e = expiryOf(m, c);
            if (e > 0) exp = exp <= 0 ? e : Math.min(exp, e);
        }
        return exp;
    }

    public Milestone current() {
        return enabled && current >= 0 && current < list.size() ? list.get(current) : null;
    }

    /** The current code shows (enough players online now). */
    public boolean shown() {
        return current() != null && shown;
    }

    public int online() {
        return online;
    }

    public boolean enabled() {
        return enabled;
    }

    public List<Milestone> list() {
        return List.copyOf(list);
    }

    public boolean done(String id) {
        Database.MilestoneState s = state.get(id);
        return s != null && s.done();
    }

    public long firstRevealOf(String id) {
        Database.MilestoneState s = state.get(id);
        return s == null ? 0 : s.firstReveal();
    }

    // ------------------------------------------------------------------ admin edits

    public void setEnabled(boolean on) {
        enabled = on;
        save();
        refresh();
        if (!on) hideBar();
    }

    public Milestone add(int players, String code) {
        String id = "moc" + players;
        int n = 2;
        while (find(id) != null) id = "moc" + players + "-" + n++;
        Milestone m = new Milestone(id, Math.max(1, players), code, str("default-color", "YELLOW"),
                str("default-revealed-color", "GREEN"), 0);
        list.add(m);
        save();
        refresh();
        return m;
    }

    public Milestone find(String id) {
        for (Milestone m : list) if (m.id().equals(id)) return m;
        return null;
    }

    public void update(Milestone m) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id().equals(m.id())) {
                list.set(i, m);
                warned.remove(m.id());
            }
        }
        save();
        refresh();
    }

    public void remove(String id) {
        list.removeIf(m -> m.id().equals(id));
        state.remove(id);
        plugin.db().deleteMilestone(id);
        save();
        refresh();
    }

    /** Moves a milestone up (-1) or down (+1) in the order. */
    public void move(String id, int delta) {
        for (int i = 0; i < list.size(); i++) {
            if (!list.get(i).id().equals(id)) continue;
            int j = i + delta;
            if (j < 0 || j >= list.size()) return;
            Milestone m = list.remove(i);
            list.add(j, m);
            save();
            refresh();
            return;
        }
    }

    /** Ends the current milestone now (its code stays locked); the next one runs. */
    public boolean skipCurrent() {
        Milestone m = current();
        if (m == null) return false;
        Database.MilestoneState s = new Database.MilestoneState(true, firstReveal(m));
        state.put(m.id(), s);
        plugin.db().saveMilestone(m.id(), s);
        refresh();
        return true;
    }

    /** Opens a done milestone again (also forgets when its code first showed). */
    public void reopen(String id) {
        Database.MilestoneState s = new Database.MilestoneState(false, 0);
        state.put(id, s);
        plugin.db().saveMilestone(id, s);
        current = -1;
        refresh();
    }

    /** A code was renamed: milestones follow it. */
    public void renamed(String from, String to) {
        boolean changed = false;
        for (int i = 0; i < list.size(); i++) {
            Milestone m = list.get(i);
            if (m.code().equals(from)) {
                list.set(i, m.withCode(to));
                changed = true;
            }
        }
        if (changed) save();
    }
}
