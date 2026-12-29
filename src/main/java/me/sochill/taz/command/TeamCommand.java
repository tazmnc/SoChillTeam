package me.sochill.taz.command;

import me.sochill.taz.api.enums.RolePermission;
import me.sochill.taz.config.LanguageConfig;
import me.sochill.taz.config.SettingsConfig;
import me.sochill.taz.config.SoundConfig;
import me.sochill.taz.gui.GuiManager;
import me.sochill.taz.model.InviteEntry;
import me.sochill.taz.model.Team;
import me.sochill.taz.model.TeamColor;
import me.sochill.taz.model.TeamHome;
import me.sochill.taz.model.TeamMember;
import me.sochill.taz.model.UserData;
import me.sochill.taz.service.ChatInputService;
import me.sochill.taz.service.TeamManager;
import me.sochill.taz.service.TeleportService;
import me.sochill.taz.util.NumberUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Primary /team command handler covering the main GUI and all team subcommands with tab completion.
 */
public final class TeamCommand implements TabExecutor {

    private static final List<String> SUBCOMMANDS = List.of(
            "gui", "help", "create", "invite", "accept", "deny", "leave", "quit",
            "kick", "promote", "demote", "home", "sethome", "delhome", "deletehome", "removehome",
            "enderchest", "ec", "bank", "stats", "allies", "ally", "info", "leaderboard", "top", "tag", "color"
    );

    private final TeamManager teamManager;
    private final GuiManager guiManager;
    private final SettingsConfig settings;
    private final LanguageConfig language;
    private final SoundConfig sounds;
    private final TeleportService teleportService;
    private final ChatInputService chatInput;

    public TeamCommand(TeamManager teamManager,
                       GuiManager guiManager,
                       SettingsConfig settings,
                       LanguageConfig language,
                       SoundConfig sounds,
                       TeleportService teleportService,
                       ChatInputService chatInput) {
        this.teamManager = teamManager;
        this.guiManager = guiManager;
        this.settings = settings;
        this.language = language;
        this.sounds = sounds;
        this.teleportService = teleportService;
        this.chatInput = chatInput;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            language.send(sender, "error-invalid-command");
            return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("gui")) {
            guiManager.openTeamMenu(player);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "help" -> language.send(player, "misc-help");
            case "create" -> handleCreate(player, args);
            case "invite" -> handleInvite(player, args);
            case "accept" -> handleAccept(player, args);
            case "deny" -> handleDeny(player, args);
            case "leave", "quit" -> teamManager.leaveOrDisband(player);
            case "kick" -> handleKick(player, args);
            case "promote" -> handlePromote(player, args);
            case "demote" -> handleDemote(player, args);
            case "home" -> handleHome(player, args);
            case "sethome" -> handleSetHome(player, args);
            case "delhome", "deletehome", "removehome" -> handleDelHome(player, args);
            case "enderchest", "ec" -> guiManager.openEnderchest(player);
            case "bank" -> handleBank(player, args);
            case "stats" -> guiManager.openStatsMenu(player);
            case "allies" -> guiManager.openAlliesMenu(player, 0);
            case "ally" -> handleAlly(player, args);
            case "info" -> handleInfo(player, args);
            case "leaderboard", "top" -> guiManager.openLeaderboardMenu(player, 0);
            case "tag" -> handleTag(player, args);
            case "color" -> handleColor(player, args);
            default -> {
                language.send(player, "error-invalid-command");
                sounds.play(player, "error");
            }
        }
        return true;
    }

    private void handleCreate(Player player, String[] args) {
        if (args.length >= 2) {
            teamManager.createTeam(player, args[1]);
            return;
        }
        if (!teamManager.canStartTeamCreation(player)) {
            return;
        }
        language.send(player, "info-chat-team-tag", "%max%", String.valueOf(settings.getTeamTagMaxLength()));
        chatInput.awaitInput(player, tag -> teamManager.createTeam(player, tag));
    }

    private void handleInvite(Player player, String[] args) {
        if (args.length < 2) {
            language.send(player, "error-invalid-command");
            return;
        }
        teamManager.invitePlayer(player, args[1]);
    }

    private void handleAccept(Player player, String[] args) {
        if (args.length < 2) {
            language.send(player, "error-invalid-command");
            return;
        }
        UserData user = teamManager.getOrCreateUser(player);
        user.pruneExpiredInvites(settings.getInviteLifetimeSeconds());
        InviteEntry teamInvite = findInviteBySender(user.getTeamInvites().values(), args[1]);
        if (teamInvite != null) {
            teamManager.acceptTeamInvite(player, teamInvite);
            return;
        }
        InviteEntry allyInvite = findInviteBySender(user.getAllyInvites().values(), args[1]);
        if (allyInvite != null) {
            teamManager.acceptAllyInvite(player, allyInvite);
            return;
        }
        language.send(player, "error-no-such-invite");
        sounds.play(player, "error");
    }

    private void handleDeny(Player player, String[] args) {
        if (args.length < 2) {
            language.send(player, "error-invalid-command");
            return;
        }
        UserData user = teamManager.getOrCreateUser(player);
        user.pruneExpiredInvites(settings.getInviteLifetimeSeconds());
        InviteEntry teamInvite = findInviteBySender(user.getTeamInvites().values(), args[1]);
        if (teamInvite != null) {
            teamManager.denyTeamInvite(player, teamInvite);
            return;
        }
        InviteEntry allyInvite = findInviteBySender(user.getAllyInvites().values(), args[1]);
        if (allyInvite != null) {
            teamManager.denyAllyInvite(player, allyInvite);
            return;
        }
        language.send(player, "error-no-such-invite");
        sounds.play(player, "error");
    }

    private InviteEntry findInviteBySender(Iterable<InviteEntry> entries, String senderName) {
        for (InviteEntry e : entries) {
            if (e.senderName().equalsIgnoreCase(senderName) || e.senderTeamTag().equalsIgnoreCase(senderName)) {
                return e;
            }
        }
        return null;
    }

    private void handleKick(Player player, String[] args) {
        Team team = requireTeam(player);
        if (team == null) return;
        if (args.length < 2) {
            language.send(player, "error-invalid-command");
            return;
        }
        TeamMember target = findMemberByName(team, args[1]);
        if (target == null) {
            language.send(player, "info-not-in-your-team");
            sounds.play(player, "error");
            return;
        }
        teamManager.kickMember(player, team, target);
    }

    private void handlePromote(Player player, String[] args) {
        Team team = requireTeam(player);
        if (team == null) return;
        if (args.length < 2) {
            language.send(player, "error-invalid-command");
            return;
        }
        TeamMember target = findMemberByName(team, args[1]);
        if (target == null) {
            language.send(player, "info-not-in-your-team");
            sounds.play(player, "error");
            return;
        }
        teamManager.promoteMember(player, team, target);
    }

    private void handleDemote(Player player, String[] args) {
        Team team = requireTeam(player);
        if (team == null) return;
        if (args.length < 2) {
            language.send(player, "error-invalid-command");
            return;
        }
        TeamMember target = findMemberByName(team, args[1]);
        if (target == null) {
            language.send(player, "info-not-in-your-team");
            sounds.play(player, "error");
            return;
        }
        teamManager.demoteMember(player, team, target);
    }

    private void handleHome(Player player, String[] args) {
        if (args.length < 2) {
            guiManager.openHomeMenu(player, 0);
            return;
        }
        if (!settings.isEnableHome()) {
            language.send(player, "error-feature-disabled");
            sounds.play(player, "error");
            return;
        }
        Team team = requireTeam(player);
        if (team == null) return;
        TeamMember member = team.getMember(player.getUniqueId());
        if (member == null || !member.hasPermission(RolePermission.USE_HOME)) {
            language.send(player, "error-not-allowed");
            sounds.play(player, "error");
            return;
        }
        if (team.getMembers().size() < settings.getHomeMinMembers()) {
            language.send(player, "error-not-enough-members", "%min%", String.valueOf(settings.getHomeMinMembers()));
            sounds.play(player, "error");
            return;
        }
        TeamHome home = team.getHome(args[1]);
        if (home == null) {
            language.send(player, "error-home-not-found", "%home%", args[1]);
            sounds.play(player, "error");
            return;
        }
        Location loc = home.toLocation();
        if (loc == null) {
            language.send(player, "error-home-not-found", "%home%", args[1]);
            sounds.play(player, "error");
            return;
        }
        teleportService.teleportWithCountdown(player, loc);
    }

    private void handleSetHome(Player player, String[] args) {
        Team team = requireTeam(player);
        if (team == null) return;
        if (args.length < 2) {
            language.send(player, "error-invalid-command");
            return;
        }
        teamManager.setHome(player, team, args[1], player.getLocation());
    }

    private void handleDelHome(Player player, String[] args) {
        Team team = requireTeam(player);
        if (team == null) return;
        if (args.length < 2) {
            language.send(player, "error-invalid-command");
            return;
        }
        teamManager.deleteHome(player, team, args[1]);
    }

    private void handleBank(Player player, String[] args) {
        if (args.length == 1) {
            guiManager.openBankMenu(player);
            return;
        }
        Team team = requireTeam(player);
        if (team == null) return;
        if (args.length < 3) {
            language.send(player, "error-invalid-command");
            return;
        }
        double amount;
        try {
            amount = Double.parseDouble(args[2]);
            if (amount <= 0 || !Double.isFinite(amount)) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException ex) {
            language.send(player, "error-invalid-command");
            sounds.play(player, "error");
            return;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        if (action.equals("deposit") || action.equals("add")) {
            teamManager.depositBank(player, team, amount);
        } else if (action.equals("withdraw") || action.equals("take")) {
            teamManager.withdrawBank(player, team, amount);
        } else {
            language.send(player, "error-invalid-command");
        }
    }

    private void handleAlly(Player player, String[] args) {
        if (args.length < 3) {
            language.send(player, "error-invalid-command");
            return;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        if (action.equals("add")) {
            teamManager.sendAllyInvite(player, args[2]);
        } else if (action.equals("remove")) {
            Team team = requireTeam(player);
            if (team == null) return;
            Optional<Team> targetOpt = teamManager.getTeamByTag(args[2]);
            if (targetOpt.isEmpty()) {
                language.send(player, "error-team-not-found");
                sounds.play(player, "error");
                return;
            }
            teamManager.removeAlly(player, team, targetOpt.get());
        } else {
            language.send(player, "error-invalid-command");
        }
    }

    private void handleInfo(Player player, String[] args) {
        Optional<Team> opt = args.length >= 2
                ? teamManager.getTeamByTag(args[1])
                : teamManager.getTeamByPlayer(player);
        if (opt.isEmpty()) {
            language.send(player, args.length >= 2 ? "error-team-not-found" : "error-no-team");
            sounds.play(player, "error");
            return;
        }
        Team team = opt.get();
        language.send(player, "info-team-inspect",
                "%team_tag%", team.getTag(),
                "%team_score%", NumberUtils.formatPlain(team.getScore()),
                "%team_bank%", settings.formatMoney(team.getBankBalance()),
                "%team_kills%", String.valueOf(teamManager.getTotalKills(team)),
                "%team_deaths%", String.valueOf(teamManager.getTotalDeaths(team)),
                "%team_members%", String.valueOf(team.getMembers().size()));
    }

    private void handleTag(Player player, String[] args) {
        Team team = requireTeam(player);
        if (team == null) return;
        if (args.length < 2) {
            language.send(player, "error-invalid-command");
            return;
        }
        teamManager.changeTag(player, team, args[1]);
    }

    private void handleColor(Player player, String[] args) {
        if (args.length < 2) {
            guiManager.openColorMenu(player, 0);
            return;
        }
        Team team = requireTeam(player);
        if (team == null) return;
        TeamColor chosen = null;
        for (TeamColor color : settings.getColors()) {
            if (color.key().equalsIgnoreCase(args[1]) || color.name().equalsIgnoreCase(args[1])) {
                chosen = color;
                break;
            }
        }
        if (chosen == null) {
            language.send(player, "error-invalid-command");
            sounds.play(player, "error");
            return;
        }
        teamManager.changeColor(player, team, chosen);
    }

    private Team requireTeam(Player player) {
        Optional<Team> opt = teamManager.getTeamByPlayer(player);
        if (opt.isEmpty()) {
            language.send(player, "error-no-team");
            sounds.play(player, "error");
            return null;
        }
        return opt.get();
    }

    private TeamMember findMemberByName(Team team, String name) {
        for (TeamMember member : team.getMembers().values()) {
            if (member.getUsername().equalsIgnoreCase(name)) {
                return member;
            }
        }
        return null;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            return filterPrefix(SUBCOMMANDS, args[0]);
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            return switch (sub) {
                case "invite" -> filterPrefix(onlinePlayerNames(), args[1]);
                case "accept", "deny" -> {
                    UserData u = teamManager.getOrCreateUser(player);
                    List<String> names = new ArrayList<>();
                    u.getTeamInvites().values().forEach(i -> names.add(i.senderName()));
                    u.getAllyInvites().values().forEach(i -> names.add(i.senderName()));
                    yield filterPrefix(names, args[1]);
                }
                case "kick", "promote", "demote" -> {
                    Optional<Team> opt = teamManager.getTeamByPlayer(player);
                    if (opt.isEmpty()) yield Collections.emptyList();
                    List<String> names = new ArrayList<>();
                    opt.get().getNonOwnerMembersSorted().forEach(m -> names.add(m.getUsername()));
                    yield filterPrefix(names, args[1]);
                }
                case "home", "delhome", "deletehome", "removehome" -> {
                    Optional<Team> opt = teamManager.getTeamByPlayer(player);
                    if (opt.isEmpty()) yield Collections.emptyList();
                    List<String> names = new ArrayList<>();
                    opt.get().getHomes().values().forEach(h -> names.add(h.name()));
                    yield filterPrefix(names, args[1]);
                }
                case "ally" -> filterPrefix(List.of("add", "remove"), args[1]);
                case "bank" -> filterPrefix(List.of("deposit", "withdraw"), args[1]);
                case "info" -> filterPrefix(allTeamTags(), args[1]);
                case "color" -> {
                    List<String> keys = new ArrayList<>();
                    settings.getColors().forEach(c -> keys.add(c.key()));
                    yield filterPrefix(keys, args[1]);
                }
                default -> Collections.emptyList();
            };
        }
        if (args.length == 3 && sub.equals("ally")) {
            if (args[1].equalsIgnoreCase("add")) {
                return filterPrefix(onlinePlayerNames(), args[2]);
            }
            if (args[1].equalsIgnoreCase("remove")) {
                Optional<Team> opt = teamManager.getTeamByPlayer(player);
                if (opt.isEmpty()) return Collections.emptyList();
                List<String> allyTags = new ArrayList<>();
                for (UUID allyId : opt.get().getAllies()) {
                    teamManager.getTeam(allyId).ifPresent(t -> allyTags.add(t.getTag()));
                }
                return filterPrefix(allyTags, args[2]);
            }
        }
        return Collections.emptyList();
    }

    private List<String> onlinePlayerNames() {
        List<String> list = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            list.add(p.getName());
        }
        return list;
    }

    private List<String> allTeamTags() {
        List<String> list = new ArrayList<>();
        for (Team t : teamManager.getAllTeams()) {
            list.add(t.getTag());
        }
        return list;
    }

    private List<String> filterPrefix(List<String> candidates, String input) {
        String lower = input.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String c : candidates) {
            if (c.toLowerCase(Locale.ROOT).startsWith(lower)) {
                out.add(c);
            }
        }
        return out;
    }
}
