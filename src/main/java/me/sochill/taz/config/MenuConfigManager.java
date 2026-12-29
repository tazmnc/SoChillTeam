package me.sochill.taz.config;

import me.sochill.taz.gui.MenuLayout;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Copies default menu/*.yml files if absent, loads them, and exposes parsed MenuLayout objects.
 */
public final class MenuConfigManager {

    public static final List<String> MENU_FILES = List.of(
            "team-gui.yml",
            "members-gui.yml",
            "allies-gui.yml",
            "bank-gui.yml",
            "home-gui.yml",
            "settings-gui.yml",
            "color-gui.yml",
            "mailbox-gui.yml",
            "stats-gui.yml",
            "playerstats-gui.yml",
            "confirm-gui.yml",
            "enderchest-gui.yml",
            "leaderboard-gui.yml"
    );

    private final JavaPlugin plugin;
    private final Map<String, MenuLayout> layouts = new HashMap<>();

    public MenuConfigManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        layouts.clear();
        File menuDir = new File(plugin.getDataFolder(), "menu");
        if (!menuDir.exists()) {
            menuDir.mkdirs();
        }
        for (String name : MENU_FILES) {
            File target = new File(menuDir, name);
            if (!target.exists()) {
                plugin.saveResource("menu/" + name, false);
            }
            YamlConfiguration cfg = YamlConfiguration.loadConfiguration(target);
            layouts.put(name, MenuLayout.parse(cfg));
        }
    }

    public MenuLayout getLayout(String fileName) {
        return layouts.get(fileName);
    }

    public String getEnderchestTitle() {
        MenuLayout layout = layouts.get("enderchest-gui.yml");
        return layout != null && !layout.getTitle().isBlank() ? layout.getTitle() : "&b» &7Team Enderchest";
    }

    public int getEnderchestRows() {
        MenuLayout layout = layouts.get("enderchest-gui.yml");
        return (layout != null && layout.getRowsOverride() != null) ? Math.max(1, Math.min(6, layout.getRowsOverride())) : 4;
    }
}
