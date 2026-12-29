package me.sochill.taz.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;

/**
 * Loads database.yml settings for SQLite or MySQL persistence and leaderboard refresh cadence.
 */
public final class DatabaseConfig {

    private final JavaPlugin plugin;
    private int leaderboardRefreshRate = 45;
    private String databaseType = "SQLite";
    private String host = "localhost";
    private String user = "root";
    private String password = "";
    private String database = "teams";
    private int port = 3306;
    private int maxPool = 15;
    private boolean useSsl = false;

    public DatabaseConfig(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        File file = new File(plugin.getDataFolder(), "database.yml");
        if (!file.exists()) {
            plugin.saveResource("database.yml", false);
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        leaderboardRefreshRate = Math.max(5, cfg.getInt("Leaderboard-Refresh-Rate", 45));
        databaseType = cfg.getString("Database-Type", "SQLite");
        host = cfg.getString("MySQL.host", "localhost");
        user = cfg.getString("MySQL.user", "root");
        password = cfg.getString("MySQL.password", "");
        database = cfg.getString("MySQL.database", "teams");
        port = cfg.getInt("MySQL.port", 3306);
        maxPool = Math.max(1, cfg.getInt("MySQL.max-pool", 15));
        useSsl = cfg.getBoolean("MySQL.use-ssl", false);
    }

    public int getLeaderboardRefreshRate() { return leaderboardRefreshRate; }
    public String getDatabaseType() { return databaseType; }
    public boolean isMySQL() { return "mysql".equalsIgnoreCase(databaseType); }
    public String getHost() { return host; }
    public String getUser() { return user; }
    public String getPassword() { return password; }
    public String getDatabase() { return database; }
    public int getPort() { return port; }
    public int getMaxPool() { return maxPool; }
    public boolean isUseSsl() { return useSsl; }
}
