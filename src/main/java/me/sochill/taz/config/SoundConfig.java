package me.sochill.taz.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

/**
 * Loads sounds.yml and plays string-keyed sounds safely to players.
 */
public final class SoundConfig {

    private final JavaPlugin plugin;
    private final Map<String, SoundEntry> sounds = new HashMap<>();

    public SoundConfig(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        sounds.clear();
        File file = new File(plugin.getDataFolder(), "sounds.yml");
        if (!file.exists()) {
            plugin.saveResource("sounds.yml", false);
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        for (String key : cfg.getKeys(false)) {
            ConfigurationSection section = cfg.getConfigurationSection(key);
            if (section == null) continue;
            String sound = section.getString("sound", "");
            float volume = (float) section.getDouble("volume", 1.0);
            float pitch = (float) section.getDouble("pitch", 1.0);
            if (!sound.isBlank()) {
                sounds.put(key, new SoundEntry(sound, volume, pitch));
            }
        }
    }

    public void play(Player player, String key) {
        if (player == null || key == null) {
            return;
        }
        SoundEntry entry = sounds.get(key);
        if (entry == null) {
            return;
        }
        try {
            player.playSound(player.getLocation(), entry.sound(), entry.volume(), entry.pitch());
        } catch (Throwable ignored) {
        }
    }

    private record SoundEntry(String sound, float volume, float pitch) {}
}
