package me.sochill.taz.config;

import me.clip.placeholderapi.PlaceholderAPI;
import me.sochill.taz.util.ColorUtils;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.time.Duration;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Loads language.yml and delivers CHAT, ACTIONBAR, BOTH, or TITLE messages via Adventure API.
 */
public final class LanguageConfig {

    private final JavaPlugin plugin;
    private final Map<String, MessageEntry> entries = new HashMap<>();
    private boolean papiEnabled;

    public LanguageConfig(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        entries.clear();
        papiEnabled = Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI");
        File file = new File(plugin.getDataFolder(), "language.yml");
        if (!file.exists()) {
            plugin.saveResource("language.yml", false);
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        for (String key : cfg.getKeys(false)) {
            ConfigurationSection sec = cfg.getConfigurationSection(key);
            if (sec == null) continue;
            boolean enabled = sec.getBoolean("enabled", true);
            String typeRaw = sec.getString("display-type", "CHAT");
            DisplayType type;
            try {
                type = DisplayType.valueOf(typeRaw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                type = DisplayType.CHAT;
            }
            List<String> lines;
            if (sec.isList("text")) {
                lines = sec.getStringList("text");
            } else {
                String single = sec.getString("text", "");
                lines = Collections.singletonList(single);
            }
            entries.put(key, new MessageEntry(lines, type, enabled));
        }
    }

    public String getRaw(String key, String fallback) {
        MessageEntry entry = entries.get(key);
        if (entry == null || entry.lines().isEmpty()) {
            return fallback;
        }
        return entry.lines().get(0);
    }

    public List<String> getRawList(String key) {
        MessageEntry entry = entries.get(key);
        return entry == null ? Collections.emptyList() : entry.lines();
    }

    public void send(CommandSender sender, String key, String... placeholders) {
        MessageEntry entry = entries.get(key);
        if (entry == null || !entry.enabled()) {
            return;
        }
        if (!(sender instanceof Player player)) {
            for (String line : entry.lines()) {
                sender.sendMessage(ColorUtils.toComponent(ColorUtils.replacePlaceholders(line, placeholders)));
            }
            return;
        }
        send(player, player, key, placeholders);
    }

    public void send(Player receiver, Player papiTarget, String key, String... placeholders) {
        if (receiver == null) {
            return;
        }
        MessageEntry entry = entries.get(key);
        if (entry == null || !entry.enabled() || entry.lines().isEmpty()) {
            return;
        }
        switch (entry.type()) {
            case CHAT -> {
                for (String line : entry.lines()) {
                    receiver.sendMessage(formatComponent(papiTarget, line, placeholders));
                }
            }
            case ACTIONBAR -> receiver.sendActionBar(formatComponent(papiTarget, entry.lines().get(0), placeholders));
            case BOTH -> {
                for (String line : entry.lines()) {
                    receiver.sendMessage(formatComponent(papiTarget, line, placeholders));
                }
                receiver.sendActionBar(formatComponent(papiTarget, entry.lines().get(0), placeholders));
            }
            case TITLE -> {
                Component title = formatComponent(papiTarget, entry.lines().get(0), placeholders);
                Component subtitle = entry.lines().size() > 1
                        ? formatComponent(papiTarget, entry.lines().get(1), placeholders)
                        : Component.empty();
                receiver.showTitle(Title.title(title, subtitle,
                        Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(2), Duration.ofMillis(500))));
            }
        }
    }

    public void sendRaw(CommandSender receiver, String text, String... placeholders) {
        if (receiver == null || text == null) {
            return;
        }
        Player target = receiver instanceof Player p ? p : null;
        receiver.sendMessage(formatComponent(target, text, placeholders));
    }

    public String applyPapi(Player player, String text) {
        if (papiEnabled && player != null && text != null) {
            try {
                return PlaceholderAPI.setPlaceholders(player, text);
            } catch (Throwable ignored) {
            }
        }
        return text == null ? "" : text;
    }

    private Component formatComponent(Player papiTarget, String line, String... placeholders) {
        String replaced = ColorUtils.replacePlaceholders(line, placeholders);
        replaced = applyPapi(papiTarget, replaced);
        return ColorUtils.toComponent(replaced);
    }

    public enum DisplayType {
        CHAT,
        ACTIONBAR,
        BOTH,
        TITLE
    }

    private record MessageEntry(List<String> lines, DisplayType type, boolean enabled) {}
}
