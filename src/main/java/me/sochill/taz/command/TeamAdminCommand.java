package me.sochill.taz.command;

import me.sochill.taz.config.LanguageConfig;
import me.sochill.taz.config.SettingsConfig;
import me.sochill.taz.config.SoundConfig;
import me.sochill.taz.gui.GuiManager;
import me.sochill.taz.model.Team;
import me.sochill.taz.service.TeamManager;
import me.sochill.taz.util.NumberUtils;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Administrative commands: /teamadmin delete|inspect|check|unally|enderchest|spy|help.
 */
public final class TeamAdminCommand implements TabExecutor {

    private static final List<String> SUBCOMMANDS = List.of("help", "delete", "remove", "inspect", "check", "unally", "enderchest", "ec", "spy");

    private final TeamManager teamManager;
    private final GuiManager guiManager;
    private final SettingsConfig settings;
    private final LanguageConfig language;
    private final SoundConfig sounds;

    public TeamAdminCommand(TeamManager teamManager, GuiManager guiManager, SettingsConfig settings,
                            LanguageConfig language, SoundConfig sounds) {
        this.teamManager = teamManager;
        this.guiManager = guiManager;
        this.settings = settings;
        this.language = language;
        this.sounds = sounds;
    }

    public static boolean hasAdminPerm(CommandSender sender) {
        return sender.hasPermission("sochillteam.admin") || sender.hasPermission("team.admin");
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!hasAdminPerm(sender)) {
            language.send(sender, "info-no-perm");
            if (sender instanceof Player p) sounds.play(p, "error");
            return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            language.send(sender, "misc-help-admin");
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "delete", "remove" -> {
                if (args.length < 2) {
                    language.send(sender, "error-invalid-command");
                    return true;
                }
                Optional<Team> opt = teamManager.getTeamByTag(args[1]);
                if (opt.isEmpty()) {
                    language.send(sender, "error-team-not-found");
                    return true;
                }
                Team team = opt.get();
                String tag = team.getTag();
                String logName = teamManager.disbandTeam(team, sender instanceof Player p ? p : null, true);
                language.send(sender, "error-admin-team-disbanded", "%team_tag%", tag, "%file_name%", logName == null ? "none" : logName);
                if (sender instanceof Player p) sounds.play(p, "success-admin");
            }
            case "inspect" -> {
                if (args.length < 2) {
                    language.send(sender, "error-invalid-command");
                    return true;
                }
                Optional<Team> opt = teamManager.getTeamByTag(args[1]);
                if (opt.isEmpty()) {
                    language.send(sender, "error-team-not-found");
                    return true;
                }
                Team team = opt.get();
                if (sender instanceof Player admin) {
                    guiManager.openAdminInspectMenu(admin, team);
                } else {
                    language.send(sender, "info-team-inspect",
                            "%team_tag%", team.getTag(),
                            "%team_score%", NumberUtils.formatPlain(team.getScore()),
                            "%team_bank%", settings.formatMoney(team.getBankBalance()),
                            "%team_kills%", String.valueOf(teamManager.getTotalKills(team)),
                            "%team_deaths%", String.valueOf(teamManager.getTotalDeaths(team)),
                            "%team_members%", String.valueOf(team.getMembers().size()));
                }
            }
            case "check" -> {
                if (args.length < 2) {
                    language.send(sender, "error-invalid-command");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    language.send(sender, "error-invalid-player");
                    return true;
                }
                Optional<Team> opt = teamManager.getTeamByPlayer(target);
                if (opt.isEmpty()) {
                    language.send(sender, "error-target-no-team");
                    return true;
                }
                language.send(sender, "info-player-team", "%player%", target.getName(), "%team_tag%", opt.get().getTag());
            }
            case "unally" -> {
                if (args.length < 3) {
                    language.send(sender, "error-invalid-command");
                    return true;
                }
                Optional<Team> t1 = teamManager.getTeamByTag(args[1]);
                Optional<Team> t2 = teamManager.getTeamByTag(args[2]);
                if (t1.isEmpty() || t2.isEmpty()) {
                    language.send(sender, "error-team-not-found");
                    return true;
                }
                if (!t1.get().isAlliedWith(t2.get().getTeamUuid())) {
                    language.send(sender, "error-teams-not-allied");
                    return true;
                }
                teamManager.removeAlly(null, t1.get(), t2.get(), true);
                language.send(sender, "info-unally-success");
                if (sender instanceof Player p) sounds.play(p, "success-admin");
            }
            case "enderchest", "ec" -> {
                if (!(sender instanceof Player admin)) {
                    language.send(sender, "error-invalid-command");
                    return true;
                }
                if (args.length < 2) {
                    language.send(sender, "error-invalid-command");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                Optional<Team> opt = target != null ? teamManager.getTeamByPlayer(target) : teamManager.getTeamByTag(args[1]);
                if (opt.isEmpty()) {
                    language.send(sender, target != null ? "error-target-no-team" : "error-team-not-found");
                    return true;
                }
                teamManager.openEnderchest(admin, opt.get(), true);
            }
            case "spy" -> {
                if (sender instanceof Player admin) {
                    teamManager.toggleSpy(admin);
                }
            }
            default -> language.send(sender, "error-invalid-command");
        }
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (!hasAdminPerm(sender)) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            return filterPrefix(SUBCOMMANDS, args[0]);
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            return switch (sub) {
                case "delete", "remove", "inspect", "unally" -> filterPrefix(teamTags(), args[1]);
                case "check", "enderchest", "ec" -> filterPrefix(onlinePlayers(), args[1]);
                default -> Collections.emptyList();
            };
        }
        if (args.length == 3 && sub.equals("unally")) {
            return filterPrefix(teamTags(), args[2]);
        }
        return Collections.emptyList();
    }

    private List<String> teamTags() {
        List<String> tags = new ArrayList<>();
        teamManager.getAllTeams().forEach(t -> tags.add(t.getTag()));
        return tags;
    }

    private List<String> onlinePlayers() {
        List<String> names = new ArrayList<>();
        Bukkit.getOnlinePlayers().forEach(p -> names.add(p.getName()));
        return names;
    }

    private List<String> filterPrefix(List<String> items, String input) {
        String lower = input.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String s : items) {
            if (s.toLowerCase(Locale.ROOT).startsWith(lower)) {
                out.add(s);
            }
        }
        return out;
    }
}
