package dev.zelrah.anticheat.message;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.Map;

public final class MessageService {
    private final MiniMessage miniMessage = MiniMessage.miniMessage();
    private final LegacyComponentSerializer legacy = LegacyComponentSerializer.legacySection();
    private volatile YamlConfiguration messages;

    public MessageService(YamlConfiguration messages) {
        this.messages = messages;
    }

    public void reload(YamlConfiguration messages) {
        this.messages = messages;
    }

    public void send(CommandSender sender, String key) {
        send(sender, key, Map.of());
    }

    public void send(CommandSender sender, String key, Map<String, String> replacements) {
        String input = messages.getString(key, "<red>Missing message: " + key + "</red>");
        for (Map.Entry<String, String> replacement : replacements.entrySet()) {
            input = input.replace('%' + replacement.getKey() + '%', replacement.getValue());
        }
        sender.sendMessage(render(input));
    }

    public String render(String input) {
        String legacyAware = input.replace('&', '§');
        try {
            Component component = miniMessage.deserialize(legacyAware);
            return legacy.serialize(component);
        } catch (RuntimeException malformedMiniMessage) {
            return legacyAware;
        }
    }
}
