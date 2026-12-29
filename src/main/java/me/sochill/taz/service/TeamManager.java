package me.sochill.taz.service;

import me.sochill.taz.api.enums.CustomStatistics;
import me.sochill.taz.api.enums.RolePermission;
import me.sochill.taz.api.event.PlayerJoinTeamEvent;
import me.sochill.taz.api.event.PlayerLeaveTeamEvent;
import me.sochill.taz.api.event.TeamCreateEvent;
import me.sochill.taz.api.event.TeamDisbandEvent;
import me.sochill.taz.config.LanguageConfig;
import me.sochill.taz.config.SettingsConfig;
import me.sochill.taz.config.SoundConfig;
import me.sochill.taz.gui.TeamEnderchestHolder;
import me.sochill.taz.hook.VaultHook;
import me.sochill.taz.model.InviteEntry;
import me.sochill.taz.model.Role;
import me.sochill.taz.model.Team;
import me.sochill.taz.model.TeamColor;
import me.sochill.taz.model.TeamHome;
import me.sochill.taz.model.TeamMember;
import me.sochill.taz.model.UserData;
import me.sochill.taz.scheduler.PlatformScheduler;
import me.sochill.taz.storage.StorageProvider;
import me.sochill.taz.util.ColorUtils;
import me.sochill.taz.util.DurationUtils;
import me.sochill.taz.util.InventorySerializer;
import me.sochill.taz.util.NumberUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.permissions.PermissionAttachmentInfo;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.regex.Pattern;

/**
 * Central domain service managing team lifecycle, invites, alliances, bank, homes,
 * roles, shared enderchests, chat toggles, and asynchronous SQL persistence.
 */
public final class TeamManager {

    private static final Pattern TAG_PATTERN = Pattern.compile("^[A-Za-z0-9_]+$");
    private static final Pattern HOME_NAME_PATTERN = Pattern.compile("^[A-Za-z0-9]+$");
    private static final DateTimeFormatter LOG_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    private final JavaPlugin plugin;
    private final PlatformScheduler scheduler;
    private final SettingsConfig settings;
    private final LanguageConfig language;
    private final SoundConfig sounds;
    private final VaultHook vault;
    private final StorageProvider storage;
    private final LeaderboardService leaderboard;

    private final Map<UUID, Team> teamsById = new ConcurrentHashMap<>();
    private final Map<String, UUID> teamIdByTagLower = new ConcurrentHashMap<>();
    private final Map<UUID, UserData> usersById = new ConcurrentHashMap<>();
    private final Map<UUID, Long> creationCooldowns = new ConcurrentHashMap<>();
    private final Set<UUID> teamChatToggled = ConcurrentHashMap.newKeySet();
    private final Set<UUID> allyChatToggled = ConcurrentHashMap.newKeySet();
    private final Set<UUID> spyToggled = ConcurrentHashMap.newKeySet();

    private volatile String enderchestTitle = "&b» &7Team Enderchest";
    private volatile int enderchestRows = 4;

    public TeamManager(JavaPlugin plugin,
                       PlatformScheduler scheduler,
                       SettingsConfig settings,
                       LanguageConfig language,
                       SoundConfig sounds,
                       VaultHook vault,
                       StorageProvider storage,
                       LeaderboardService leaderboard) {
        this.plugin = plugin;
        this.scheduler = scheduler;
        this.settings = settings;
        this.language = language;
        this.sounds = sounds;
        this.vault = vault;
        this.storage = storage;
        this.leaderboard = leaderboard;
    }

    public void setEnderchestConfig(String title, int rows) {
        this.enderchestTitle = (title == null || title.isBlank()) ? "&b» &7Team Enderchest" : title;
        this.enderchestRows = Math.max(1, Math.min(6, rows));
    }

    public void loadAllFromStorage() throws Exception {
        teamsById.clear();
        teamIdByTagLower.clear();
        usersById.clear();

        Map<UUID, UserData> loadedUsers = storage.loadAllUsers();
        usersById.putAll(loadedUsers);

        Map<UUID, Team> loadedTeams = storage.loadAllTeams();
        for (Team team : loadedTeams.values()) {
            teamsById.put(team.getTeamUuid(), team);
            teamIdByTagLower.put(team.getTag().toLowerCase(Locale.ROOT), team.getTeamUuid());
        }
        refreshLeaderboard();
    }

    public void saveAllSync() {
        for (Team team : teamsById.values()) {
            try {
                Inventory ec = team.getEnderchestInventory();
                if (ec != null) {
                    team.setEnderchestBase64(InventorySerializer.serialize(ec));
                }
                storage.saveTeam(team);
            } catch (Exception ex) {
                plugin.getLogger().log(Level.WARNING, "Failed saving team " + team.getTag(), ex);
            }
        }
        for (UserData user : usersById.values()) {
            try {
                storage.saveUser(user);
            } catch (Exception ex) {
                plugin.getLogger().log(Level.WARNING, "Failed saving user " + user.getUsername(), ex);
            }
        }
    }

    public void refreshLeaderboard() {
        leaderboard.refresh(
                teamsById.values(),
                usersById,
                settings.getKillFactor(),
                settings.getDeathFactor(),
                settings.getMoneyFactor()
        );
    }

    public Collection<Team> getAllTeams() {
        return Collections.unmodifiableCollection(teamsById.values());
    }

    public Map<UUID, UserData> getAllUsers() {
        return Collections.unmodifiableMap(usersById);
    }

    public Optional<Team> getTeam(UUID teamUuid) {
        return teamUuid == null ? Optional.empty() : Optional.ofNullable(teamsById.get(teamUuid));
    }

    public Optional<Team> getTeamByPlayer(UUID playerUuid) {
        UserData user = usersById.get(playerUuid);
        if (user == null || user.getTeamUuid() == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(teamsById.get(user.getTeamUuid()));
    }

    public Optional<Team> getTeamByPlayer(Player player) {
        return player == null ? Optional.empty() : getTeamByPlayer(player.getUniqueId());
    }

    public Optional<Team> getTeamByTag(String tag) {
        if (tag == null || tag.isBlank()) {
            return Optional.empty();
        }
        UUID id = teamIdByTagLower.get(tag.trim().toLowerCase(Locale.ROOT));
        return id == null ? Optional.empty() : Optional.ofNullable(teamsById.get(id));
    }

    public boolean hasTeam(Player player) {
        return getTeamByPlayer(player).isPresent();
    }

    public UserData getOrCreateUser(UUID uuid, String username) {
        UserData data = usersById.computeIfAbsent(uuid, id -> new UserData(id, username));
        if (username != null && !username.isBlank()) {
            data.setUsername(username);
        }
        return data;
    }

    public UserData getOrCreateUser(Player player) {
        return getOrCreateUser(player.getUniqueId(), player.getName());
    }

    public Optional<UserData> getUser(UUID uuid) {
        return uuid == null ? Optional.empty() : Optional.ofNullable(usersById.get(uuid));
    }

    public int getTotalKills(Team team) {
        int sum = 0;
        for (UUID memberId : team.getMembers().keySet()) {
            UserData u = usersById.get(memberId);
            if (u != null) {
                sum += u.getStat(CustomStatistics.KILLS);
            }
        }
        return sum;
    }

    public int getTotalDeaths(Team team) {
        int sum = 0;
        for (UUID memberId : team.getMembers().keySet()) {
            UserData u = usersById.get(memberId);
            if (u != null) {
                sum += u.getStat(CustomStatistics.DEATHS);
            }
        }
        return sum;
    }

    public TeamColor getTeamColor(Team team) {
        return settings.getColor(team != null ? team.getColorKey() : "white");
    }

    public int getMaxMembers(Player ownerOrViewer) {
        return resolveNumericPermission(ownerOrViewer, "members", settings.getDefaultMaxMembers());
    }

    public int getMaxHomes(Player player) {
        return resolveNumericPermission(player, "homes", settings.getDefaultMaxHomes());
    }

    public int getMaxAllies(Player player) {
        return resolveNumericPermission(player, "allies", settings.getDefaultMaxAllies());
    }

    private int resolveNumericPermission(Player player, String type, int defaultValue) {
        if (player == null) {
            return defaultValue;
        }
        int best = defaultValue;
        String p1 = "sochillteam." + type + ".";
        String p2 = "zelteams." + type + ".";
        for (PermissionAttachmentInfo info : player.getEffectivePermissions()) {
            if (!info.getValue()) continue;
            String perm = info.getPermission().toLowerCase(Locale.ROOT);
            String numPart = null;
            if (perm.startsWith(p1)) {
                numPart = perm.substring(p1.length());
            } else if (perm.startsWith(p2)) {
                numPart = perm.substring(p2.length());
            }
            if (numPart != null) {
                try {
                    int val = Integer.parseInt(numPart);
                    if (val > best) {
                        best = val;
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return best;
    }

    public boolean isTagIllegal(String tag) {
        String lower = tag.toLowerCase(Locale.ROOT);
        for (String banned : settings.getBannedKeywords()) {
            if (lower.contains(banned)) {
                return true;
            }
        }
        return false;
    }

    public boolean validateTag(Player player, String tag, String currentTag) {
        if (tag == null || tag.isBlank() || !TAG_PATTERN.matcher(tag).matches()) {
            language.send(player, "error-invalid-characters");
            sounds.play(player, "error");
            return false;
        }
        if (tag.length() > settings.getTeamTagMaxLength()) {
            language.send(player, "error-too-long");
            sounds.play(player, "error");
            return false;
        }
        if (isTagIllegal(tag)) {
            language.send(player, "error-tag-is-illegal");
            sounds.play(player, "error");
            return false;
        }
        if (currentTag == null || !currentTag.equalsIgnoreCase(tag)) {
            if (teamIdByTagLower.containsKey(tag.toLowerCase(Locale.ROOT))) {
                language.send(player, "error-tag-already-exists");
                sounds.play(player, "error");
                return false;
            }
        }
        return true;
    }

    public boolean canStartTeamCreation(Player player) {
        if (hasTeam(player)) {
            language.send(player, "error-already-team");
            sounds.play(player, "error");
            return false;
        }
        long cdSeconds = settings.getTeamCreationCooldown();
        if (cdSeconds > 0) {
            Long until = creationCooldowns.get(player.getUniqueId());
            if (until != null && System.currentTimeMillis() < until) {
                long left = (long) Math.ceil((until - System.currentTimeMillis()) / 1000.0);
                language.send(player, "error-team-create-cooldown", "%time%", String.valueOf(left));
                sounds.play(player, "error");
                return false;
            }
        }
        if (settings.isTeamCreationRequiresPayment() && !settings.isDisableEconomy() && vault.isAvailable()) {
            if (!vault.has(player, settings.getTeamCreationPaymentAmount())) {
                language.send(player, "error-not-enough-money");
                sounds.play(player, "error");
                return false;
            }
        }
        return true;
    }

    public boolean createTeam(Player player, String tag) {
        if (!canStartTeamCreation(player) || !validateTag(player, tag, null)) {
            return false;
        }
        if (settings.isTeamCreationRequiresPayment() && !settings.isDisableEconomy() && vault.isAvailable()) {
            if (!vault.withdraw(player, settings.getTeamCreationPaymentAmount())) {
                language.send(player, "error-not-enough-money");
                sounds.play(player, "error");
                return false;
            }
        }

        UUID teamUuid = UUID.randomUUID();
        int maxHomes = getMaxHomes(player);
        Team team = new Team(teamUuid, player.getUniqueId(), player.getName(), tag, settings.isDefaultFriendlyFire(), maxHomes);
        TeamMember ownerMember = new TeamMember(player.getUniqueId(), player.getName(), settings.getLeaderRole());
        team.getMembers().put(player.getUniqueId(), ownerMember);

        TeamCreateEvent event = new TeamCreateEvent(player, team);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            if (settings.isTeamCreationRequiresPayment() && !settings.isDisableEconomy() && vault.isAvailable()) {
                vault.deposit(player, settings.getTeamCreationPaymentAmount());
            }
            return false;
        }

        UserData user = getOrCreateUser(player);
        user.setTeamUuid(teamUuid);
        teamsById.put(teamUuid, team);
        teamIdByTagLower.put(tag.toLowerCase(Locale.ROOT), teamUuid);

        saveTeamAsync(team);
        saveUserAsync(user);
        scheduler.runAsync(this::refreshLeaderboard);

        language.send(player, "info-create-team");
        sounds.play(player, "create-team");
        return true;
    }

    public void leaveOrDisband(Player player) {
        Optional<Team> opt = getTeamByPlayer(player);
        if (opt.isEmpty()) {
            language.send(player, "error-no-team");
            sounds.play(player, "error");
            return;
        }
        Team team = opt.get();
        if (team.isOwner(player.getUniqueId())) {
            Inventory ec = getOrCreateEnderchest(team);
            if (InventorySerializer.hasItems(ec)) {
                language.send(player, "error-cant-disband");
                sounds.play(player, "error");
                return;
            }
            disbandTeam(team, player, false);
        } else {
            PlayerLeaveTeamEvent event = new PlayerLeaveTeamEvent(player.getUniqueId(), player.getName(), team);
            Bukkit.getPluginManager().callEvent(event);
            if (event.isCancelled()) {
                return;
            }
            team.getMembers().remove(player.getUniqueId());
            UserData user = getOrCreateUser(player);
            user.setTeamUuid(null);
            teamChatToggled.remove(player.getUniqueId());
            allyChatToggled.remove(player.getUniqueId());
            saveTeamAsync(team);
            saveUserAsync(user);
            language.send(player, "info-left-team");
            sounds.play(player, "left-team");
        }
    }

    public String disbandTeam(Team team, Player actor, boolean adminForce) {
        if (team == null) {
            return null;
        }
        if (!adminForce) {
            TeamDisbandEvent event = new TeamDisbandEvent(team);
            Bukkit.getPluginManager().callEvent(event);
            if (event.isCancelled()) {
                return null;
            }
        }

        String logFileName = null;
        if (adminForce) {
            logFileName = writeAdminDeleteLog(actor, team);
        }

        if (settings.isReturnBalanceOnDisband() && !settings.isDisableEconomy() && vault.isAvailable() && team.getBankBalance() > 0) {
            OfflinePlayer owner = Bukkit.getOfflinePlayer(team.getOwnerUuid());
            vault.deposit(owner, team.getBankBalance());
            team.setBankBalance(0.0);
        }

        // Remove reciprocal alliances
        for (UUID allyId : Set.copyOf(team.getAllies())) {
            Team ally = teamsById.get(allyId);
            if (ally != null) {
                ally.getAllies().remove(team.getTeamUuid());
                saveTeamAsync(ally);
            }
        }
        team.getAllies().clear();

        // Notify and clear members
        for (UUID memberUuid : Set.copyOf(team.getMembers().keySet())) {
            UserData u = usersById.get(memberUuid);
            if (u != null) {
                u.setTeamUuid(null);
                saveUserAsync(u);
            }
            teamChatToggled.remove(memberUuid);
            allyChatToggled.remove(memberUuid);
            Player online = Bukkit.getPlayer(memberUuid);
            if (online != null) {
                scheduler.runEntity(online, () -> {
                    language.send(online, "info-team-disbanded");
                    sounds.play(online, "team-disbanded");
                });
            }
        }

        teamsById.remove(team.getTeamUuid());
        teamIdByTagLower.remove(team.getTag().toLowerCase(Locale.ROOT));
        if (settings.getTeamCreationCooldown() > 0) {
            creationCooldowns.put(team.getOwnerUuid(), System.currentTimeMillis() + settings.getTeamCreationCooldown() * 1000L);
        }

        UUID teamId = team.getTeamUuid();
        scheduler.runAsync(() -> {
            try {
                storage.deleteTeam(teamId);
            } catch (Exception ex) {
                plugin.getLogger().log(Level.WARNING, "Failed deleting team from DB: " + teamId, ex);
            }
            refreshLeaderboard();
        });
        return logFileName;
    }

    private String writeAdminDeleteLog(Player actor, Team team) {
        try {
            File dir = new File(plugin.getDataFolder(), "adminLogs");
            if (!dir.exists()) {
                dir.mkdirs();
            }
            String fileName = team.getTag() + "_" + LocalDateTime.now().format(LOG_DATE) + ".txt";
            File logFile = new File(dir, fileName);
            StringBuilder sb = new StringBuilder();
            sb.append("Team Disbanded by Admin: ").append(actor != null ? actor.getName() : "CONSOLE").append('\n');
            sb.append("Tag: ").append(team.getTag()).append('\n');
            sb.append("UUID: ").append(team.getTeamUuid()).append('\n');
            sb.append("Owner: ").append(team.getOwnerName()).append(" (").append(team.getOwnerUuid()).append(")\n");
            sb.append("Bank Balance: ").append(NumberUtils.formatPlain(team.getBankBalance())).append('\n');
            sb.append("Members (").append(team.getMembers().size()).append("):\n");
            for (TeamMember m : team.getMembers().values()) {
                sb.append(" - ").append(m.getUsername()).append(" [").append(m.getRole()).append("]\n");
            }
            Files.writeString(logFile.toPath(), sb.toString(), StandardCharsets.UTF_8);
            return fileName;
        } catch (IOException ex) {
            plugin.getLogger().log(Level.WARNING, "Failed writing admin delete log", ex);
            return "error.txt";
        }
    }

    public boolean invitePlayer(Player inviter, String targetName) {
        Optional<Team> opt = getTeamByPlayer(inviter);
        if (opt.isEmpty()) {
            language.send(inviter, "error-no-team");
            sounds.play(inviter, "error");
            return false;
        }
        Team team = opt.get();
        TeamMember actor = team.getMember(inviter.getUniqueId());
        if (actor == null || !actor.hasPermission(RolePermission.MANAGE_MEMBERS)) {
            language.send(inviter, "error-not-allowed");
            sounds.play(inviter, "error");
            return false;
        }
        int maxMembers = getMaxMembers(Bukkit.getPlayer(team.getOwnerUuid()) != null ? Bukkit.getPlayer(team.getOwnerUuid()) : inviter);
        if (team.getMembers().size() >= maxMembers) {
            language.send(inviter, "error-member-limit");
            sounds.play(inviter, "error");
            return false;
        }
        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null) {
            language.send(inviter, "error-invalid-player");
            sounds.play(inviter, "error");
            return false;
        }
        if (target.getUniqueId().equals(inviter.getUniqueId())) {
            language.send(inviter, "error-no-self-invite");
            sounds.play(inviter, "error");
            return false;
        }
        if (team.hasMember(target.getUniqueId())) {
            language.send(inviter, "error-already-in-your-team");
            sounds.play(inviter, "error");
            return false;
        }
        if (hasTeam(target)) {
            language.send(inviter, "error-already-team");
            sounds.play(inviter, "error");
            return false;
        }

        UserData targetUser = getOrCreateUser(target);
        targetUser.pruneExpiredInvites(settings.getInviteLifetimeSeconds());
        if (targetUser.getTeamInvites().containsKey(team.getTeamUuid())) {
            language.send(inviter, "error-already-sent");
            sounds.play(inviter, "error");
            return false;
        }
        targetUser.getTeamInvites().put(team.getTeamUuid(), new InviteEntry(
                inviter.getUniqueId(), inviter.getName(), team.getTeamUuid(), team.getTag(), System.currentTimeMillis(), false
        ));
        language.send(inviter, "info-invite-sent", "%player%", target.getName());
        sounds.play(inviter, "invite-sent");
        scheduler.runEntity(target, () -> {
            language.send(target, "info-invite-received", "%player%", inviter.getName());
            sounds.play(target, "invite-received");
        });
        return true;
    }

    public boolean acceptTeamInvite(Player player, InviteEntry invite) {
        if (invite == null) {
            language.send(player, "error-no-such-invite");
            sounds.play(player, "error");
            return false;
        }
        UserData user = getOrCreateUser(player);
        user.getTeamInvites().remove(invite.senderTeamUuid());
        if (invite.isExpired(settings.getInviteLifetimeSeconds())) {
            language.send(player, "error-no-such-invite");
            sounds.play(player, "error");
            return false;
        }
        if (hasTeam(player)) {
            language.send(player, "error-already-team");
            sounds.play(player, "error");
            return false;
        }
        Team team = teamsById.get(invite.senderTeamUuid());
        if (team == null) {
            language.send(player, "error-team-not-found");
            sounds.play(player, "error");
            return false;
        }
        Player ownerOnline = Bukkit.getPlayer(team.getOwnerUuid());
        int maxMembers = ownerOnline != null ? getMaxMembers(ownerOnline) : settings.getDefaultMaxMembers();
        if (team.getMembers().size() >= maxMembers) {
            language.send(player, "error-member-limit");
            sounds.play(player, "error");
            return false;
        }

        PlayerJoinTeamEvent event = new PlayerJoinTeamEvent(player, team);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return false;
        }

        team.getMembers().put(player.getUniqueId(), new TeamMember(player.getUniqueId(), player.getName(), settings.getDefaultMemberRole()));
        user.setTeamUuid(team.getTeamUuid());
        saveTeamAsync(team);
        saveUserAsync(user);

        language.send(player, "info-accept-invite", "%player%", invite.senderName());
        sounds.play(player, "invite-accepted");
        Player sender = Bukkit.getPlayer(invite.senderUuid());
        if (sender != null) {
            scheduler.runEntity(sender, () -> {
                language.send(sender, "info-invite-accepted", "%player%", player.getName());
                sounds.play(sender, "invite-accepted");
            });
        }
        return true;
    }

    public void denyTeamInvite(Player player, InviteEntry invite) {
        if (invite == null) {
            language.send(player, "error-no-such-invite");
            sounds.play(player, "error");
            return;
        }
        getOrCreateUser(player).getTeamInvites().remove(invite.senderTeamUuid());
        language.send(player, "info-refuse-invite", "%player%", invite.senderName());
        sounds.play(player, "invite-refused");
        Player sender = Bukkit.getPlayer(invite.senderUuid());
        if (sender != null) {
            scheduler.runEntity(sender, () -> {
                language.send(sender, "info-invite-refused", "%player%", player.getName());
                sounds.play(sender, "invite-refused");
            });
        }
    }

    public boolean sendAllyInvite(Player inviter, String targetPlayerName) {
        if (!settings.isEnableAlly()) {
            language.send(inviter, "error-feature-disabled");
            sounds.play(inviter, "error");
            return false;
        }
        Optional<Team> opt = getTeamByPlayer(inviter);
        if (opt.isEmpty()) {
            language.send(inviter, "error-no-team");
            sounds.play(inviter, "error");
            return false;
        }
        Team team = opt.get();
        TeamMember actor = team.getMember(inviter.getUniqueId());
        if (actor == null || !actor.hasPermission(RolePermission.MANAGE_ALLIANCE)) {
            language.send(inviter, "error-not-allowed");
            sounds.play(inviter, "error");
            return false;
        }
        int maxAllies = getMaxAllies(inviter);
        if (team.getAllies().size() >= maxAllies) {
            language.send(inviter, "info-max-ally", "%limit%", String.valueOf(maxAllies));
            sounds.play(inviter, "error");
            return false;
        }
        Player target = Bukkit.getPlayerExact(targetPlayerName);
        if (target == null) {
            language.send(inviter, "error-invalid-player");
            sounds.play(inviter, "error");
            return false;
        }
        Optional<Team> targetTeamOpt = getTeamByPlayer(target);
        if (targetTeamOpt.isEmpty()) {
            language.send(inviter, "error-target-no-team");
            sounds.play(inviter, "error");
            return false;
        }
        Team targetTeam = targetTeamOpt.get();
        if (targetTeam.getTeamUuid().equals(team.getTeamUuid())) {
            language.send(inviter, "info-in-your-team");
            sounds.play(inviter, "error");
            return false;
        }
        if (team.isAlliedWith(targetTeam.getTeamUuid())) {
            language.send(inviter, "error-already-ally");
            sounds.play(inviter, "error");
            return false;
        }

        UserData targetUser = getOrCreateUser(target);
        targetUser.pruneExpiredInvites(settings.getInviteLifetimeSeconds());
        if (targetUser.getAllyInvites().containsKey(team.getTeamUuid())) {
            language.send(inviter, "error-already-sent");
            sounds.play(inviter, "error");
            return false;
        }
        targetUser.getAllyInvites().put(team.getTeamUuid(), new InviteEntry(
                inviter.getUniqueId(), inviter.getName(), team.getTeamUuid(), team.getTag(), System.currentTimeMillis(), true
        ));
        language.send(inviter, "info-ally-invite-sent", "%player%", target.getName());
        sounds.play(inviter, "invite-sent");
        scheduler.runEntity(target, () -> {
            language.send(target, "info-ally-invite-received", "%player%", inviter.getName());
            sounds.play(target, "invite-received");
        });
        return true;
    }

    public boolean acceptAllyInvite(Player player, InviteEntry invite) {
        if (!settings.isEnableAlly()) {
            language.send(player, "error-feature-disabled");
            sounds.play(player, "error");
            return false;
        }
        if (invite == null) {
            language.send(player, "error-no-such-invite");
            sounds.play(player, "error");
            return false;
        }
        getOrCreateUser(player).getAllyInvites().remove(invite.senderTeamUuid());
        if (invite.isExpired(settings.getInviteLifetimeSeconds())) {
            language.send(player, "error-no-such-invite");
            sounds.play(player, "error");
            return false;
        }
        Optional<Team> myOpt = getTeamByPlayer(player);
        if (myOpt.isEmpty()) {
            language.send(player, "error-no-team");
            sounds.play(player, "error");
            return false;
        }
        Team myTeam = myOpt.get();
        TeamMember actor = myTeam.getMember(player.getUniqueId());
        if (actor == null || !actor.hasPermission(RolePermission.MANAGE_ALLIANCE)) {
            language.send(player, "error-not-allowed");
            sounds.play(player, "error");
            return false;
        }
        Team otherTeam = teamsById.get(invite.senderTeamUuid());
        if (otherTeam == null) {
            language.send(player, "error-team-not-found");
            sounds.play(player, "error");
            return false;
        }
        if (myTeam.isAlliedWith(otherTeam.getTeamUuid())) {
            language.send(player, "error-already-ally");
            sounds.play(player, "error");
            return false;
        }
        int maxAllies = getMaxAllies(player);
        if (myTeam.getAllies().size() >= maxAllies) {
            language.send(player, "info-max-ally", "%limit%", String.valueOf(maxAllies));
            sounds.play(player, "error");
            return false;
        }

        myTeam.getAllies().add(otherTeam.getTeamUuid());
        otherTeam.getAllies().add(myTeam.getTeamUuid());
        saveTeamAsync(myTeam);
        saveTeamAsync(otherTeam);

        language.send(player, "info-ally-accept-invite", "%player%", invite.senderName());
        sounds.play(player, "invite-accepted");
        Player sender = Bukkit.getPlayer(invite.senderUuid());
        if (sender != null) {
            scheduler.runEntity(sender, () -> {
                language.send(sender, "info-ally-invite-accepted", "%player%", player.getName());
                sounds.play(sender, "invite-accepted");
            });
        }
        return true;
    }

    public void denyAllyInvite(Player player, InviteEntry invite) {
        if (invite == null) {
            language.send(player, "error-no-such-invite");
            sounds.play(player, "error");
            return;
        }
        getOrCreateUser(player).getAllyInvites().remove(invite.senderTeamUuid());
        language.send(player, "info-ally-refuse-invite", "%player%", invite.senderName());
        sounds.play(player, "invite-refused");
        Player sender = Bukkit.getPlayer(invite.senderUuid());
        if (sender != null) {
            scheduler.runEntity(sender, () -> {
                language.send(sender, "info-ally-invite-refused", "%player%", player.getName());
                sounds.play(sender, "invite-refused");
            });
        }
    }

    public boolean removeAlly(Player actor, Team myTeam, Team allyTeam) {
        return removeAlly(actor, myTeam, allyTeam, false);
    }

    public boolean removeAlly(Player actor, Team myTeam, Team allyTeam, boolean adminBypass) {
        if (myTeam == null || allyTeam == null) {
            return false;
        }
        if (actor != null && !adminBypass) {
            TeamMember member = myTeam.getMember(actor.getUniqueId());
            if (member == null || !member.hasPermission(RolePermission.MANAGE_ALLIANCE)) {
                language.send(actor, "error-not-allowed");
                sounds.play(actor, "error");
                return false;
            }
        }
        if (!myTeam.isAlliedWith(allyTeam.getTeamUuid())) {
            if (actor != null) {
                language.send(actor, "error-teams-not-allied");
                sounds.play(actor, "error");
            }
            return false;
        }
        myTeam.getAllies().remove(allyTeam.getTeamUuid());
        allyTeam.getAllies().remove(myTeam.getTeamUuid());
        saveTeamAsync(myTeam);
        saveTeamAsync(allyTeam);
        if (actor != null) {
            language.send(actor, "info-you-ally-removed", "%team%", allyTeam.getTag());
            sounds.play(actor, "untoggled");
        }
        notifyTeam(allyTeam, "info-got-ally-removed", "%team%", myTeam.getTag());
        return true;
    }

    public boolean promoteMember(Player actor, Team team, TeamMember target) {
        return promoteMember(actor, team, target, false);
    }

    public boolean promoteMember(Player actor, Team team, TeamMember target, boolean adminBypass) {
        if (!adminBypass) {
            TeamMember actorMember = team.getMember(actor.getUniqueId());
            if (target.getUuid().equals(actor.getUniqueId())) {
                language.send(actor, "error-no-self-promoting");
                sounds.play(actor, "error");
                return false;
            }
            if (actorMember == null || !actorMember.canPromote(target, settings.getAscendingRoles())) {
                language.send(actor, "error-cant-promote");
                sounds.play(actor, "error");
                return false;
            }
        } else if (target.getRole() != null && target.getRole().isLeader()) {
            language.send(actor, "error-cant-promote");
            sounds.play(actor, "error");
            return false;
        }
        Role next = TeamMember.getNextPromotionRole(target.getRole(), settings.getAscendingRoles());
        if (next == null) {
            language.send(actor, "error-cant-promote");
            sounds.play(actor, "error");
            return false;
        }
        target.setRole(next);
        saveTeamAsync(team);
        language.send(actor, "info-you-promoted", "%target%", target.getUsername(), "%role%", next.getName());
        sounds.play(actor, "promoting");
        Player online = Bukkit.getPlayer(target.getUuid());
        if (online != null) {
            scheduler.runEntity(online, () -> {
                language.send(online, "info-promoted", "%role%", next.getName());
                sounds.play(online, "promoted");
            });
        }
        return true;
    }

    public boolean demoteMember(Player actor, Team team, TeamMember target) {
        return demoteMember(actor, team, target, false);
    }

    public boolean demoteMember(Player actor, Team team, TeamMember target, boolean adminBypass) {
        if (!adminBypass) {
            TeamMember actorMember = team.getMember(actor.getUniqueId());
            if (target.getUuid().equals(actor.getUniqueId())) {
                language.send(actor, "error-no-self-demoting");
                sounds.play(actor, "error");
                return false;
            }
            if (actorMember == null || !actorMember.canDemote(target, settings.getAscendingRoles())) {
                language.send(actor, "error-cant-demote");
                sounds.play(actor, "error");
                return false;
            }
        } else if (target.getRole() != null && target.getRole().isLeader()) {
            language.send(actor, "error-cant-demote");
            sounds.play(actor, "error");
            return false;
        }
        Role prev = TeamMember.getNextDemotionRole(target.getRole(), settings.getAscendingRoles());
        if (prev == null) {
            language.send(actor, "error-cant-demote");
            sounds.play(actor, "error");
            return false;
        }
        target.setRole(prev);
        saveTeamAsync(team);
        language.send(actor, "info-you-demoted", "%target%", target.getUsername(), "%role%", prev.getName());
        sounds.play(actor, "demoting");
        Player online = Bukkit.getPlayer(target.getUuid());
        if (online != null) {
            scheduler.runEntity(online, () -> {
                language.send(online, "info-demoted", "%role%", prev.getName());
                sounds.play(online, "demoted");
            });
        }
        return true;
    }

    public boolean kickMember(Player actor, Team team, TeamMember target) {
        return kickMember(actor, team, target, false);
    }

    public boolean kickMember(Player actor, Team team, TeamMember target, boolean adminBypass) {
        if (!adminBypass) {
            TeamMember actorMember = team.getMember(actor.getUniqueId());
            if (target.getUuid().equals(actor.getUniqueId())) {
                language.send(actor, "error-no-self-kicking");
                sounds.play(actor, "error");
                return false;
            }
            if (actorMember == null || !actorMember.canKick(target)) {
                language.send(actor, "error-cant-kick");
                sounds.play(actor, "error");
                return false;
            }
        } else if (target.getRole() != null && target.getRole().isLeader()) {
            language.send(actor, "error-cant-kick");
            sounds.play(actor, "error");
            return false;
        }
        PlayerLeaveTeamEvent event = new PlayerLeaveTeamEvent(target.getUuid(), target.getUsername(), team);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return false;
        }
        team.getMembers().remove(target.getUuid());
        UserData targetUser = getOrCreateUser(target.getUuid(), target.getUsername());
        targetUser.setTeamUuid(null);
        teamChatToggled.remove(target.getUuid());
        allyChatToggled.remove(target.getUuid());
        saveTeamAsync(team);
        saveUserAsync(targetUser);

        language.send(actor, "info-kicked-him", "%player%", target.getUsername());
        sounds.play(actor, "left-team");
        Player online = Bukkit.getPlayer(target.getUuid());
        if (online != null) {
            scheduler.runEntity(online, () -> {
                language.send(online, "info-got-kicked");
                sounds.play(online, "left-team");
            });
        }
        return true;
    }

    public boolean setHome(Player player, Team team, String name, Location loc) {
        return setHome(player, team, name, loc, false);
    }

    public boolean setHome(Player player, Team team, String name, Location loc, boolean adminBypass) {
        if (!settings.isEnableHome()) {
            language.send(player, "error-feature-disabled");
            sounds.play(player, "error");
            return false;
        }
        if (!adminBypass) {
            TeamMember member = team.getMember(player.getUniqueId());
            if (member == null || !member.hasPermission(RolePermission.SET_HOME)) {
                language.send(player, "error-not-allowed");
                sounds.play(player, "error");
                return false;
            }
            if (team.getMembers().size() < settings.getHomeMinMembers()) {
                language.send(player, "error-not-enough-members", "%min%", String.valueOf(settings.getHomeMinMembers()));
                sounds.play(player, "error");
                return false;
            }
        }
        if (name == null || name.isBlank() || name.length() > 16 || !HOME_NAME_PATTERN.matcher(name).matches()) {
            language.send(player, "error-home-name-invalid", "%max%", "16");
            sounds.play(player, "error");
            return false;
        }
        if (!adminBypass && settings.isHomeMaxYEnabled() && loc.getY() > settings.getHomeMaxYLevel()) {
            language.send(player, "error-home-too-high");
            sounds.play(player, "error");
            return false;
        }
        Player ownerOnline = Bukkit.getPlayer(team.getOwnerUuid());
        int maxHomes = Math.max(team.getMaxHomes(), getMaxHomes(ownerOnline != null ? ownerOnline : player));
        if (!adminBypass && team.getHome(name) == null && team.getHomes().size() >= maxHomes) {
            language.send(player, "error-home-limit", "%max%", String.valueOf(maxHomes));
            sounds.play(player, "error");
            return false;
        }
        team.addHome(TeamHome.fromLocation(name, loc));
        saveTeamAsync(team);
        language.send(player, "info-set-home", "%home%", name);
        sounds.play(player, "home-set");
        return true;
    }

    public boolean deleteHome(Player player, Team team, String name) {
        return deleteHome(player, team, name, false);
    }

    public boolean deleteHome(Player player, Team team, String name, boolean adminBypass) {
        if (!adminBypass) {
            TeamMember member = team.getMember(player.getUniqueId());
            if (member == null || !member.hasPermission(RolePermission.SET_HOME)) {
                language.send(player, "error-not-allowed");
                sounds.play(player, "error");
                return false;
            }
        }
        if (team.removeHome(name) == null) {
            language.send(player, "error-home-not-found", "%home%", name);
            sounds.play(player, "error");
            return false;
        }
        saveTeamAsync(team);
        language.send(player, "info-home-deleted", "%home%", name);
        sounds.play(player, "untoggled");
        return true;
    }

    public boolean canStartTagChange(Player player, Team team, boolean adminBypass) {
        if (adminBypass) {
            return true;
        }
        if (!team.isOwner(player.getUniqueId())) {
            language.send(player, "error-not-owner");
            sounds.play(player, "error");
            return false;
        }
        long cdLeft = team.getTagCooldownSecondsLeft(settings.getTagChangeCooldownSeconds());
        if (cdLeft > 0) {
            language.send(player, "error-tag-change-cooldown", "%time%", DurationUtils.formatSeconds(cdLeft));
            sounds.play(player, "error");
            return false;
        }
        if (settings.isTagChangeRequiresPayment() && !settings.isDisableEconomy() && vault.isAvailable()) {
            if (!vault.has(player, settings.getTagChangePaymentAmount())) {
                language.send(player, "error-not-enough-money");
                sounds.play(player, "error");
                return false;
            }
        }
        return true;
    }

    public boolean changeTag(Player player, Team team, String newTag) {
        return changeTag(player, team, newTag, false);
    }

    public boolean changeTag(Player player, Team team, String newTag, boolean adminBypass) {
        if (!canStartTagChange(player, team, adminBypass)) {
            return false;
        }
        if (!validateTag(player, newTag, team.getTag())) {
            return false;
        }
        if (!adminBypass && settings.isTagChangeRequiresPayment() && !settings.isDisableEconomy() && vault.isAvailable()) {
            if (!vault.withdraw(player, settings.getTagChangePaymentAmount())) {
                language.send(player, "error-not-enough-money");
                sounds.play(player, "error");
                return false;
            }
        }
        teamIdByTagLower.remove(team.getTag().toLowerCase(Locale.ROOT));
        team.setTag(newTag);
        if (!adminBypass) {
            team.setLastTagChangeMillis(System.currentTimeMillis());
        }
        teamIdByTagLower.put(newTag.toLowerCase(Locale.ROOT), team.getTeamUuid());
        saveTeamAsync(team);
        language.send(player, "info-team-tag-changed", "%tag%", newTag);
        sounds.play(player, "team-name-changed");
        return true;
    }

    public boolean changeColor(Player player, Team team, TeamColor color) {
        return changeColor(player, team, color, false);
    }

    public boolean changeColor(Player player, Team team, TeamColor color, boolean adminBypass) {
        if (!adminBypass && !team.isOwner(player.getUniqueId()) && !player.hasPermission("sochillteam.admin")) {
            language.send(player, "error-not-owner");
            sounds.play(player, "error");
            return false;
        }
        if (!adminBypass && color.requiresPermission() && !player.hasPermission(color.permission())) {
            language.send(player, "error-color-no-permission");
            sounds.play(player, "error");
            return false;
        }
        team.setColorKey(color.key());
        saveTeamAsync(team);
        language.send(player, "info-team-color-changed", "%color%", color.color(), "%name%", color.name());
        sounds.play(player, "toggled");
        return true;
    }

    public boolean toggleFriendlyFire(Player player, Team team) {
        return toggleFriendlyFire(player, team, false);
    }

    public boolean toggleFriendlyFire(Player player, Team team, boolean adminBypass) {
        if (!adminBypass) {
            TeamMember member = team.getMember(player.getUniqueId());
            if (member == null || !member.hasPermission(RolePermission.SWITCH_FRIENDLY_FIRE)) {
                language.send(player, "error-not-allowed");
                sounds.play(player, "error");
                return false;
            }
        }
        boolean next = !team.isFriendlyFireEnabled();
        team.setFriendlyFireEnabled(next);
        saveTeamAsync(team);
        language.send(player, "info-friendly-fire-toggle", "%state%", next ? "&aON" : "&cOFF");
        sounds.play(player, next ? "toggled" : "untoggled");
        return true;
    }

    public boolean depositBank(Player player, Team team, double amount) {
        return depositBank(player, team, amount, false);
    }

    public boolean depositBank(Player player, Team team, double amount, boolean adminBypass) {
        if (!settings.isEnableBank()) {
            language.send(player, "error-feature-disabled");
            sounds.play(player, "error");
            return false;
        }
        if (settings.isDisableEconomy() || !vault.isAvailable()) {
            language.send(player, "error-economy-unavailable");
            sounds.play(player, "error");
            return false;
        }
        if (!adminBypass) {
            TeamMember member = team.getMember(player.getUniqueId());
            if (member == null || !member.hasPermission(RolePermission.ACCESS_BANK)) {
                language.send(player, "error-not-allowed");
                sounds.play(player, "error");
                return false;
            }
            if (team.getMembers().size() < settings.getBankMinMembers()) {
                language.send(player, "error-not-enough-members", "%min%", String.valueOf(settings.getBankMinMembers()));
                sounds.play(player, "error");
                return false;
            }
        }
        if (team.getBankBalance() + amount > settings.getTeamBankLimit()) {
            language.send(player, "error-bank-limit-reached");
            sounds.play(player, "error");
            return false;
        }
        if (!vault.has(player, amount) || !vault.withdraw(player, amount)) {
            language.send(player, "error-not-enough-money");
            sounds.play(player, "error");
            return false;
        }
        team.deposit(amount, settings.getTeamBankLimit());
        saveTeamAsync(team);
        language.send(player, "info-bank-deposit", "%amount%", settings.formatMoney(amount));
        sounds.play(player, "bank-add");
        return true;
    }

    public boolean withdrawBank(Player player, Team team, double amount) {
        return withdrawBank(player, team, amount, false);
    }

    public boolean withdrawBank(Player player, Team team, double amount, boolean adminBypass) {
        if (!settings.isEnableBank()) {
            language.send(player, "error-feature-disabled");
            sounds.play(player, "error");
            return false;
        }
        if (settings.isDisableEconomy() || !vault.isAvailable()) {
            language.send(player, "error-economy-unavailable");
            sounds.play(player, "error");
            return false;
        }
        if (!adminBypass) {
            TeamMember member = team.getMember(player.getUniqueId());
            if (member == null || !member.hasPermission(RolePermission.ACCESS_BANK)) {
                language.send(player, "error-not-allowed");
                sounds.play(player, "error");
                return false;
            }
            if (team.getMembers().size() < settings.getBankMinMembers()) {
                language.send(player, "error-not-enough-members", "%min%", String.valueOf(settings.getBankMinMembers()));
                sounds.play(player, "error");
                return false;
            }
        }
        if (!team.withdraw(amount)) {
            language.send(player, "error-bank-not-enough-money");
            sounds.play(player, "error");
            return false;
        }
        if (!vault.deposit(player, amount)) {
            team.deposit(amount, settings.getTeamBankLimit());
            language.send(player, "error-economy-unavailable");
            sounds.play(player, "error");
            return false;
        }
        saveTeamAsync(team);
        language.send(player, "info-bank-withdraw", "%amount%", settings.formatMoney(amount));
        sounds.play(player, "bank-withdraw");
        return true;
    }

    public Inventory getOrCreateEnderchest(Team team) {
        Inventory existing = team.getEnderchestInventory();
        if (existing != null) {
            return existing;
        }
        synchronized (team) {
            if (team.getEnderchestInventory() != null) {
                return team.getEnderchestInventory();
            }
            TeamEnderchestHolder holder = new TeamEnderchestHolder(team.getTeamUuid());
            Inventory inv = Bukkit.createInventory(holder, enderchestRows * 9, ColorUtils.toComponent(enderchestTitle));
            holder.setInventory(inv);
            InventorySerializer.deserializeInto(team.getEnderchestBase64(), inv);
            team.setEnderchestInventory(inv);
            return inv;
        }
    }

    public void openEnderchest(Player player, Team team, boolean bypassChecks) {
        if (!bypassChecks) {
            if (!settings.isEnableEnderchest()) {
                language.send(player, "error-feature-disabled");
                sounds.play(player, "error");
                return;
            }
            TeamMember member = team.getMember(player.getUniqueId());
            if (member == null || !member.hasPermission(RolePermission.ACCESS_ENDERCHEST)) {
                language.send(player, "error-not-allowed");
                sounds.play(player, "error");
                return;
            }
            if (team.getMembers().size() < settings.getEnderchestMinMembers()) {
                language.send(player, "error-not-enough-members", "%min%", String.valueOf(settings.getEnderchestMinMembers()));
                sounds.play(player, "error");
                return;
            }
        }
        sounds.play(player, "ui-open");
        player.openInventory(getOrCreateEnderchest(team));
    }

    public void saveEnderchestAsync(UUID teamUuid) {
        Team team = teamsById.get(teamUuid);
        if (team == null) {
            return;
        }
        Inventory inv = team.getEnderchestInventory();
        if (inv == null) {
            return;
        }
        String serialized = InventorySerializer.serialize(inv);
        team.setEnderchestBase64(serialized);
        scheduler.runAsync(() -> {
            try {
                storage.saveEnderchest(teamUuid, serialized);
            } catch (Exception ex) {
                plugin.getLogger().log(Level.WARNING, "Failed saving team enderchest for " + teamUuid, ex);
            }
        });
    }

    public void saveTeamAsync(Team team) {
        scheduler.runAsync(() -> {
            try {
                storage.saveTeam(team);
            } catch (Exception ex) {
                plugin.getLogger().log(Level.WARNING, "Failed saving team " + team.getTag(), ex);
            }
        });
    }

    public void saveUserAsync(UserData user) {
        scheduler.runAsync(() -> {
            try {
                storage.saveUser(user);
            } catch (Exception ex) {
                plugin.getLogger().log(Level.WARNING, "Failed saving user " + user.getUsername(), ex);
            }
        });
    }

    public void sendTeamChat(Player sender, Team team, String message) {
        String format = language.getRaw("misc-teammsg-format", "&6%player% &7(Team Chat) &8» &e%message%");
        String spyFormat = language.getRaw("misc-teammsg-spy-format", "&b[SPY] &6%player% &7(Team Chat) &8» &e%message%");
        String rendered = ColorUtils.replacePlaceholders(format, "%player%", sender.getName(), "%message%", message, "%team%", team.getTag());
        String spyRendered = ColorUtils.replacePlaceholders(spyFormat, "%player%", sender.getName(), "%message%", message, "%team%", team.getTag());
        for (UUID memberId : team.getMembers().keySet()) {
            Player member = Bukkit.getPlayer(memberId);
            if (member != null) {
                member.sendMessage(ColorUtils.toComponent(rendered));
            }
        }
        for (UUID spyId : spyToggled) {
            if (!team.hasMember(spyId)) {
                Player spy = Bukkit.getPlayer(spyId);
                if (spy != null) {
                    spy.sendMessage(ColorUtils.toComponent(spyRendered));
                }
            }
        }
    }

    public void sendAllyChat(Player sender, Team team, String message) {
        String format = language.getRaw("misc-allymsg-format", "&8[&7%team%&8]&9%player% &7(Ally Chat) &8» &b%message%");
        String spyFormat = language.getRaw("misc-allymsg-spy-format", "&b[SPY] &8[&7%team%&8]&9%player% &7(Ally Chat) &8» &b%message%");
        String rendered = ColorUtils.replacePlaceholders(format, "%player%", sender.getName(), "%message%", message, "%team%", team.getTag());
        String spyRendered = ColorUtils.replacePlaceholders(spyFormat, "%player%", sender.getName(), "%message%", message, "%team%", team.getTag());

        Set<UUID> recipients = ConcurrentHashMap.newKeySet();
        recipients.addAll(team.getMembers().keySet());
        for (UUID allyId : team.getAllies()) {
            Team ally = teamsById.get(allyId);
            if (ally != null) {
                recipients.addAll(ally.getMembers().keySet());
            }
        }
        for (UUID id : recipients) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                p.sendMessage(ColorUtils.toComponent(rendered));
            }
        }
        for (UUID spyId : spyToggled) {
            if (!recipients.contains(spyId)) {
                Player spy = Bukkit.getPlayer(spyId);
                if (spy != null) {
                    spy.sendMessage(ColorUtils.toComponent(spyRendered));
                }
            }
        }
    }

    public void notifyTeam(Team team, String msgKey, String... placeholders) {
        for (UUID memberId : team.getMembers().keySet()) {
            Player member = Bukkit.getPlayer(memberId);
            if (member != null) {
                scheduler.runEntity(member, () -> language.send(member, msgKey, placeholders));
            }
        }
    }

    public Set<UUID> getTeamChatToggled() { return teamChatToggled; }
    public Set<UUID> getAllyChatToggled() { return allyChatToggled; }
    public Set<UUID> getSpyToggled() { return spyToggled; }

    public boolean toggleTeamChat(Player player) {
        UUID id = player.getUniqueId();
        if (teamChatToggled.remove(id)) {
            language.send(player, "info-teammsg-untoggled");
            sounds.play(player, "untoggled");
            return false;
        }
        allyChatToggled.remove(id);
        teamChatToggled.add(id);
        language.send(player, "info-teammsg-toggled");
        sounds.play(player, "toggled");
        return true;
    }

    public boolean toggleAllyChat(Player player) {
        UUID id = player.getUniqueId();
        if (allyChatToggled.remove(id)) {
            language.send(player, "info-allymsg-untoggled");
            sounds.play(player, "untoggled");
            return false;
        }
        teamChatToggled.remove(id);
        allyChatToggled.add(id);
        language.send(player, "info-allymsg-toggled");
        sounds.play(player, "toggled");
        return true;
    }

    public boolean toggleSpy(Player player) {
        UUID id = player.getUniqueId();
        if (spyToggled.remove(id)) {
            language.send(player, "info-spy-untoggled");
            sounds.play(player, "untoggled");
            return false;
        }
        spyToggled.add(id);
        language.send(player, "info-spy-toggled");
        sounds.play(player, "toggled");
        return true;
    }

    public void cleanupPlayerTransientState(UUID uuid) {
        teamChatToggled.remove(uuid);
        allyChatToggled.remove(uuid);
        spyToggled.remove(uuid);
    }

    public List<Team> getRankedTeams() {
        return leaderboard.getRankedTeams();
    }

    public Team getTeamAtRank(int rank) {
        return leaderboard.getTeamAtRank(rank);
    }
}
