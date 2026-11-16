package com.dex.gengiftcode.util;

import com.dex.gengiftcode.config.Yaml;
import org.bukkit.entity.Player;

import java.util.Locale;

/**
 * Sounds of config.yml {@code sounds.<key>}: {@code 'entity.player.levelup:1:1.2'} (key:volume:pitch), {@code ''} =
 * none. Played by key name (the {@code Sound} type changed between 1.20 and 1.21, names did not).
 */
public final class Sounds {

    private Yaml cfg;

    public Sounds(Yaml cfg) {
        this.cfg = cfg;
    }

    public void reload(Yaml cfg) {
        this.cfg = cfg;
    }

    public void play(Player p, String key) {
        String s = cfg.str("sounds." + key, "").trim();
        if (s.isEmpty() || p == null) return;
        String[] parts = s.split(":");
        String name = parts[0].toLowerCase(Locale.ROOT).replace('_', '.');
        // "minecraft:entity..." keeps its namespace
        int idx = 1;
        if (name.equals("minecraft") && parts.length > 1) {
            name = parts[1].toLowerCase(Locale.ROOT);
            idx = 2;
        } else if (parts[0].contains(".")) {
            name = parts[0].toLowerCase(Locale.ROOT);
        }
        float vol = parts.length > idx ? parse(parts[idx], 1f) : 1f;
        float pitch = parts.length > idx + 1 ? parse(parts[idx + 1], 1f) : 1f;
        try {
            p.playSound(p.getLocation(), name, vol, pitch);
        } catch (Throwable ignored) {
        }
    }

    private static float parse(String s, float def) {
        try {
            return Float.parseFloat(s.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }
}
