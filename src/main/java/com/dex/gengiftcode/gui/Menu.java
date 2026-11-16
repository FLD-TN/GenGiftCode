package com.dex.gengiftcode.gui;

import com.dex.gengiftcode.GenGiftCodePlugin;
import com.dex.gengiftcode.config.Yaml;
import com.dex.gengiftcode.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;

/**
 * A chest menu of this plugin: positions from a {@link Layout} of gui.yml ({@code <path>.layout}), texts under
 * {@code <path>}, one handler per slot. Clicks are cancelled unless a menu allows them ({@link ItemsMenu}).
 */
public abstract class Menu implements InventoryHolder {

    public interface Handler {
        void click(ClickType click);
    }

    protected final GenGiftCodePlugin plugin;
    protected final Player viewer;
    protected final String path;
    protected Layout layout;
    private Inventory inventory;
    private final Map<Integer, Handler> handlers = new HashMap<>();

    protected Menu(GenGiftCodePlugin plugin, Player viewer, String path) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.path = path;
    }

    protected Yaml gui() {
        return plugin.gui();
    }

    protected String title() {
        return gui().str(path + ".title", path);
    }

    protected abstract void draw();

    public void open() {
        layout = Layout.menu(gui(), path);
        inventory = Bukkit.createInventory(this, layout.rows() * 9, Text.component(title()));
        render();
        viewer.openInventory(inventory);
    }

    /** Opens another menu on the next tick (never inside a click event). */
    protected void go(Menu next) {
        Bukkit.getScheduler().runTask(plugin, next::open);
    }

    /** Closes this menu on the next tick, then runs {@code then} (chat input...). */
    protected void closeThen(Runnable then) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            viewer.closeInventory();
            then.run();
        });
    }

    public void redraw() {
        if (inventory == null) return;
        render();
    }

    private void render() {
        handlers.clear();
        clearButtons();
        for (int s : layout.all('#')) inventory.setItem(s, filler());
        draw();
    }

    /** Empties the menu before drawing (the items editor keeps its item area). */
    protected void clearButtons() {
        inventory.clear();
    }

    protected Inventory inventory() {
        return inventory;
    }

    protected ItemStack filler() {
        return Icons.of(gui(), "filler", Material.GRAY_STAINED_GLASS_PANE);
    }

    protected void set(int slot, ItemStack item, Handler h) {
        if (slot < 0 || slot >= inventory.getSize()) return;
        inventory.setItem(slot, item);
        if (h != null) handlers.put(slot, h);
        else handlers.remove(slot);
    }

    protected void set(char letter, ItemStack item, Handler h) {
        for (int s : layout.all(letter)) set(s, item, h);
    }

    /** The icon {@code <path>.<key>} at every slot of its letter. */
    protected void button(char letter, String key, Material fallback, Handler h, Object... kv) {
        if (layout.slot(letter) < 0) return;
        set(letter, Icons.of(gui(), path + "." + key, fallback, kv), h);
    }

    /** Page arrows at {@code <} / {@code >} (nothing on the first / last page). */
    protected void arrows(int page, int pages, java.util.function.IntConsumer to) {
        if (page > 0) button('<', "previous", Material.ARROW, c -> to.accept(page - 1),
                "page", page, "pages", pages);
        if (page < pages - 1) button('>', "next", Material.ARROW, c -> to.accept(page + 1),
                "page", page + 2, "pages", pages);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public void click(InventoryClickEvent e) {
        e.setCancelled(true);
        if (e.getClickedInventory() != inventory) return;
        Handler h = handlers.get(e.getRawSlot());
        if (h == null) return;
        plugin.sounds().play(viewer, "click");
        h.click(e.getClick());
    }

    public void drag(InventoryDragEvent e) {
        e.setCancelled(true);
    }

    public void closed(InventoryCloseEvent e) {
    }

    /** Back button target; null = close. */
    protected Menu parent() {
        return null;
    }

    protected void back() {
        Menu p = parent();
        if (p == null) Bukkit.getScheduler().runTask(plugin, () -> viewer.closeInventory());
        else go(p);
    }

    protected static int pages(int size, int per) {
        return Math.max(1, (size + Math.max(1, per) - 1) / Math.max(1, per));
    }

    /** Typing in chat: closes the menu, asks, then opens {@code reopen} again (on cancel too). */
    protected void ask(String promptKey, java.util.function.Consumer<String> answer, Menu reopen, Object... kv) {
        closeThen(() -> plugin.input().ask(viewer, promptKey, text -> {
            answer.accept(text);
            if (reopen != null) reopen.open();
        }, () -> {
            if (reopen != null) reopen.open();
        }, kv));
    }
}
