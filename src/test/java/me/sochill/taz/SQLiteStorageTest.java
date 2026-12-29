package me.sochill.taz;

import me.sochill.taz.api.enums.CustomStatistics;
import me.sochill.taz.api.enums.RolePermission;
import me.sochill.taz.model.Role;
import me.sochill.taz.model.Team;
import me.sochill.taz.model.TeamHome;
import me.sochill.taz.model.TeamMember;
import me.sochill.taz.model.UserData;
import me.sochill.taz.storage.SQLiteStorage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SQLiteStorageTest {

    @TempDir
    Path tempDir;

    @Test
    void fullCrudRoundTripAndCascadeDelete() throws Exception {
        Role leader = new Role("leader", "Leader", -1, EnumSet.allOf(RolePermission.class));
        Role member = new Role("member", "Member", 6, Set.of(RolePermission.USE_HOME));

        File dbFile = tempDir.resolve("test.db").toFile();
        SQLiteStorage storage = new SQLiteStorage(dbFile, key -> "leader".equals(key) ? leader : member);
        storage.init();
        try {
            UUID team1Id = UUID.randomUUID();
            UUID team2Id = UUID.randomUUID();
            UUID owner1 = UUID.randomUUID();
            UUID member1 = UUID.randomUUID();
            UUID owner2 = UUID.randomUUID();

            Team t1 = new Team(team1Id, owner1, "Alice", "Alpha", false, 5);
            t1.setColorKey("aqua");
            t1.setBankBalance(12345.5);
            t1.setLastTagChangeMillis(1700000000000L);
            t1.setEnderchestBase64("AAAA");
            t1.getMembers().put(owner1, new TeamMember(owner1, "Alice", leader));
            t1.getMembers().put(member1, new TeamMember(member1, "Bob", member));
            t1.addHome(new TeamHome("base", "world", 10.5, 64.0, -20.25, 90.0f, 0.0f));
            t1.getAllies().add(team2Id);

            Team t2 = new Team(team2Id, owner2, "Charlie", "Beta", true, 3);
            t2.getMembers().put(owner2, new TeamMember(owner2, "Charlie", leader));
            t2.getAllies().add(team1Id);

            storage.saveTeam(t1);
            storage.saveTeam(t2);

            UserData u = new UserData(owner1, "Alice");
            u.setTeamUuid(team1Id);
            u.setStat(CustomStatistics.KILLS, 7);
            u.setStat(CustomStatistics.DEATHS, 2);
            u.setStat(CustomStatistics.BLOCKS_BROKEN, 150);
            u.setStat(CustomStatistics.BLOCKS_PLACED, 80);
            u.setStat(CustomStatistics.MOBS_KILLED, 42);
            u.setStat(CustomStatistics.LEVEL, 30);
            storage.saveUser(u);

            // Reload and assert
            Map<UUID, Team> loadedTeams = storage.loadAllTeams();
            assertEquals(2, loadedTeams.size());
            Team rt1 = loadedTeams.get(team1Id);
            assertNotNull(rt1);
            assertEquals("Alpha", rt1.getTag());
            assertEquals("aqua", rt1.getColorKey());
            assertEquals(12345.5, rt1.getBankBalance(), 0.001);
            assertFalse(rt1.isFriendlyFireEnabled());
            assertEquals(5, rt1.getMaxHomes());
            assertEquals(1700000000000L, rt1.getLastTagChangeMillis());
            assertEquals("AAAA", rt1.getEnderchestBase64());
            assertEquals(2, rt1.getMembers().size());
            assertEquals("leader", rt1.getMember(owner1).getRole().getKey());
            assertEquals("member", rt1.getMember(member1).getRole().getKey());
            assertNotNull(rt1.getHome("base"));
            assertEquals(10.5, rt1.getHome("base").x(), 0.001);
            assertTrue(rt1.isAlliedWith(team2Id));

            // Update enderchest only
            storage.saveEnderchest(team1Id, "BBBB");
            assertEquals("BBBB", storage.loadAllTeams().get(team1Id).getEnderchestBase64());

            // Check user round-trip
            UserData ru = storage.loadUser(owner1).orElseThrow();
            assertEquals(team1Id, ru.getTeamUuid());
            assertEquals(7, ru.getStat(CustomStatistics.KILLS));
            assertEquals(2, ru.getStat(CustomStatistics.DEATHS));
            assertEquals(150, ru.getStat(CustomStatistics.BLOCKS_BROKEN));
            assertEquals(30, ru.getStat(CustomStatistics.LEVEL));

            // Delete team1 and verify cascade cleanup
            storage.deleteTeam(team1Id);
            Map<UUID, Team> afterDelete = storage.loadAllTeams();
            assertEquals(1, afterDelete.size());
            assertFalse(afterDelete.get(team2Id).isAlliedWith(team1Id));
            assertNull(storage.loadUser(owner1).orElseThrow().getTeamUuid());
        } finally {
            storage.close();
        }
    }
}
