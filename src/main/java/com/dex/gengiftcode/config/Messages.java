package com.dex.gengiftcode.config;

import com.dex.gengiftcode.hook.Papi;
import com.dex.gengiftcode.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

/** messages.yml: one message per key, {@code %key%} placeholders; an empty message is not sent. */
public final class Messages {

    private final Yaml yml;

    public Messages(Yaml yml) {
        this.yml = yml;
    }

    public String raw(String key, Object... kv) {
        return Text.fill(yml.str(key, key), kv);
    }

    public List<String> lines(String key, Object... kv) {
        return Text.fill(yml.list(key), kv);
    }

    public String get(String key, Object... kv) {
        return Text.color(raw(key, kv));
    }

    public void send(CommandSender to, String key, Object... kv) {
        List<String> l = yml.list(key);
        // one line = a message: prefix; several lines = a block (help, list): no prefix
        String prefix = l.size() == 1 ? (java.util.Set.of("&8&l(&#E09A00&lG&#E6AA1C&le&#ECB938&ln&#F3C954&lP&#F9D870&lv&#FFE88C&lP&8&l)&8 ", "&8(&#E09A00&lG&#E6AA1C&le&#ECB938&ln&#F3C954&lP&#F9D870&lv&#FFE88C&lP&8)&8 ", "&8(&#E09A00&lG&#E6AA1C&le&#ECB938&ln&#F3C954&lP&#F9D870&lv&#FFE88C&lP&8)  ", "&8(&#E09A00G&#E6AA1Ce&#ECB938n&#F3C954P&#F9D870v&#FFE88CP&8) ", "&8(&#E09A00G&#E6AA1CE&#ECB938N&#F3C954P&#F9D870V&#FFE88CP&8) ").contains(yml.str("prefix", "")) ? "&8(&#E09A00&lG&#E6AA1C&le&#ECB938&ln&#F3C954&lP&#F9D870&lv&#FFE88C&lP&8) " : yml.str("prefix", "")) : "";
        for (String line : l) {
            if (line.isEmpty()) continue;
            String s = prefix + Text.fill(line, kv);
            if (to instanceof Player p) s = Papi.apply(p, s);
            to.sendMessage(Text.color(s));
        }
    }

    /** A message that puts {@code command} into the chat box when clicked. */
    public void sendSuggest(CommandSender to, String key, String command, Object... kv) {
        String s = raw(key, kv);
        if (s.isEmpty()) return;
        Component c = Text.component(s).clickEvent(ClickEvent.suggestCommand(command));
        String hover = raw("click-hover", "command", command);
        if (!hover.isEmpty()) c = c.hoverEvent(HoverEvent.showText(Text.component(hover)));
        to.sendMessage(c);
    }

    public Yaml yml() {
        return yml;
    }
}
