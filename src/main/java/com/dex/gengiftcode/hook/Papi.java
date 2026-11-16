package com.dex.gengiftcode.hook;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

/** PlaceholderAPI in texts when it is installed (its classes are only touched then). */
public final class Papi {

    private static boolean on;

    private Papi() {
    }

    public static void detect() {
        on = Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI");
    }

    public static boolean on() {
        return on;
    }

    public static String apply(OfflinePlayer p, String s) {
        if (!on || p == null || s == null || s.indexOf('%') < 0) return s;
        try {
            return me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(p, s);
        } catch (Throwable t) {
            return s;
        }
    }
}
