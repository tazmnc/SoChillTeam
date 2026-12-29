package me.sochill.taz.hook;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import me.sochill.taz.config.LanguageConfig;
import me.sochill.taz.config.SettingsConfig;
import me.sochill.taz.model.Team;
import me.sochill.taz.model.TeamColor;
import me.sochill.taz.model.TeamMember;
import me.sochill.taz.service.TeamManager;
import me.sochill.taz.util.ColorUtils;
import me.sochill.taz.util.NumberUtils;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * PlaceholderAPI expansion registered under both "sochillteam" and "zelteams" identifiers.
 */
public final class PlaceholderHook extends PlaceholderExpansion {

    private final String identifier;
    private final String version;
    private final TeamManager teamManager;
    private final SettingsConfig settings;
    private final LanguageConfig language;

    public PlaceholderHook(String identifier, String version, TeamManager teamManager,
                           SettingsConfig settings, LanguageConfig language) {
        this.identifier = identifier;
        this.version = version;
        this.teamManager = teamManager;
        this.settings = settings;
        this.language = language;
    }

    @Override
    public @NotNull String getIdentifier() {
        return identifier;
    }

    @Override
    public @NotNull String getAuthor() {
        return "MinhTaz";
    }

    @Override
    public @NotNull String getVersion() {
        return version;
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onRequest(OfflinePlayer offlinePlayer, @NotNull String rawParams) {
        String params = rawParams.toLowerCase(Locale.ROOT);

        // Leaderboard placeholders do not require the viewer to be in a team
        if (params.startsWith("top_tag_")) {
            Team t = parseTopTeam(params.substring("top_tag_".length()));
            return t != null ? t.getTag() : language.getRaw("misc-empty-team-placeholder", "N/A");
        }
        if (params.startsWith("top_score_")) {
            Team t = parseTopTeam(params.substring("top_score_".length()));
            return t != null ? NumberUtils.formatPlain(t.getScore()) : "0";
        }
        if (params.startsWith("top_kills_")) {
            Team t = parseTopTeam(params.substring("top_kills_".length()));
            return t != null ? String.valueOf(teamManager.getTotalKills(t)) : "0";
        }
        if (params.startsWith("top_bank_")) {
            Team t = parseTopTeam(params.substring("top_bank_".length()));
            return t != null ? settings.formatMoney(t.getBankBalance()) : "0";
        }
        if (params.startsWith("top_")) {
            Team t = parseTopTeam(params.substring("top_".length()));
            if (t == null) {
                return language.getRaw("misc-empty-team-placeholder", "N/A");
            }
            String fmt = language.getRaw("misc-leaderboard-papi-format",
                    "&e%rank% &7(&e%team_score%&7) - &6%team_tag% &7- &a%team_balance%$ &7- &eK:%kills% &7- &eD:%deaths% &7- &eM:%team_size%");
            return ColorUtils.replacePlaceholders(fmt,
                    "%rank%", String.valueOf(t.getRank()),
                    "%team_score%", NumberUtils.formatPlain(t.getScore()),
                    "%team_tag%", t.getTag(),
                    "%team_balance%", settings.formatMoney(t.getBankBalance()),
                    "%kills%", String.valueOf(teamManager.getTotalKills(t)),
                    "%deaths%", String.valueOf(teamManager.getTotalDeaths(t)),
                    "%team_size%", String.valueOf(t.getMembers().size()));
        }

        if (offlinePlayer == null) {
            return "";
        }
        Optional<Team> opt = teamManager.getTeamByPlayer(offlinePlayer.getUniqueId());
        String emptyTeam = language.getRaw("misc-empty-team-placeholder", "N/A");

        if (params.equals("has_team")) {
            return opt.isPresent()
                    ? language.getRaw("misc-has-team-papi", "Yes")
                    : language.getRaw("misc-no-team-papi", "No");
        }
        if (opt.isEmpty()) {
            return switch (params) {
                case "tag", "tag_formatted", "colored_tag", "owner" -> emptyTeam;
                case "color" -> "&f";
                case "role" -> language.getRaw("misc-no-role-papi", "No Role");
                case "allies" -> language.getRaw("misc-no-ally-papi", "No Ally");
                case "members_count", "members_online", "max_members", "bank", "bank_formatted",
                     "kills", "deaths", "kdr", "score", "rank", "allies_count" -> "0";
                case "friendly_fire" -> "false";
                default -> null;
            };
        }

        Team team = opt.get();
        TeamColor color = teamManager.getTeamColor(team);
        int kills = teamManager.getTotalKills(team);
        int deaths = teamManager.getTotalDeaths(team);

        return switch (params) {
            case "tag" -> team.getTag();
            case "tag_formatted" -> settings.getTeamTagPlaceholder().replace("%value%", team.getTag());
            case "color" -> color.color();
            case "colored_tag" -> color.color() + team.getTag();
            case "role" -> {
                TeamMember m = team.getMember(offlinePlayer.getUniqueId());
                yield (m != null && m.getRole() != null) ? m.getRole().getName() : language.getRaw("misc-no-role-papi", "No Role");
            }
            case "owner" -> team.getOwnerName();
            case "members_count" -> String.valueOf(team.getMembers().size());
            case "members_online" -> {
                int online = 0;
                for (UUID memberId : team.getMembers().keySet()) {
                    if (Bukkit.getPlayer(memberId) != null) online++;
                }
                yield String.valueOf(online);
            }
            case "max_members" -> {
                Player ownerOnline = Bukkit.getPlayer(team.getOwnerUuid());
                yield String.valueOf(ownerOnline != null ? teamManager.getMaxMembers(ownerOnline) : settings.getDefaultMaxMembers());
            }
            case "bank" -> NumberUtils.formatPlain(team.getBankBalance());
            case "bank_formatted" -> settings.formatMoney(team.getBankBalance());
            case "kills" -> String.valueOf(kills);
            case "deaths" -> String.valueOf(deaths);
            case "kdr" -> NumberUtils.formatPlain(deaths == 0 ? kills : (double) kills / deaths);
            case "score" -> NumberUtils.formatPlain(team.getScore());
            case "rank" -> String.valueOf(team.getRank());
            case "allies_count" -> String.valueOf(team.getAllies().size());
            case "allies" -> {
                if (team.getAllies().isEmpty()) {
                    yield language.getRaw("misc-no-ally-papi", "No Ally");
                }
                List<String> names = new ArrayList<>();
                for (UUID allyId : team.getAllies()) {
                    teamManager.getTeam(allyId).ifPresent(a -> names.add(a.getTag()));
                }
                yield names.isEmpty() ? language.getRaw("misc-no-ally-papi", "No Ally") : String.join(", ", names);
            }
            case "friendly_fire" -> String.valueOf(team.isFriendlyFireEnabled());
            default -> null;
        };
    }

    private Team parseTopTeam(String indexStr) {
        try {
            int rank = Integer.parseInt(indexStr.trim());
            return teamManager.getTeamAtRank(rank);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
