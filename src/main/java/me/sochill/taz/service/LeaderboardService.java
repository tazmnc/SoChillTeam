package me.sochill.taz.service;

import me.sochill.taz.api.enums.CustomStatistics;
import me.sochill.taz.model.Team;
import me.sochill.taz.model.UserData;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Computes and caches team leaderboard scores and 1-based ranks.
 */
public final class LeaderboardService {

    private volatile List<Team> rankedTeams = Collections.emptyList();

    public static double computeScore(int kills, int deaths, double bankBalance,
                                      double killFactor, double deathFactor, double moneyFactor) {
        return (kills * killFactor) - (deaths * deathFactor) + (bankBalance * moneyFactor);
    }

    public void refresh(Collection<Team> teams, Map<UUID, UserData> users,
                        double killFactor, double deathFactor, double moneyFactor) {
        List<Team> list = new ArrayList<>(teams);
        for (Team team : list) {
            int kills = 0;
            int deaths = 0;
            for (UUID memberUuid : team.getMembers().keySet()) {
                UserData u = users.get(memberUuid);
                if (u != null) {
                    kills += u.getStat(CustomStatistics.KILLS);
                    deaths += u.getStat(CustomStatistics.DEATHS);
                }
            }
            double score = computeScore(kills, deaths, team.getBankBalance(), killFactor, deathFactor, moneyFactor);
            team.setScore(score);
        }

        list.sort(Comparator.comparingDouble(Team::getScore).reversed()
                .thenComparing(Team::getTag, String.CASE_INSENSITIVE_ORDER));

        for (int i = 0; i < list.size(); i++) {
            list.get(i).setRank(i + 1);
        }
        this.rankedTeams = Collections.unmodifiableList(list);
    }

    public List<Team> getRankedTeams() {
        return rankedTeams;
    }

    public Team getTeamAtRank(int oneBasedRank) {
        List<Team> snapshot = rankedTeams;
        if (oneBasedRank < 1 || oneBasedRank > snapshot.size()) {
            return null;
        }
        return snapshot.get(oneBasedRank - 1);
    }
}
