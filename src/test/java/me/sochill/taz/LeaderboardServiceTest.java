package me.sochill.taz;

import me.sochill.taz.api.enums.CustomStatistics;
import me.sochill.taz.model.Team;
import me.sochill.taz.model.TeamMember;
import me.sochill.taz.model.UserData;
import me.sochill.taz.service.LeaderboardService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class LeaderboardServiceTest {

    @Test
    void computesScoreAndAssignsDescendingRanks() {
        UUID u1Id = UUID.randomUUID();
        UUID u2Id = UUID.randomUUID();
        UUID u3Id = UUID.randomUUID();

        UserData u1 = new UserData(u1Id, "P1");
        u1.setStat(CustomStatistics.KILLS, 10);
        u1.setStat(CustomStatistics.DEATHS, 2); // 10*3 - 2*3 = 24

        UserData u2 = new UserData(u2Id, "P2");
        u2.setStat(CustomStatistics.KILLS, 2);
        u2.setStat(CustomStatistics.DEATHS, 0); // 6 + 100*0.5 = 56

        UserData u3 = new UserData(u3Id, "P3");
        u3.setStat(CustomStatistics.KILLS, 1);
        u3.setStat(CustomStatistics.DEATHS, 5); // -12

        Team t1 = new Team(UUID.randomUUID(), u1Id, "P1", "Alpha", true, 3);
        t1.getMembers().put(u1Id, new TeamMember(u1Id, "P1", null));
        t1.setBankBalance(20); // +10 => 34

        Team t2 = new Team(UUID.randomUUID(), u2Id, "P2", "Bravo", true, 3);
        t2.getMembers().put(u2Id, new TeamMember(u2Id, "P2", null));
        t2.setBankBalance(100); // +50 => 56

        Team t3 = new Team(UUID.randomUUID(), u3Id, "P3", "Charlie", true, 3);
        t3.getMembers().put(u3Id, new TeamMember(u3Id, "P3", null));
        t3.setBankBalance(0); // => -12

        LeaderboardService service = new LeaderboardService();
        service.refresh(List.of(t1, t2, t3), Map.of(u1Id, u1, u2Id, u2, u3Id, u3), 3.0, 3.0, 0.5);

        assertEquals(3, service.getRankedTeams().size());
        assertEquals("Bravo", service.getTeamAtRank(1).getTag());
        assertEquals(56.0, service.getTeamAtRank(1).getScore(), 0.001);
        assertEquals(1, t2.getRank());

        assertEquals("Alpha", service.getTeamAtRank(2).getTag());
        assertEquals(34.0, service.getTeamAtRank(2).getScore(), 0.001);
        assertEquals(2, t1.getRank());

        assertEquals("Charlie", service.getTeamAtRank(3).getTag());
        assertEquals(-12.0, service.getTeamAtRank(3).getScore(), 0.001);
        assertEquals(3, t3.getRank());

        assertNull(service.getTeamAtRank(0));
        assertNull(service.getTeamAtRank(4));
    }
}
