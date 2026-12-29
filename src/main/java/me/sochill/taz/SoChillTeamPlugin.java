package me.sochill.taz;

import me.sochill.taz.command.AllyChatCommand;
import me.sochill.taz.command.TeamAdminCommand;
import me.sochill.taz.command.TeamChatCommand;
import me.sochill.taz.command.TeamCommand;
import me.sochill.taz.command.TeamReloadCommand;
import me.sochill.taz.config.DatabaseConfig;
import me.sochill.taz.config.LanguageConfig;
import me.sochill.taz.config.MenuConfigManager;
import me.sochill.taz.config.SettingsConfig;
import me.sochill.taz.config.SoundConfig;
import me.sochill.taz.gui.GuiManager;
import me.sochill.taz.hook.PlaceholderHook;
import me.sochill.taz.hook.VaultHook;
import me.sochill.taz.listener.ChatListener;
import me.sochill.taz.listener.GuiListener;
import me.sochill.taz.listener.PlayerListener;
import me.sochill.taz.scheduler.PlatformScheduler;
import me.sochill.taz.service.ChatInputService;
import me.sochill.taz.service.LeaderboardService;
import me.sochill.taz.service.TeamManager;
import me.sochill.taz.service.TeleportService;
import me.sochill.taz.storage.MySQLStorage;
import me.sochill.taz.storage.SQLiteStorage;
import me.sochill.taz.storage.StorageProvider;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

/**
 * Main entrypoint for SoChillTeam (Author: MinhTaz).
 * Fully supports both Folia regionalized servers and Paper/Spigot servers.
 */
public final class SoChillTeamPlugin extends JavaPlugin {

    private PlatformScheduler scheduler;
    private SettingsConfig settingsConfig;
    private DatabaseConfig databaseConfig;
    private SoundConfig soundConfig;
    private LanguageConfig languageConfig;
    private MenuConfigManager menuConfigManager;
    private VaultHook vaultHook;
    private StorageProvider storage;
    private LeaderboardService leaderboardService;
    private TeamManager teamManager;
    private TeleportService teleportService;
    private ChatInputService chatInputService;
    private GuiManager guiManager;
    private PlatformScheduler.ScheduledTaskHandle leaderboardTask;
    private final List<PlaceholderHook> placeholderHooks = new ArrayList<>();

    @Override
    public void onEnable() {
        if (!getDataFolder().exists()) {
            getDataFolder().mkdirs();
        }
        this.scheduler = new PlatformScheduler(this);
        this.settingsConfig = new SettingsConfig(this);
        this.databaseConfig = new DatabaseConfig(this);
        this.soundConfig = new SoundConfig(this);
        this.languageConfig = new LanguageConfig(this);
        this.menuConfigManager = new MenuConfigManager(this);

        loadConfigs();

        this.vaultHook = new VaultHook();
        this.vaultHook.setup();

        this.storage = databaseConfig.isMySQL()
                ? new MySQLStorage(databaseConfig, settingsConfig::getRole)
                : new SQLiteStorage(new File(getDataFolder(), "data.db"), settingsConfig::getRole);
        try {
            this.storage.init();
        } catch (Exception ex) {
            getLogger().log(Level.SEVERE, "Failed to initialize database storage! Disabling SoChillTeam.", ex);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        this.leaderboardService = new LeaderboardService();
        this.teamManager = new TeamManager(
                this, scheduler, settingsConfig, languageConfig, soundConfig, vaultHook, storage, leaderboardService
        );
        this.teamManager.setEnderchestConfig(menuConfigManager.getEnderchestTitle(), menuConfigManager.getEnderchestRows());

        try {
            this.teamManager.loadAllFromStorage();
        } catch (Exception ex) {
            getLogger().log(Level.SEVERE, "Failed loading teams/users from database!", ex);
        }

        this.teleportService = new TeleportService(scheduler, settingsConfig, languageConfig, soundConfig);
        this.chatInputService = new ChatInputService(scheduler, settingsConfig, languageConfig);
        this.guiManager = new GuiManager(
                scheduler, menuConfigManager, settingsConfig, languageConfig, soundConfig,
                vaultHook, teamManager, teleportService, chatInputService
        );

        registerCommands();
        registerListeners();
        registerPlaceholderExpansions();
        startLeaderboardTimer();

        getLogger().info("SoChillTeam v" + getDescription().getVersion() + " by MinhTaz enabled ("
                + (scheduler.isFolia() ? "Folia" : "Paper/Spigot") + ", storage="
                + (databaseConfig.isMySQL() ? "MySQL" : "SQLite")
                + ", vault=" + vaultHook.isAvailable() + ").");
    }

    @Override
    public void onDisable() {
        if (leaderboardTask != null) {
            leaderboardTask.cancel();
            leaderboardTask = null;
        }
        if (teleportService != null) {
            teleportService.cancelAll();
        }
        if (chatInputService != null) {
            chatInputService.clearAll();
        }
        for (PlaceholderHook hook : placeholderHooks) {
            try {
                hook.unregister();
            } catch (Throwable ignored) {
            }
        }
        placeholderHooks.clear();

        if (teamManager != null) {
            teamManager.saveAllSync();
        }
        if (scheduler != null) {
            scheduler.cancelAll();
        }
        if (storage != null) {
            storage.close();
        }
        getLogger().info("SoChillTeam disabled cleanly.");
    }

    public void reloadAll() {
        loadConfigs();
        if (vaultHook != null) {
            vaultHook.setup();
        }
        if (teamManager != null) {
            teamManager.setEnderchestConfig(menuConfigManager.getEnderchestTitle(), menuConfigManager.getEnderchestRows());
            teamManager.refreshLeaderboard();
        }
        startLeaderboardTimer();
    }

    private void loadConfigs() {
        settingsConfig.load();
        databaseConfig.load();
        soundConfig.load();
        languageConfig.load();
        menuConfigManager.load();
    }

    private void registerCommands() {
        TeamCommand teamCmd = new TeamCommand(teamManager, guiManager, settingsConfig, languageConfig, soundConfig, teleportService, chatInputService);
        bindCommand("team", teamCmd, teamCmd);
        bindCommand("teamchat", new TeamChatCommand(teamManager, languageConfig, soundConfig), null);
        bindCommand("allychat", new AllyChatCommand(teamManager, settingsConfig, languageConfig, soundConfig), null);
        TeamAdminCommand adminCmd = new TeamAdminCommand(teamManager, guiManager, settingsConfig, languageConfig, soundConfig);
        bindCommand("teamadmin", adminCmd, adminCmd);
        bindCommand("teamreload", new TeamReloadCommand(this, languageConfig, soundConfig), null);
    }

    private void bindCommand(String name, org.bukkit.command.CommandExecutor executor, org.bukkit.command.TabCompleter completer) {
        PluginCommand cmd = getCommand(name);
        if (cmd != null) {
            cmd.setExecutor(executor);
            if (completer != null) {
                cmd.setTabCompleter(completer);
            }
        }
    }

    private void registerListeners() {
        var pm = Bukkit.getPluginManager();
        pm.registerEvents(new GuiListener(teamManager), this);
        pm.registerEvents(new ChatListener(chatInputService, teamManager), this);
        pm.registerEvents(new PlayerListener(teamManager, teleportService, chatInputService), this);
    }

    private void registerPlaceholderExpansions() {
        if (!Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            return;
        }
        String version = getDescription().getVersion();
        for (String id : List.of("sochillteam", "zelteams")) {
            PlaceholderHook hook = new PlaceholderHook(id, version, teamManager, settingsConfig, languageConfig);
            if (hook.register()) {
                placeholderHooks.add(hook);
            }
        }
    }

    private void startLeaderboardTimer() {
        if (leaderboardTask != null) {
            leaderboardTask.cancel();
        }
        long period = databaseConfig.getLeaderboardRefreshRate();
        this.leaderboardTask = scheduler.runAsyncTimer(() -> teamManager.refreshLeaderboard(), period, period);
    }

    public PlatformScheduler getPlatformScheduler() { return scheduler; }
    public SettingsConfig getSettingsConfig() { return settingsConfig; }
    public DatabaseConfig getDatabaseConfig() { return databaseConfig; }
    public SoundConfig getSoundConfig() { return soundConfig; }
    public LanguageConfig getLanguageConfig() { return languageConfig; }
    public MenuConfigManager getMenuConfigManager() { return menuConfigManager; }
    public TeamManager getTeamManager() { return teamManager; }
    public GuiManager getGuiManager() { return guiManager; }
    public VaultHook getVaultHook() { return vaultHook; }
}
