package com.dex.gengiftcode.code;

import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * One code of codes.yml. Uses already made live in the database ({@link com.dex.gengiftcode.data.Ledger}), the file
 * only holds the limits.
 */
public final class GiftCode {

    private String name;
    public boolean enabled = true;
    /** Total uses, -1 = no limit. */
    public int maxUses = 100;
    /** Uses per player, -1 = no limit. */
    public int playerMaxUses = 1;
    /** Uses per IP, 0 (or less) = off. */
    public int ipMaxUses = 1;
    /** Minutes of play (vanilla statistic), 0 = off. */
    public int requiredPlaytime = 0;
    public String permission = "";
    /** Epoch ms; 0 = open now / never expires. */
    public long start = 0;
    public long expiry = 0;
    /** Shown in /giftcode list and the player menu. */
    public boolean listed = true;
    public List<String> commands = new ArrayList<>();
    public List<String> messages = new ArrayList<>();
    public List<ItemStack> items = new ArrayList<>();

    public GiftCode(String name) {
        this.name = name;
    }

    public String name() {
        return name;
    }

    void rename(String name) {
        this.name = name;
    }

    public boolean hasPermission() {
        return permission != null && !permission.isBlank();
    }

    public boolean unlimited() {
        return maxUses < 0;
    }

    /** Same settings and rewards under another name. */
    public GiftCode copy(String newName) {
        GiftCode c = new GiftCode(newName);
        c.enabled = enabled;
        c.maxUses = maxUses;
        c.playerMaxUses = playerMaxUses;
        c.ipMaxUses = ipMaxUses;
        c.requiredPlaytime = requiredPlaytime;
        c.permission = permission;
        c.start = start;
        c.expiry = expiry;
        c.listed = listed;
        c.commands = new ArrayList<>(commands);
        c.messages = new ArrayList<>(messages);
        c.items = new ArrayList<>();
        for (ItemStack i : items) c.items.add(i.clone());
        return c;
    }
}
