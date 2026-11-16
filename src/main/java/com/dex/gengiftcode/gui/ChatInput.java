package com.dex.gengiftcode.gui;

import com.dex.gengiftcode.GenGiftCodePlugin;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Typing a value in chat for a menu: the next chat line of the player is the answer (not sent to anyone), the cancel
 * word ({@code config input.cancel-word}, default {@code huy}) or the time limit gives up.
 */
public final class ChatInput implements Listener {

    private record Pending(Consumer<String> answer, Runnable cancel, BukkitTask timeout) {
    }

    private final GenGiftCodePlugin plugin;
    private final Map<UUID, Pending> pending = new ConcurrentHashMap<>();

    public ChatInput(GenGiftCodePlugin plugin) {
        this.plugin = plugin;
    }

    public boolean waiting(Player p) {
        return pending.containsKey(p.getUniqueId());
    }

    public void ask(Player p, String promptKey, Consumer<String> answer, Runnable cancel, Object... kv) {
        Pending old = pending.remove(p.getUniqueId());
        if (old != null) old.timeout().cancel();
        int seconds = Math.max(5, plugin.cfg().num("input.timeout-seconds", 60));
        String word = plugin.cfg().str("input.cancel-word", "huy");
        Object[] all = new Object[kv.length + 4];
        System.arraycopy(kv, 0, all, 0, kv.length);
        all[kv.length] = "cancel";
        all[kv.length + 1] = word;
        all[kv.length + 2] = "seconds";
        all[kv.length + 3] = seconds;
        plugin.messages().send(p, promptKey, all);
        plugin.messages().send(p, "input-hint", all);
        UUID u = p.getUniqueId();
        BukkitTask t = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Pending gone = pending.remove(u);
            if (gone == null) return;
            Player online = Bukkit.getPlayer(u);
            if (online != null) {
                plugin.messages().send(online, "input-timeout");
                gone.cancel().run();
            }
        }, seconds * 20L);
        pending.put(u, new Pending(answer, cancel, t));
    }

    /**
     * The old chat event fires first on Paper, and chat plugins that send messages themselves (EzChat...) listen to
     * it: the answer is taken here so it never reaches anyone. Muted players can still answer (not ignoreCancelled).
     */
    @SuppressWarnings("deprecation")
    @EventHandler(priority = EventPriority.LOWEST)
    public void onLegacyChat(org.bukkit.event.player.AsyncPlayerChatEvent e) {
        Pending got = pending.remove(e.getPlayer().getUniqueId());
        if (got == null) return;
        e.setCancelled(true);
        answer(e.getPlayer(), got, e.getMessage().trim());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent e) {
        Player p = e.getPlayer();
        Pending got = pending.remove(p.getUniqueId());
        if (got == null) return;
        e.setCancelled(true);
        answer(p, got, PlainTextComponentSerializer.plainText().serialize(e.message()).trim());
    }

    private void answer(Player p, Pending got, String text) {
        got.timeout().cancel();
        String word = plugin.cfg().str("input.cancel-word", "huy");
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!p.isOnline()) return;
            if (text.equalsIgnoreCase(word) || text.equalsIgnoreCase("cancel")) {
                plugin.messages().send(p, "input-cancelled");
                got.cancel().run();
                return;
            }
            got.answer().accept(text);
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Pending p = pending.remove(e.getPlayer().getUniqueId());
        if (p != null) p.timeout().cancel();
    }

    public void clear() {
        for (Pending p : pending.values()) p.timeout().cancel();
        pending.clear();
    }
}
