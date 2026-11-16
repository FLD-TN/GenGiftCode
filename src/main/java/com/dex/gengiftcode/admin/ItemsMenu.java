package com.dex.gengiftcode.admin;

import com.dex.gengiftcode.GenGiftCodePlugin;
import com.dex.gengiftcode.code.GiftCode;
import com.dex.gengiftcode.gui.Menu;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The items of a code ({@code admin-items.layout}): O = the item area, used like a chest (put items in from your
 * inventory, take them out to remove, change amounts); players get exactly these items. S save, C cancel (changes
 * dropped, items you put in come back), X empty, B back, I help. Closing the menu saves (like GiftCode24).
 */
public final class ItemsMenu extends Menu {

    private final GiftCode code;
    private final Menu back;
    private final List<ItemStack> original = new ArrayList<>();
    private final Set<Integer> area = new HashSet<>();
    private boolean filled;
    private boolean discard;

    public ItemsMenu(GenGiftCodePlugin plugin, Player viewer, GiftCode code, Menu back) {
        super(plugin, viewer, "admin-items");
        this.code = code;
        this.back = back;
        for (ItemStack i : code.items) original.add(i.clone());
    }

    @Override
    protected String title() {
        return gui().str(path + ".title", "%code%").replace("%code%", code.name());
    }

    @Override
    protected Menu parent() {
        return back;
    }

    @Override
    protected void clearButtons() {
        Inventory inv = inventory();
        for (int s = 0; s < inv.getSize(); s++) if (!area.contains(s)) inv.setItem(s, null);
    }

    @Override
    protected void draw() {
        if (!filled) {
            filled = true;
            area.clear();
            for (int s : layout.all('O')) area.add(s);
            int[] slots = layout.all('O');
            for (int i = 0; i < code.items.size() && i < slots.length; i++) inventory().setItem(slots[i], code.items.get(i).clone());
            if (code.items.size() > slots.length) {
                plugin.messages().send(viewer, "admin.items-too-many", "max", slots.length);
            }
        }
        button('I', "info", Material.BOOK, null, "code", code.name());
        button('S', "save", Material.LIME_CONCRETE, c -> {
            save();
            plugin.messages().send(viewer, "admin.items-saved", "code", code.name(), "count", code.items.size());
            plugin.sounds().play(viewer, "success");
        });
        button('C', "cancel", Material.RED_CONCRETE, c -> {
            discard = true;
            returnAdded();
            plugin.messages().send(viewer, "admin.items-cancelled", "code", code.name());
            back();
        });
        button('X', "clear", Material.LAVA_BUCKET, c -> {
            for (int s : area) inventory().setItem(s, null);
        });
        button('B', "back", Material.ARROW, c -> back());
    }

    private List<ItemStack> current() {
        List<ItemStack> out = new ArrayList<>();
        for (int s : layout.all('O')) {
            ItemStack i = inventory().getItem(s);
            if (i != null && !i.getType().isAir()) out.add(i.clone());
        }
        return out;
    }

    private void save() {
        if (plugin.codes().get(code.name()) != code) return;
        code.items = current();
        plugin.saveCodes();
    }

    /** Cancel: items in the menu that were not the code's before go back to the admin. */
    private void returnAdded() {
        List<ItemStack> left = new ArrayList<>();
        for (ItemStack i : original) left.add(i.clone());
        for (ItemStack now : current()) {
            ItemStack match = null;
            for (ItemStack o : left) {
                if (o.isSimilar(now)) {
                    match = o;
                    break;
                }
            }
            if (match == null) {
                give(now);
                continue;
            }
            int keep = Math.min(match.getAmount(), now.getAmount());
            match.setAmount(match.getAmount() - keep);
            if (match.getAmount() <= 0) left.remove(match);
            if (now.getAmount() > keep) {
                ItemStack extra = now.clone();
                extra.setAmount(now.getAmount() - keep);
                give(extra);
            }
        }
        for (int s : area) inventory().setItem(s, null);
    }

    private void give(ItemStack i) {
        Map<Integer, ItemStack> rest = viewer.getInventory().addItem(i);
        for (ItemStack r : rest.values()) viewer.getWorld().dropItem(viewer.getLocation(), r);
    }

    @Override
    public void click(InventoryClickEvent e) {
        Inventory top = inventory();
        if (e.getClickedInventory() == top) {
            if (area.contains(e.getRawSlot())) {
                if (e.getAction() == InventoryAction.COLLECT_TO_CURSOR) e.setCancelled(true);
                return; // like a chest
            }
            super.click(e);
            return;
        }
        if (e.getClickedInventory() == null) return;
        // the admin's own inventory
        if (e.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY) {
            e.setCancelled(true);
            ItemStack moving = e.getCurrentItem();
            if (moving == null || moving.getType().isAir()) return;
            ItemStack rest = moving.clone();
            for (int s : layout.all('O')) {
                if (rest.getAmount() <= 0) break;
                ItemStack in = top.getItem(s);
                if (in != null && !in.getType().isAir() && in.isSimilar(rest)) {
                    int room = in.getMaxStackSize() - in.getAmount();
                    int put = Math.min(room, rest.getAmount());
                    if (put > 0) {
                        in.setAmount(in.getAmount() + put);
                        rest.setAmount(rest.getAmount() - put);
                    }
                }
            }
            for (int s : layout.all('O')) {
                if (rest.getAmount() <= 0) break;
                ItemStack in = top.getItem(s);
                if (in == null || in.getType().isAir()) {
                    top.setItem(s, rest.clone());
                    rest.setAmount(0);
                }
            }
            e.setCurrentItem(rest.getAmount() <= 0 ? null : rest);
            return;
        }
        if (e.getAction() == InventoryAction.COLLECT_TO_CURSOR) e.setCancelled(true);
    }

    @Override
    public void drag(InventoryDragEvent e) {
        int size = inventory().getSize();
        for (int raw : e.getRawSlots()) {
            if (raw < size && !area.contains(raw)) {
                e.setCancelled(true);
                return;
            }
        }
    }

    @Override
    public void closed(InventoryCloseEvent e) {
        if (!discard) save();
    }
}
