package com.dex.gengiftcode.code;

import com.dex.gengiftcode.util.Times;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * codes.yml: every code in file order. Names are exact (case-sensitive). The menus write the file at once; editing it by
 * hand and {@code /gca reload} works too. Items are Paper {@code serializeAsBytes} in base64 (every component kept).
 */
public final class CodeStore {

    private final File file;
    private final Logger log;
    private final Map<String, GiftCode> codes = new LinkedHashMap<>();
    /** Codes whose items could not be read (newer server version...): never written back, so nothing is lost. */
    private final java.util.Set<String> brokenItems = new java.util.HashSet<>();
    private YamlConfiguration lastRead = new YamlConfiguration();

    public CodeStore(File file, Logger log) {
        this.file = file;
        this.log = log;
    }

    public void load() {
        codes.clear();
        brokenItems.clear();
        YamlConfiguration y = new YamlConfiguration();
        if (file.exists()) {
            try {
                y.load(file);
            } catch (IOException | InvalidConfigurationException e) {
                log.severe("codes.yml is broken (YAML error), no code loaded and the file is not overwritten: "
                        + e.getMessage());
                lastRead = null;
                return;
            }
        }
        lastRead = y;
        for (String name : y.getKeys(false)) {
            ConfigurationSection s = y.getConfigurationSection(name);
            if (s == null) continue;
            GiftCode c = new GiftCode(name);
            c.enabled = s.getBoolean("enabled", true);
            c.maxUses = s.getInt("max-uses", -1);
            c.playerMaxUses = s.getInt("player-max-uses", 1);
            // owner 01/12/2026: a code without the line is limited to 1 per IP (cracked server: alts); 0 written = off
            c.ipMaxUses = s.getInt("ip-max-uses", s.getInt("player-max-uses-perip", 1));
            c.requiredPlaytime = Math.max(0, s.getInt("required-playtime", 0));
            c.permission = s.getString("permission", "");
            c.start = date(name, "start", s.getString("start", ""));
            c.expiry = date(name, "expiry", s.getString("expiry", ""));
            c.listed = s.getBoolean("listed", true);
            c.commands = new ArrayList<>(s.getStringList("commands"));
            c.messages = new ArrayList<>(s.isList("messages") ? s.getStringList("messages") : s.getStringList("message"));
            for (String b64 : s.getStringList("items")) {
                try {
                    c.items.add(ItemStack.deserializeBytes(Base64.getDecoder().decode(b64)));
                } catch (Throwable t) {
                    brokenItems.add(name);
                    log.log(Level.WARNING, "codes.yml " + name + ": an item could not be read ("
                            + t.getClass().getSimpleName() + "), the code is not saved until fixed");
                }
            }
            codes.put(name, c);
        }
    }

    private long date(String code, String key, String s) {
        long t = Times.parseDate(s);
        if (t < 0) {
            log.warning("codes.yml " + code + "." + key + ": '" + s + "' is not a date (yyyy-MM-dd HH:mm), ignored");
            return 0;
        }
        return t;
    }

    /** Writes every code (atomic: a temp file then a move). */
    public void save() {
        if (lastRead == null) {
            log.warning("codes.yml was broken when read: not saved, fix the file and /gca reload");
            return;
        }
        YamlConfiguration y = new YamlConfiguration();
        for (GiftCode c : codes.values()) {
            if (brokenItems.contains(c.name())) {
                ConfigurationSection old = lastRead.getConfigurationSection(c.name());
                if (old != null) {
                    y.set(c.name(), old);
                    continue;
                }
            }
            ConfigurationSection s = y.createSection(c.name());
            s.set("enabled", c.enabled);
            s.set("max-uses", c.maxUses);
            s.set("player-max-uses", c.playerMaxUses);
            s.set("ip-max-uses", c.ipMaxUses);
            s.set("required-playtime", c.requiredPlaytime);
            s.set("permission", c.permission == null ? "" : c.permission);
            s.set("start", Times.store(c.start));
            s.set("expiry", Times.store(c.expiry));
            s.set("listed", c.listed);
            s.set("commands", c.commands);
            s.set("messages", c.messages);
            List<String> items = new ArrayList<>();
            for (ItemStack i : c.items) {
                if (i == null || i.getType().isAir()) continue;
                items.add(Base64.getEncoder().encodeToString(i.serializeAsBytes()));
            }
            s.set("items", items);
        }
        y.options().setHeader(List.of(
                "GenGiftCode - codes.yml: mỗi mã 1 mục, tên mã phân biệt chữ hoa / thường.",
                "Sửa bằng menu /gca (tự ghi file). Sửa tay xong gõ /gca reload.",
                "max-uses: tổng lượt (-1 = không giới hạn); player-max-uses: lượt mỗi người (-1 = không giới hạn);",
                "ip-max-uses: lượt mỗi IP (0 = tắt); required-playtime: phút chơi cần có (0 = tắt);",
                "start / expiry: 'yyyy-MM-dd HH:mm' (trống = mở ngay / không hết hạn); listed: hiện trong /giftcode list;",
                "commands: lệnh console (%player% %uuid% %code%); messages: tin nhắn gửi người nhập;",
                "items: vật phẩm do menu ghi, không sửa tay."));
        try {
            File parent = file.getParentFile();
            if (parent != null) parent.mkdirs();
            File tmp = new File(parent, file.getName() + ".tmp");
            y.save(tmp);
            try {
                Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicFailed) {
                Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            lastRead = y;
        } catch (IOException e) {
            log.log(Level.SEVERE, "Could not save codes.yml", e);
        }
    }

    /** Exact name. */
    public GiftCode get(String name) {
        return name == null ? null : codes.get(name);
    }

    /** A code with these letters in any case (admin commands are forgiving, players are not). */
    public GiftCode find(String name) {
        GiftCode c = get(name);
        if (c != null || name == null) return c;
        for (GiftCode x : codes.values()) if (x.name().equalsIgnoreCase(name)) return x;
        return null;
    }

    public Collection<GiftCode> all() {
        return codes.values();
    }

    public Collection<String> names() {
        return codes.keySet();
    }

    public void add(GiftCode c) {
        codes.put(c.name(), c);
    }

    public void remove(String name) {
        codes.remove(name);
        brokenItems.remove(name);
    }

    /** Renames keeping the place in the file. */
    public void rename(GiftCode c, String newName) {
        String oldName = c.name();
        Map<String, GiftCode> copy = new LinkedHashMap<>(codes);
        codes.clear();
        for (Map.Entry<String, GiftCode> e : copy.entrySet()) {
            if (e.getValue() == c) {
                c.rename(newName);
                codes.put(newName, c);
            } else {
                codes.put(e.getKey(), e.getValue());
            }
        }
        if (brokenItems.remove(oldName)) brokenItems.add(newName);
    }

    public boolean brokenItems(String name) {
        return brokenItems.contains(name);
    }
}
