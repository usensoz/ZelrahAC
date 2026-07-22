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
        sender.sendMessage(format(key, replacements));
    }

    public String format(String key, Map<String, String> replacements) {
        String input = messages.getString(key, "<red>Missing message: " + key + "</red>");
        // Convert legacy colors before inserting user-controlled values. This prevents reasons and
        // player names containing '&' from becoming formatting instructions.
        input = input.replace('&', '§');
        return renderPrepared(replacePlaceholders(input, replacements));
    }

    public String render(String input) {
        return renderPrepared(input.replace('&', '§'));
    }

    private String renderPrepared(String input) {
        try {
            Component component = miniMessage.deserialize(input);
            return legacy.serialize(component);
        } catch (RuntimeException malformedMiniMessage) {
            return input;
        }
    }

    private static String safeReplacement(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\").replace("<", "\\<").replace("§", "");
    }

    static String replacePlaceholders(String input, Map<String, String> replacements) {
        if (input == null || input.isEmpty() || replacements.isEmpty()) return input;
        StringBuilder output = null;
        int index = 0;
        while (index < input.length()) {
            boolean replaced = false;
            if (input.charAt(index) == '%') {
                for (Map.Entry<String, String> replacement : replacements.entrySet()) {
                    String key = replacement.getKey();
                    if (key == null || key.isEmpty()) continue;
                    int end = index + key.length() + 1;
                    if (end >= input.length() || input.charAt(end) != '%'
                            || !input.regionMatches(index + 1, key, 0, key.length())) continue;
                    if (output == null) {
                        output = new StringBuilder(input.length() + 32);
                        output.append(input, 0, index);
                    }
                    output.append(safeReplacement(replacement.getValue()));
                    index = end + 1;
                    replaced = true;
                    break;
                }
            }
            if (replaced) continue;
            if (output != null) output.append(input.charAt(index));
            index++;
        }
        return output == null ? input : output.toString();
    }
}
