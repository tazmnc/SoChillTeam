package me.sochill.taz.model;

import me.sochill.taz.api.enums.CustomStatistics;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Player data record including stats, team membership pointer, and mailbox invites.
 */
public final class UserData {

    private final UUID uuid;
    private volatile String username;
    private volatile UUID teamUuid;
    private final EnumMap<CustomStatistics, Integer> stats = new EnumMap<>(CustomStatistics.class);
    private final Map<UUID, InviteEntry> teamInvites = new ConcurrentHashMap<>();
    private final Map<UUID, InviteEntry> allyInvites = new ConcurrentHashMap<>();

    public UserData(UUID uuid, String username) {
        this.uuid = uuid;
        this.username = username == null ? uuid.toString() : username;
        for (CustomStatistics stat : CustomStatistics.values()) {
            stats.put(stat, 0);
        }
    }

    public UUID getUuid() {
        return uuid;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        if (username != null && !username.isBlank()) {
            this.username = username;
        }
    }

    public UUID getTeamUuid() {
        return teamUuid;
    }

    public void setTeamUuid(UUID teamUuid) {
        this.teamUuid = teamUuid;
    }

    public synchronized int getStat(CustomStatistics stat) {
        return stats.getOrDefault(stat, 0);
    }

    public synchronized void setStat(CustomStatistics stat, int value) {
        stats.put(stat, Math.max(0, value));
    }

    public synchronized void addStat(CustomStatistics stat, int delta) {
        stats.put(stat, Math.max(0, stats.getOrDefault(stat, 0) + delta));
    }

    public synchronized Map<CustomStatistics, Integer> getStatsSnapshot() {
        return new EnumMap<>(stats);
    }

    public Map<UUID, InviteEntry> getTeamInvites() {
        return teamInvites;
    }

    public Map<UUID, InviteEntry> getAllyInvites() {
        return allyInvites;
    }

    public void pruneExpiredInvites(long lifetimeSeconds) {
        teamInvites.entrySet().removeIf(e -> e.getValue().isExpired(lifetimeSeconds));
        allyInvites.entrySet().removeIf(e -> e.getValue().isExpired(lifetimeSeconds));
    }
}
