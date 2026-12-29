package me.sochill.taz.gui;

import me.sochill.taz.api.enums.RolePermission;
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
import me.sochill.taz.model.TeamMember;
import me.sochill.taz.scheduler.PlatformScheduler;
import me.sochill.taz.service.ChatInputService;
import me.sochill.taz.service.TeamManager;
import me.sochill.taz.service.TeleportService;
import me.sochill.taz.util.ColorUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Optional;
import java.util.UUID;

/**
 * Coordinates opening and silently refreshing all 13 SoChillTeam GUIs safely on the player's entity thread,
 * including Admin Inspect mode and feature/permission pre-checks.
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
        openTeamMenu(player, null, false, true);
    }

    public void openAdminInspectMenu(Player admin, Team targetTeam) {
        openTeamMenu(admin, targetTeam, true, true);
    }

    public void openTeamMenu(Player player, Team targetTeam, boolean adminMode, boolean playOpenSound) {
        runForPlayer(player, () -> {
            if (playOpenSound) sounds.play(player, "ui-open");
            Team resolved = adminMode ? targetTeam : teamManager.getTeamByPlayer(player).orElse(null);
            new TeamGui(this, menus.getLayout("team-gui.yml"), player, resolved, adminMode).open();
        });
    }

    public void openMembersMenu(Player player, int page) {
        openMembersMenu(player, null, page, false, true);
    }

    public void openMembersMenu(Player player, Team targetTeam, int page, boolean adminMode, boolean playOpenSound) {
        runForPlayer(player, () -> {
            Team team = resolveTeam(player, targetTeam, adminMode);
            if (team == null) return;
            if (playOpenSound) sounds.play(player, "ui-open");
            new MembersGui(this, menus.getLayout("members-gui.yml"), player, team, page, adminMode).open();
        });
    }

    public void refreshTeamMembersGuis(UUID teamUuid) {
        if (teamUuid == null) return;
        for (Player online : Bukkit.getOnlinePlayers()) {
            scheduler.runEntity(online, () -> {
                if (online.getOpenInventory().getTopInventory().getHolder() instanceof SoChillGuiHolder holder
                        && holder.getMenu() instanceof MembersGui mg
                        && teamUuid.equals(mg.getTeamUuid())) {
                    Team team = teamManager.getTeam(teamUuid).orElse(null);
                    if (team != null) {
                        new MembersGui(this, menus.getLayout("members-gui.yml"), online, team, mg.getPage(), mg.isAdminMode()).open();
                    } else {
                        online.closeInventory();
                    }
                }
            });
        }
    }

    public void openAlliesMenu(Player player, int page) {
        openAlliesMenu(player, null, page, false, true);
    }

    public void openAlliesMenu(Player player, Team targetTeam, int page, boolean adminMode, boolean playOpenSound) {
        runForPlayer(player, () -> {
            if (!settings.isEnableAlly()) {
                language.send(player, "error-feature-disabled");
                sounds.play(player, "error");
                return;
            }
            Team team = resolveTeam(player, targetTeam, adminMode);
            if (team == null) return;
            if (playOpenSound) sounds.play(player, "ui-open");
            new AlliesGui(this, menus.getLayout("allies-gui.yml"), player, team, page, adminMode).open();
        });
    }

    public void openBankMenu(Player player) {
        openBankMenu(player, null, false, true);
    }

    public void openBankMenu(Player player, Team targetTeam, boolean adminMode, boolean playOpenSound) {
        runForPlayer(player, () -> {
            if (!settings.isEnableBank()) {
                language.send(player, "error-feature-disabled");
                sounds.play(player, "error");
                return;
            }
            if (settings.isDisableEconomy() || !vault.isAvailable()) {
                language.send(player, "error-economy-unavailable");
                sounds.play(player, "error");
                return;
            }
            Team team = resolveTeam(player, targetTeam, adminMode);
            if (team == null) return;
            if (!adminMode) {
                TeamMember member = team.getMember(player.getUniqueId());
                if (member == null || !member.hasPermission(RolePermission.ACCESS_BANK)) {
                    language.send(player, "error-not-allowed");
                    sounds.play(player, "error");
                    return;
                }
                if (team.getMembers().size() < settings.getBankMinMembers()) {
                    language.send(player, "error-not-enough-members", "%min%", String.valueOf(settings.getBankMinMembers()));
                    sounds.play(player, "error");
                    return;
                }
            }
            if (playOpenSound) sounds.play(player, "ui-open");
            new BankGui(this, menus.getLayout("bank-gui.yml"), player, team, adminMode).open();
        });
    }

    public void openHomeMenu(Player player, int page) {
        openHomeMenu(player, null, page, false, true);
    }

    public void openHomeMenu(Player player, Team targetTeam, int page, boolean adminMode, boolean playOpenSound) {
        runForPlayer(player, () -> {
            if (!settings.isEnableHome()) {
                language.send(player, "error-feature-disabled");
                sounds.play(player, "error");
                return;
            }
            Team team = resolveTeam(player, targetTeam, adminMode);
            if (team == null) return;
            if (!adminMode && team.getMembers().size() < settings.getHomeMinMembers()) {
                language.send(player, "error-not-enough-members", "%min%", String.valueOf(settings.getHomeMinMembers()));
                sounds.play(player, "error");
                return;
            }
            if (playOpenSound) sounds.play(player, "ui-open");
            new HomeGui(this, menus.getLayout("home-gui.yml"), player, team, page, adminMode).open();
        });
    }

    public void openSettingsMenu(Player player) {
        openSettingsMenu(player, null, false, true);
    }

    public void openSettingsMenu(Player player, Team targetTeam, boolean adminMode, boolean playOpenSound) {
        runForPlayer(player, () -> {
            Team team = resolveTeam(player, targetTeam, adminMode);
            if (team == null) return;
            if (playOpenSound) sounds.play(player, "ui-open");
            new SettingsGui(this, menus.getLayout("settings-gui.yml"), player, team, adminMode).open();
        });
    }

    public void openColorMenu(Player player, int page) {
        openColorMenu(player, null, page, false, true);
    }

    public void openColorMenu(Player player, Team targetTeam, int page, boolean adminMode, boolean playOpenSound) {
        runForPlayer(player, () -> {
            Team team = resolveTeam(player, targetTeam, adminMode);
            if (team == null) return;
            if (playOpenSound) sounds.play(player, "ui-open");
            new ColorGui(this, menus.getLayout("color-gui.yml"), player, team, page, adminMode).open();
        });
    }

    public void openMailboxMenu(Player player, int page) {
        openMailboxMenu(player, page, true);
    }

    public void openMailboxMenu(Player player, int page, boolean playOpenSound) {
        runForPlayer(player, () -> {
            if (playOpenSound) sounds.play(player, "ui-open");
            new MailboxGui(this, menus.getLayout("mailbox-gui.yml"), player, page).open();
        });
    }

    public void openStatsMenu(Player player) {
        openStatsMenu(player, null, false, true);
    }

    public void openStatsMenu(Player player, Team targetTeam, boolean adminMode, boolean playOpenSound) {
        runForPlayer(player, () -> {
            Team team = resolveTeam(player, targetTeam, adminMode);
            if (team == null) return;
            if (playOpenSound) sounds.play(player, "ui-open");
            new StatsGui(this, menus.getLayout("stats-gui.yml"), player, team, adminMode).open();
        });
    }

    public void openPlayerStatsMenu(Player player, String category, int page) {
        openPlayerStatsMenu(player, null, category, page, false, true);
    }

    public void openPlayerStatsMenu(Player player, Team targetTeam, String category, int page, boolean adminMode, boolean playOpenSound) {
        runForPlayer(player, () -> {
            Team team = resolveTeam(player, targetTeam, adminMode);
            if (team == null) return;
            if (playOpenSound) sounds.play(player, "ui-open");
            new PlayerStatsGui(this, menus.getLayout("playerstats-gui.yml"), player, team, category, page, adminMode).open();
        });
    }

    public void openLeaderboardMenu(Player player, int page) {
        openLeaderboardMenu(player, page, true);
    }

    public void openLeaderboardMenu(Player player, int page, boolean playOpenSound) {
        runForPlayer(player, () -> {
            if (!settings.isEnableLeaderboardGui()) {
                language.send(player, "error-feature-disabled");
                sounds.play(player, "error");
                return;
            }
            if (playOpenSound) sounds.play(player, "ui-open");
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
        openEnderchest(player, null, false);
    }

    public void openEnderchest(Player player, Team targetTeam, boolean adminMode) {
        runForPlayer(player, () -> {
            Team team = resolveTeam(player, targetTeam, adminMode);
            if (team == null) return;
            teamManager.openEnderchest(player, team, adminMode);
        });
    }

    public String getConfirmReason(String key, String fallback, String... placeholders) {
        MenuLayout layout = menus.getLayout("confirm-gui.yml");
        String template = layout != null ? layout.getStringValue(key, fallback) : fallback;
        return ColorUtils.replacePlaceholders(template, placeholders);
    }

    private Team resolveTeam(Player player, Team targetTeam, boolean adminMode) {
        if (adminMode) {
            if (targetTeam == null) {
                language.send(player, "error-team-not-found");
                sounds.play(player, "error");
                return null;
            }
            return targetTeam;
        }
        Optional<Team> opt = teamManager.getTeamByPlayer(player);
        if (opt.isEmpty()) {
            language.send(player, "error-no-team");
            sounds.play(player, "error");
            return null;
        }
        return opt.get();
    }

    private void runForPlayer(Player player, Runnable task) {
        if (player == null) {
            return;
        }
        scheduler.runEntity(player, task);
    }
}
