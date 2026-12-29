package me.sochill.taz.gui;

import me.sochill.taz.config.LanguageConfig;
import me.sochill.taz.config.MenuConfigManager;
import me.sochill.taz.config.SettingsConfig;
import me.sochill.taz.config.SoundConfig;
import me.sochill.taz.gui.impl.AlliesGui;
import me.sochill.taz.gui.impl.BankGui;
import me.sochill.taz.gui.impl.ColorGui;
import me.sochill.taz.gui.impl.ConfirmGui;
import me.sochill.taz.gui.impl.HomeGui;
import me.sochill.taz.gui.impl.LeaderboardGui;
import me.sochill.taz.gui.impl.MailboxGui;
import me.sochill.taz.gui.impl.MembersGui;
import me.sochill.taz.gui.impl.PlayerStatsGui;
import me.sochill.taz.gui.impl.SettingsGui;
import me.sochill.taz.gui.impl.StatsGui;
import me.sochill.taz.gui.impl.TeamGui;
import me.sochill.taz.hook.VaultHook;
import me.sochill.taz.model.Team;
import me.sochill.taz.scheduler.PlatformScheduler;
import me.sochill.taz.service.ChatInputService;
import me.sochill.taz.service.TeamManager;
import me.sochill.taz.service.TeleportService;
import org.bukkit.entity.Player;

import java.util.Optional;

/**
 * Coordinates opening all 13 SoChillTeam GUIs safely on the player's entity thread.
 */
public final class GuiManager {

    private final PlatformScheduler scheduler;
    private final MenuConfigManager menus;
    private final SettingsConfig settings;
    private final LanguageConfig language;
    private final SoundConfig sounds;
    private final VaultHook vault;
    private final TeamManager teamManager;
    private final TeleportService teleportService;
    private final ChatInputService chatInput;

    public GuiManager(PlatformScheduler scheduler,
                      MenuConfigManager menus,
                      SettingsConfig settings,
                      LanguageConfig language,
                      SoundConfig sounds,
                      VaultHook vault,
                      TeamManager teamManager,
                      TeleportService teleportService,
                      ChatInputService chatInput) {
        this.scheduler = scheduler;
        this.menus = menus;
        this.settings = settings;
        this.language = language;
        this.sounds = sounds;
        this.vault = vault;
        this.teamManager = teamManager;
        this.teleportService = teleportService;
        this.chatInput = chatInput;
    }

    public PlatformScheduler getScheduler() { return scheduler; }
    public MenuConfigManager getMenus() { return menus; }
    public SettingsConfig getSettings() { return settings; }
    public LanguageConfig getLanguage() { return language; }
    public SoundConfig getSounds() { return sounds; }
    public VaultHook getVault() { return vault; }
    public TeamManager getTeamManager() { return teamManager; }
    public TeleportService getTeleportService() { return teleportService; }
    public ChatInputService getChatInput() { return chatInput; }

    public void openTeamMenu(Player player) {
        runForPlayer(player, () -> {
            sounds.play(player, "ui-open");
            new TeamGui(this, menus.getLayout("team-gui.yml"), player).open();
        });
    }

    public void openMembersMenu(Player player, int page) {
        runForPlayer(player, () -> {
            Optional<Team> opt = teamManager.getTeamByPlayer(player);
            if (opt.isEmpty()) {
                language.send(player, "error-no-team");
                sounds.play(player, "error");
                return;
            }
            sounds.play(player, "ui-open");
            new MembersGui(this, menus.getLayout("members-gui.yml"), player, opt.get(), page).open();
        });
    }

    public void openAlliesMenu(Player player, int page) {
        runForPlayer(player, () -> {
            if (!settings.isEnableAlly()) {
                language.send(player, "error-feature-disabled");
                sounds.play(player, "error");
                return;
            }
            Optional<Team> opt = teamManager.getTeamByPlayer(player);
            if (opt.isEmpty()) {
                language.send(player, "error-no-team");
                sounds.play(player, "error");
                return;
            }
            sounds.play(player, "ui-open");
            new AlliesGui(this, menus.getLayout("allies-gui.yml"), player, opt.get(), page).open();
        });
    }

    public void openBankMenu(Player player) {
        runForPlayer(player, () -> {
            if (!settings.isEnableBank()) {
                language.send(player, "error-feature-disabled");
                sounds.play(player, "error");
                return;
            }
            Optional<Team> opt = teamManager.getTeamByPlayer(player);
            if (opt.isEmpty()) {
                language.send(player, "error-no-team");
                sounds.play(player, "error");
                return;
            }
            sounds.play(player, "ui-open");
            new BankGui(this, menus.getLayout("bank-gui.yml"), player, opt.get()).open();
        });
    }

    public void openHomeMenu(Player player, int page) {
        runForPlayer(player, () -> {
            if (!settings.isEnableHome()) {
                language.send(player, "error-feature-disabled");
                sounds.play(player, "error");
                return;
            }
            Optional<Team> opt = teamManager.getTeamByPlayer(player);
            if (opt.isEmpty()) {
                language.send(player, "error-no-team");
                sounds.play(player, "error");
                return;
            }
            sounds.play(player, "ui-open");
            new HomeGui(this, menus.getLayout("home-gui.yml"), player, opt.get(), page).open();
        });
    }

    public void openSettingsMenu(Player player) {
        runForPlayer(player, () -> {
            Optional<Team> opt = teamManager.getTeamByPlayer(player);
            if (opt.isEmpty()) {
                language.send(player, "error-no-team");
                sounds.play(player, "error");
                return;
            }
            sounds.play(player, "ui-open");
            new SettingsGui(this, menus.getLayout("settings-gui.yml"), player, opt.get()).open();
        });
    }

    public void openColorMenu(Player player, int page) {
        runForPlayer(player, () -> {
            Optional<Team> opt = teamManager.getTeamByPlayer(player);
            if (opt.isEmpty()) {
                language.send(player, "error-no-team");
                sounds.play(player, "error");
                return;
            }
            sounds.play(player, "ui-open");
            new ColorGui(this, menus.getLayout("color-gui.yml"), player, opt.get(), page).open();
        });
    }

    public void openMailboxMenu(Player player, int page) {
        runForPlayer(player, () -> {
            sounds.play(player, "ui-open");
            new MailboxGui(this, menus.getLayout("mailbox-gui.yml"), player, page).open();
        });
    }

    public void openStatsMenu(Player player) {
        runForPlayer(player, () -> {
            Optional<Team> opt = teamManager.getTeamByPlayer(player);
            if (opt.isEmpty()) {
                language.send(player, "error-no-team");
                sounds.play(player, "error");
                return;
            }
            sounds.play(player, "ui-open");
            new StatsGui(this, menus.getLayout("stats-gui.yml"), player, opt.get()).open();
        });
    }

    public void openPlayerStatsMenu(Player player, String category, int page) {
        runForPlayer(player, () -> {
            Optional<Team> opt = teamManager.getTeamByPlayer(player);
            if (opt.isEmpty()) {
                language.send(player, "error-no-team");
                sounds.play(player, "error");
                return;
            }
            sounds.play(player, "ui-open");
            new PlayerStatsGui(this, menus.getLayout("playerstats-gui.yml"), player, opt.get(), category, page).open();
        });
    }

    public void openLeaderboardMenu(Player player, int page) {
        runForPlayer(player, () -> {
            if (!settings.isEnableLeaderboardGui()) {
                language.send(player, "error-feature-disabled");
                sounds.play(player, "error");
                return;
            }
            sounds.play(player, "ui-open");
            new LeaderboardGui(this, menus.getLayout("leaderboard-gui.yml"), player, page).open();
        });
    }

    public void openConfirmMenu(Player player, String reason, Runnable onConfirm, Runnable onCancel) {
        runForPlayer(player, () -> {
            sounds.play(player, "ui-open");
            new ConfirmGui(this, menus.getLayout("confirm-gui.yml"), player, reason, onConfirm, onCancel).open();
        });
    }

    public void openEnderchest(Player player) {
        runForPlayer(player, () -> {
            Optional<Team> opt = teamManager.getTeamByPlayer(player);
            if (opt.isEmpty()) {
                language.send(player, "error-no-team");
                sounds.play(player, "error");
                return;
            }
            teamManager.openEnderchest(player, opt.get(), false);
        });
    }

    public String getConfirmReason(String key, String fallback, String... placeholders) {
        MenuLayout layout = menus.getLayout("confirm-gui.yml");
        String template = layout != null ? layout.getStringValue(key, fallback) : fallback;
        return me.sochill.taz.util.ColorUtils.replacePlaceholders(template, placeholders);
    }

    private void runForPlayer(Player player, Runnable task) {
        if (player == null) {
            return;
        }
        scheduler.runEntity(player, task);
    }
}
