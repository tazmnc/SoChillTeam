package me.sochill.taz;

import me.sochill.taz.api.enums.RolePermission;
import me.sochill.taz.model.Role;
import me.sochill.taz.model.TeamMember;
import me.sochill.taz.util.ColorUtils;
import me.sochill.taz.util.DurationUtils;
import me.sochill.taz.util.NumberUtils;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RoleAndUtilTest {

    @Test
    void leaderPriorityMinusOneOutranksAllRoles() {
        Role leader = new Role("leader", "Leader", -1, EnumSet.allOf(RolePermission.class));
        Role coLeader = new Role("co-leader", "Co-Leader", 10, EnumSet.allOf(RolePermission.class));
        Role officer = new Role("officer", "Officer", 8, EnumSet.allOf(RolePermission.class));
        Role member = new Role("member", "Member", 6, Set.of(RolePermission.USE_HOME));
        Role recruit = new Role("recruit", "Recruit", 1, Set.of(RolePermission.USE_HOME));

        assertTrue(leader.isHigherThan(coLeader));
        assertTrue(coLeader.isHigherThan(officer));
        assertTrue(officer.isHigherThan(member));
        assertTrue(member.isHigherThan(recruit));
        assertFalse(coLeader.isHigherThan(leader));

        List<Role> asc = List.of(recruit, member, officer, coLeader, leader);
        assertEquals(member, TeamMember.getNextPromotionRole(recruit, asc));
        assertEquals(coLeader, TeamMember.getNextPromotionRole(officer, asc));
        assertNull(TeamMember.getNextPromotionRole(coLeader, asc));
        assertEquals(recruit, TeamMember.getNextDemotionRole(member, asc));
        assertNull(TeamMember.getNextDemotionRole(recruit, asc));

        TeamMember leaderM = new TeamMember(UUID.randomUUID(), "Boss", leader);
        TeamMember officerM = new TeamMember(UUID.randomUUID(), "Off", officer);
        TeamMember memberM = new TeamMember(UUID.randomUUID(), "Mem", member);
        TeamMember recruitM = new TeamMember(UUID.randomUUID(), "Rec", recruit);

        assertTrue(leaderM.canPromote(officerM, asc));
        assertFalse(officerM.canPromote(memberM, asc)); // next rank is officer (equal to actor)
        assertTrue(officerM.canPromote(recruitM, asc)); // next rank is member (< officer)
        assertTrue(officerM.canDemote(memberM, asc));
        assertFalse(officerM.canKick(leaderM));
        assertTrue(leaderM.canKick(officerM));
    }

    @Test
    void durationAndNumberFormattingWork() {
        assertEquals(3600L, DurationUtils.parseToSeconds("1h"));
        assertEquals(90061L, DurationUtils.parseToSeconds("1d 1h 1m 1s"));
        assertEquals(0L, DurationUtils.parseToSeconds("0"));
        assertEquals("1h 2m 3s", DurationUtils.formatSeconds(3723L));

        assertEquals("1.5K", NumberUtils.formatCompact(1500, "%number%K", "%number%M", "%number%B", "%number%T"));
        assertEquals("2.5M", NumberUtils.formatCompact(2_500_000, "%number%K", "%number%M", "%number%B", "%number%T"));
        assertEquals("1B", NumberUtils.formatCompact(1_000_000_000, "%number%K", "%number%M", "%number%B", "%number%T"));
        assertEquals("999", NumberUtils.formatCompact(999, "%number%K", "%number%M", "%number%B", "%number%T"));
    }

    @Test
    void colorUtilsHandlesHexAndLegacyCodes() {
        assertEquals("§aHello §cWorld", ColorUtils.toLegacy("&aHello &cWorld"));
        assertEquals("§x§f§f§0§0§a§aPink", ColorUtils.toLegacy("&#ff00aaPink"));
        assertEquals("Hello World", ColorUtils.stripColor("&#123456Hello &lWorld"));
        assertEquals("Team Alpha", ColorUtils.replacePlaceholders("Team %name%", "%name%", "Alpha"));
    }
}
