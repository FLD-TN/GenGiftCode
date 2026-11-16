package com.dex.gengiftcode.gui;

import com.dex.gengiftcode.config.Yaml;
import com.dex.gengiftcode.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Menu icons from gui.yml: {@code material}, {@code name}, {@code lore}, {@code glow}; {@code %key%} placeholders.
 * A material this server version does not know falls back to the default (once in the console).
 */
public final class Icons {

    private static final Set<String> WARNED = new HashSet<>();
    private static Logger log = Logger.getLogger("GenGiftCode");
    /** ItemMeta#setEnchantmentGlintOverride (1.20.5+); null on older servers (no glow there). */
    private static final Method GLINT;

    static {
        Method m = null;
        try {
            m = ItemMeta.class.getMethod("setEnchantmentGlintOverride", Boolean.class);
        } catch (NoSuchMethodException ignored) {
        }
        GLINT = m;
    }

    private Icons() {
    }

    public static void logger(Logger l) {
        log = l;
    }

    public static Material material(String name, Material fallback) {
        if (name == null || name.isBlank()) return fallback;
        Material m = Material.matchMaterial(name.trim().toUpperCase(Locale.ROOT));
        if (m == null || !m.isItem() || m.isAir()) {
            if (WARNED.add(name)) log.warning("[gui.yml] unknown material '" + name + "', using " + fallback);
            return fallback;
        }
        return m;
    }

    public static ItemStack of(Yaml gui, String path, Material fallback, Object... kv) {
        return of(material(gui.str(path + ".material", ""), fallback), gui.str(path + ".name", " "),
                gui.list(path + ".lore"), gui.bool(path + ".glow", false), kv);
    }

    /** Same with extra lines put where the lore has {@code token} alone on a line. */
    public static ItemStack of(Yaml gui, String path, Material fallback, String token, List<String> extra,
                               Object... kv) {
        List<String> lore = Text.expand(gui.list(path + ".lore"), token, extra);
        return of(material(gui.str(path + ".material", ""), fallback), gui.str(path + ".name", " "), lore,
                gui.bool(path + ".glow", false), kv);
    }

    public static Component line(String s) {
        return Text.component(s).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static ItemStack of(Material m, String name, List<String> lore, boolean glow, Object... kv) {
        ItemStack i = new ItemStack(m);
        ItemMeta meta = i.getItemMeta();
        if (meta == null) return i;
        meta.displayName(line(Text.fill(name, kv)));
        List<Component> l = new ArrayList<>();
        for (String s : lore) l.add(line(Text.fill(s, kv)));
        meta.lore(l);
        if (glow) glow(meta);
        meta.addItemFlags(ItemFlag.values());
        i.setItemMeta(meta);
        return i;
    }

    private static void glow(ItemMeta meta) {
        if (GLINT == null) return;
        try {
            GLINT.invoke(meta, Boolean.TRUE);
        } catch (ReflectiveOperationException ignored) {
        }
    }

    /** A player head icon (the item as it is when it is not a head). */
    public static ItemStack head(ItemStack base, OfflinePlayer owner) {
        if (base.getType() != Material.PLAYER_HEAD || owner == null) return base;
        if (base.getItemMeta() instanceof SkullMeta sm) {
            sm.setOwningPlayer(owner);
            base.setItemMeta(sm);
        }
        return base;
    }

    /** Adds lines at the end of an item's lore (copies of reward items in the menus). */
    public static ItemStack addLore(ItemStack i, List<String> lines) {
        ItemMeta meta = i.getItemMeta();
        if (meta == null) return i;
        List<Component> l = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        for (String s : lines) l.add(line(s));
        meta.lore(l);
        i.setItemMeta(meta);
        return i;
    }
}
