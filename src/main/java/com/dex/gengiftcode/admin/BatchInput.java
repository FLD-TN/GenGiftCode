package com.dex.gengiftcode.admin;

import com.dex.gengiftcode.GenGiftCodePlugin;
import com.dex.gengiftcode.code.CodeAdmin;
import com.dex.gengiftcode.code.GiftCode;
import com.dex.gengiftcode.util.Numbers;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.command.CommandSender;

import java.util.List;

/** Bulk codes: {@code <gốc> [số] [mẫu]} typed in chat, the list sent back (click a line = copy the code). */
public final class BatchInput {

    private BatchInput() {
    }

    /** {@code text} = "gốc số [mẫu]"; {@code template} given = the menu's code (the third word is ignored). */
    public static void run(GenGiftCodePlugin plugin, CommandSender by, String text, GiftCode template) {
        String[] w = text.trim().split("\\s+");
        if (w.length == 0 || w[0].isEmpty()) {
            plugin.messages().send(by, "admin.batch-usage");
            return;
        }
        int count = w.length > 1 ? Numbers.parse(w[1], -1) : plugin.cfg().num("batch-default", 10);
        if (count <= 0) {
            plugin.messages().send(by, "admin.batch-usage");
            return;
        }
        GiftCode tpl = template;
        if (tpl == null && w.length > 2) {
            tpl = plugin.codes().find(w[2]);
            if (tpl == null) {
                plugin.messages().send(by, "admin.not-found", "code", w[2]);
                return;
            }
        }
        send(plugin, by, new CodeAdmin(plugin).batch(by, w[0], count, tpl));
    }

    public static void send(GenGiftCodePlugin plugin, CommandSender by, List<String> made) {
        if (made.isEmpty()) return;
        plugin.messages().send(by, "admin.batch-done", "count", made.size());
        for (String name : made) {
            String line = plugin.messages().raw("admin.batch-line", "code", name);
            by.sendMessage(com.dex.gengiftcode.util.Text.component(line).clickEvent(ClickEvent.copyToClipboard(name)));
        }
    }
}
