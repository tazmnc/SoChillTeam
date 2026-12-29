package me.sochill.taz.model;

import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe Team domain model holding members, homes, allies, bank balance, settings, and shared enderchest.
 */
public final class Team {

    private final UUID teamUuid;
    private volatile UUID ownerUuid;
    private volatile String ownerName;
    private volatile String tag;
    private volatile String colorKey;
    private volatile double bankBalance;
    private volatile boolean friendlyFireEnabled;
    private volatile int maxHomes;
    private volatile long lastTagChangeMillis;
    private volatile String enderchestBase64 = "";
    private volatile Inventory enderchestInventory;
    private volatile double score;
    private volatile int rank;

    private final Map<UUID, TeamMember> members = new ConcurrentHashMap<>();
    private final Map<String, TeamHome> homes = new ConcurrentHashMap<>();
    private final Set<UUID> allies = ConcurrentHashMap.newKeySet();

    public Team(UUID teamUuid, UUID ownerUuid, String ownerName, String tag, boolean friendlyFireEnabled, int maxHomes) {
        this.teamUuid = teamUuid;
        this.ownerUuid = ownerUuid;
        this.ownerName = ownerName;
        this.tag = tag;
        this.colorKey = "white";
        this.friendlyFireEnabled = friendlyFireEnabled;
        this.maxHomes = Math.max(1, maxHomes);
    }

    public UUID getTeamUuid() {
        return teamUuid;
    }

    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    public void setOwnerUuid(UUID ownerUuid) {
        this.ownerUuid = ownerUuid;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public void setOwnerName(String ownerName) {
        this.ownerName = ownerName;
    }

    public boolean isOwner(UUID uuid) {
        return uuid != null && uuid.equals(ownerUuid);
    }

    public String getTag() {
        return tag;
    }

    public void setTag(String tag) {
        this.tag = tag;
    }

    public String getColorKey() {
        return colorKey;
    }

    public void setColorKey(String colorKey) {
        this.colorKey = (colorKey == null || colorKey.isBlank()) ? "white" : colorKey;
    }

    public synchronized double getBankBalance() {
        return bankBalance;
    }

    public synchronized void setBankBalance(double bankBalance) {
        this.bankBalance = Math.max(0.0, bankBalance);
    }

    public synchronized boolean deposit(double amount, double limit) {
        if (amount <= 0 || bankBalance + amount > limit) {
            return false;
        }
        bankBalance += amount;
        return true;
    }

    public synchronized boolean withdraw(double amount) {
        if (amount <= 0 || bankBalance < amount) {
            return false;
        }
        bankBalance -= amount;
        return true;
    }

    public boolean isFriendlyFireEnabled() {
        return friendlyFireEnabled;
    }

    public void setFriendlyFireEnabled(boolean friendlyFireEnabled) {
        this.friendlyFireEnabled = friendlyFireEnabled;
    }

    public int getMaxHomes() {
        return maxHomes;
    }

    public void setMaxHomes(int maxHomes) {
        this.maxHomes = Math.max(1, maxHomes);
    }

    public long getLastTagChangeMillis() {
        return lastTagChangeMillis;
    }

    public void setLastTagChangeMillis(long lastTagChangeMillis) {
        this.lastTagChangeMillis = lastTagChangeMillis;
    }

    public long getTagCooldownSecondsLeft(long cooldownSeconds) {
        if (cooldownSeconds <= 0 || lastTagChangeMillis <= 0) {
            return 0L;
        }
        long elapsedMs = System.currentTimeMillis() - lastTagChangeMillis;
        long remainMs = (cooldownSeconds * 1000L) - elapsedMs;
        return remainMs > 0 ? (long) Math.ceil(remainMs / 1000.0) : 0L;
    }

    public String getEnderchestBase64() {
        return enderchestBase64;
    }

    public void setEnderchestBase64(String enderchestBase64) {
        this.enderchestBase64 = enderchestBase64 == null ? "" : enderchestBase64;
    }

    public Inventory getEnderchestInventory() {
        return enderchestInventory;
    }

    public void setEnderchestInventory(Inventory enderchestInventory) {
        this.enderchestInventory = enderchestInventory;
    }

    public double getScore() {
        return score;
    }

    public void setScore(double score) {
        this.score = score;
    }

    public int getRank() {
        return rank;
    }

    public void setRank(int rank) {
        this.rank = rank;
    }

    public Map<UUID, TeamMember> getMembers() {
        return members;
    }

    public List<TeamMember> getNonOwnerMembersSorted() {
        List<TeamMember> list = new ArrayList<>();
        for (TeamMember member : members.values()) {
            if (!member.getUuid().equals(ownerUuid)) {
                list.add(member);
            }
        }
        list.sort(Comparator.<TeamMember>comparingInt(m -> m.getRole() != null ? m.getRole().getEffectivePriority() : 0)
                .reversed()
                .thenComparing(TeamMember::getUsername, String.CASE_INSENSITIVE_ORDER));
        return list;
    }

    public TeamMember getMember(UUID uuid) {
        return uuid == null ? null : members.get(uuid);
    }

    public boolean hasMember(UUID uuid) {
        return uuid != null && members.containsKey(uuid);
    }

    public Map<String, TeamHome> getHomes() {
        return homes;
    }

    public TeamHome getHome(String name) {
        return name == null ? null : homes.get(name.toLowerCase());
    }

    public void addHome(TeamHome home) {
        homes.put(home.name().toLowerCase(), home);
    }

    public TeamHome removeHome(String name) {
        return name == null ? null : homes.remove(name.toLowerCase());
    }

    public Set<UUID> getAllies() {
        return allies;
    }

    public boolean isAlliedWith(UUID otherTeamUuid) {
        return otherTeamUuid != null && allies.contains(otherTeamUuid);
    }
}
