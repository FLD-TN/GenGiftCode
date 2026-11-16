package com.dex.gengiftcode.command;

import com.dex.gengiftcode.GenGiftCodePlugin;
import com.dex.gengiftcode.player.PlayerMenu;
import com.dex.gengiftcode.player.PlayerView;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** {@code /giftcode} (menu), {@code /giftcode list}, {@code /giftcode <mã>}; alias {@code /code}. */
public final class GiftCodeCommand implements CommandExecutor, TabCompleter {

    private final GenGiftCodePlugin plugin;

    public GiftCodeCommand(GenGiftCodePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            plugin.messages().send(sender, "player-only");
            return true;
        }
        if (args.length == 0) {
            openMenu(p);
            return true;
        }
        String a = args[0];
        switch (a.toLowerCase(Locale.ROOT)) {
            case "list", "danhsach" -> new PlayerView(plugin).sendList(p);
            case "help" -> plugin.messages().send(p, "help-player", "label", label);
            default -> plugin.redeem().redeem(p, a);
        }
        return true;
    }

    public void openMenu(Player p) {
        if (plugin.menuHook() != null && plugin.menuHook().open(p)) return;
        new PlayerMenu(plugin, p, 0).open();
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length != 1 || !(sender instanceof Player p)) return out;
        String start = args[0];
        for (String s : List.of("list", "help")) if (s.startsWith(start.toLowerCase(Locale.ROOT))) out.add(s);
        // codes the player can already see in the list (never hidden milestone codes)
        for (PlayerView.Entry e : new PlayerView(plugin).entries(p)) {
            if (e.hidden() || e.redeemed()) continue;
            if (e.code().name().startsWith(start)) out.add(e.code().name());
        }
        return out;
    }
}
