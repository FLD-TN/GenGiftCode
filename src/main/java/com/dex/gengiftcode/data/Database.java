package com.dex.gengiftcode.data;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Level;

/**
 * {@code data/gengiftcode.db} (SQLite): every redeem (code, player, IP of that redeem, time) and the state of the online
 * milestones. Reads at start are on the main thread; writes go to one background thread in order. Every redeem is also
 * a line of {@code data/redeem.log}.
 */
public final class Database {

    public record Redeem(String code, UUID uuid, String name, String ip, long at) {
    }

    public record MilestoneState(boolean done, long firstReveal) {
    }

    private final Plugin plugin;
    private final File folder;
    private final ExecutorService writer = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "GenGiftCode-db");
        t.setDaemon(true);
        return t;
    });
    private Connection conn;

    public Database(Plugin plugin, File folder) {
        this.plugin = plugin;
        this.folder = folder;
    }

    public void open() throws SQLException {
        folder.mkdirs();
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException ignored) {
            // the driver registers itself on newer servers
        }
        conn = DriverManager.getConnection("jdbc:sqlite:" + new File(folder, "gengiftcode.db").getAbsolutePath());
        try (Statement st = conn.createStatement()) {
            st.execute("PRAGMA journal_mode=WAL");
            st.execute("CREATE TABLE IF NOT EXISTS redeems (id INTEGER PRIMARY KEY AUTOINCREMENT, code TEXT NOT NULL, "
                    + "uuid TEXT NOT NULL, name TEXT, ip TEXT, at INTEGER NOT NULL)");
            st.execute("CREATE INDEX IF NOT EXISTS redeems_code ON redeems(code, at)");
            st.execute("CREATE TABLE IF NOT EXISTS milestones (id TEXT PRIMARY KEY, done INTEGER NOT NULL DEFAULT 0, "
                    + "first_reveal INTEGER NOT NULL DEFAULT 0)");
        }
    }

    /** Fills the ledger with every redeem (main thread, at start / reload). */
    public void load(Ledger ledger) throws SQLException {
        ledger.reset();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT code, uuid, ip FROM redeems")) {
            while (rs.next()) {
                UUID u;
                try {
                    u = UUID.fromString(rs.getString(2));
                } catch (IllegalArgumentException e) {
                    u = null;
                }
                ledger.add(rs.getString(1), u, rs.getString(3));
            }
        }
    }

    public Map<String, MilestoneState> milestones() throws SQLException {
        Map<String, MilestoneState> out = new HashMap<>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT id, done, first_reveal FROM milestones")) {
            while (rs.next()) out.put(rs.getString(1), new MilestoneState(rs.getInt(2) != 0, rs.getLong(3)));
        }
        return out;
    }

    public void saveMilestone(String id, MilestoneState s) {
        write(c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO milestones(id, done, first_reveal) VALUES(?,?,?) "
                    + "ON CONFLICT(id) DO UPDATE SET done = excluded.done, first_reveal = excluded.first_reveal")) {
                ps.setString(1, id);
                ps.setInt(2, s.done() ? 1 : 0);
                ps.setLong(3, s.firstReveal());
                ps.executeUpdate();
            }
        });
    }

    public void deleteMilestone(String id) {
        write(c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM milestones WHERE id = ?")) {
                ps.setString(1, id);
                ps.executeUpdate();
            }
        });
    }

    public void insert(Redeem r) {
        write(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO redeems(code, uuid, name, ip, at) VALUES(?,?,?,?,?)")) {
                ps.setString(1, r.code());
                ps.setString(2, r.uuid().toString());
                ps.setString(3, r.name());
                ps.setString(4, r.ip());
                ps.setLong(5, r.at());
                ps.executeUpdate();
            }
            log(r);
        });
    }

    public void deleteCode(String code) {
        write(c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM redeems WHERE code = ?")) {
                ps.setString(1, code);
                ps.executeUpdate();
            }
        });
    }

    public void renameCode(String from, String to) {
        write(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE redeems SET code = ? WHERE code = ?")) {
                ps.setString(1, to);
                ps.setString(2, from);
                ps.executeUpdate();
            }
        });
    }

    /** Redeems of a code, newest first; the callback runs on the main thread. */
    public void recent(String code, int offset, int limit, Consumer<List<Redeem>> done) {
        write(c -> {
            List<Redeem> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT code, uuid, name, ip, at FROM redeems WHERE code = ? "
                    + "ORDER BY at DESC, id DESC LIMIT ? OFFSET ?")) {
                ps.setString(1, code);
                ps.setInt(2, limit);
                ps.setInt(3, offset);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        UUID u;
                        try {
                            u = UUID.fromString(rs.getString(2));
                        } catch (IllegalArgumentException e) {
                            continue;
                        }
                        out.add(new Redeem(rs.getString(1), u, rs.getString(3), rs.getString(4), rs.getLong(5)));
                    }
                }
            }
            if (plugin.isEnabled()) Bukkit.getScheduler().runTask(plugin, () -> done.accept(out));
        });
    }

    private interface Job {
        void run(Connection c) throws SQLException;
    }

    private void write(Job job) {
        if (writer.isShutdown()) return;
        writer.execute(() -> {
            try {
                job.run(conn);
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Database error", e);
            }
        });
    }

    private void log(Redeem r) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        try (PrintWriter w = new PrintWriter(new FileWriter(new File(folder, "redeem.log"), StandardCharsets.UTF_8, true))) {
            w.println(f.format(new Date(r.at())) + " " + r.code() + " " + r.name() + " " + r.uuid() + " " + r.ip());
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "Could not write redeem.log", e);
        }
    }

    /** Waits until every write sent so far is done (before reading the database again). */
    public void flush() {
        if (writer.isShutdown()) return;
        try {
            writer.submit(() -> {
            }).get(10, TimeUnit.SECONDS);
        } catch (Exception e) {
            plugin.getLogger().warning("Database writes still running: " + e);
        }
    }

    /** Finishes every write, then closes. */
    public void close() {
        writer.shutdown();
        try {
            if (!writer.awaitTermination(10, TimeUnit.SECONDS)) plugin.getLogger().warning("Database writes timed out");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        try {
            if (conn != null) conn.close();
        } catch (SQLException ignored) {
        }
    }
}
