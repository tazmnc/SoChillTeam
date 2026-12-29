package me.sochill.taz.config;

import me.sochill.taz.api.enums.RolePermission;
import me.sochill.taz.model.Role;
import me.sochill.taz.model.TeamColor;
import me.sochill.taz.util.DurationUtils;
import me.sochill.taz.util.NumberUtils;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Loads and exposes settings.yml values with safe defaults and reload support.
 */
public final class SettingsConfig {

    private final JavaPlugin plugin;
    private File file;

    private int teamCreationCooldown = 10;
    private int teamTagMaxLength = 12;
    private long tagChangeCooldownSeconds = 3600L;
    private boolean tagChangeRequiresPayment = false;
    private double tagChangePaymentAmount = 1000.0;
    private List<String> bannedKeywords = new ArrayList<>();
    private boolean returnBalanceOnDisband = true;
    private boolean defaultFriendlyFire = true;
    private boolean teamCreationRequiresPayment = false;
    private double teamCreationPaymentAmount = 100.0;
    private boolean homeMaxYEnabled = false;
    private int homeMaxYLevel = 100;
    private double teamBankLimit = 100_000_000_000.0;
    private int defaultMaxMembers = 10;
    private int defaultMaxHomes = 3;
    private int defaultMaxAllies = 3;
    private int enderchestMinMembers = 2;
    private int homeMinMembers = 2;
    private int bankMinMembers = 1;

    private final Map<String, Role> rolesByKey = new LinkedHashMap<>();
    private final List<Role> ascendingRoles = new ArrayList<>();
    private Role leaderRole;
    private Role defaultMemberRole;

    private final Map<String, TeamColor> colorsByKey = new LinkedHashMap<>();
    private final List<TeamColor> colorList = new ArrayList<>();

    private String thousandFormat = "%number%K";
    private String millionFormat = "%number%M";
    private String billionFormat = "%number%B";
    private String trillionFormat = "%number%T";
    private int callbackLifetimeSeconds = 30;
    private String callbackCancelPhrase = "cancel";
    private long inviteLifetimeSeconds = 60L;
    private int teleportTimerSeconds = 5;

    private boolean enableEnderchest = true;
    private boolean enableBank = true;
    private boolean enableHome = true;
    private boolean enableAlly = true;
    private boolean enableLeaderboardGui = true;
    private boolean disableEconomy = false;

    private double deathFactor = 3.0;
    private double killFactor = 3.0;
    private double moneyFactor = 0.5;
    private String teamTagPlaceholder = "%value%";

    public SettingsConfig(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        file = new File(plugin.getDataFolder(), "settings.yml");
        if (!file.exists()) {
            plugin.saveResource("settings.yml", false);
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);

        teamCreationCooldown = Math.max(0, cfg.getInt("Team-Settings.team-creation-cooldown", 10));
        teamTagMaxLength = Math.max(2, cfg.getInt("Team-Settings.team-tag.max-length", 12));
        tagChangeCooldownSeconds = DurationUtils.parseToSeconds(cfg.getString("Team-Settings.team-tag.change-cooldown", "1h"));
        tagChangeRequiresPayment = cfg.getBoolean("Team-Settings.team-tag.change-cost.enabled", false);
        tagChangePaymentAmount = Math.max(0.0, cfg.getDouble("Team-Settings.team-tag.change-cost.amount", 1000.0));
        bannedKeywords = new ArrayList<>();
        for (String kw : cfg.getStringList("Team-Settings.banned-keywords")) {
            if (kw != null && !kw.isBlank()) {
                bannedKeywords.add(kw.toLowerCase(Locale.ROOT));
            }
        }
        returnBalanceOnDisband = cfg.getBoolean("Team-Settings.return-balance-on-disband", true);
        defaultFriendlyFire = cfg.getBoolean("Team-Settings.default-friendly-fire-state", true);
        teamCreationRequiresPayment = cfg.getBoolean("Team-Settings.team-creation.requires-payment", false);
        teamCreationPaymentAmount = Math.max(0.0, cfg.getDouble("Team-Settings.team-creation.payment-amount", 100.0));
        homeMaxYEnabled = cfg.getBoolean("Team-Settings.team-home.max-y-level-enabled", false);
        homeMaxYLevel = cfg.getInt("Team-Settings.team-home.max-y-Level", cfg.getInt("Team-Settings.team-home.max-y-level", 100));
        teamBankLimit = Math.max(1.0, cfg.getDouble("Team-Settings.team-bank.limit", 100_000_000_000.0));
        defaultMaxMembers = Math.max(1, cfg.getInt("Team-Settings.default-limits.members", 10));
        defaultMaxHomes = Math.max(1, cfg.getInt("Team-Settings.default-limits.homes", 3));
        defaultMaxAllies = Math.max(0, cfg.getInt("Team-Settings.default-limits.allies", 3));
        enderchestMinMembers = Math.max(1, cfg.getInt("Team-Settings.min-members-required.enderchest", 2));
        homeMinMembers = Math.max(1, cfg.getInt("Team-Settings.min-members-required.home", 2));
        bankMinMembers = Math.max(1, cfg.getInt("Team-Settings.min-members-required.bank", 1));

        loadRoles(cfg.getConfigurationSection("Team-Settings.team-roles"));
        loadColors(cfg.getConfigurationSection("Team-Settings.team-colors"));

        thousandFormat = cfg.getString("Plugin-Settings.money-decimals.thousand", "%number%K");
        millionFormat = cfg.getString("Plugin-Settings.money-decimals.million", "%number%M");
        billionFormat = cfg.getString("Plugin-Settings.money-decimals.billion", "%number%B");
        trillionFormat = cfg.getString("Plugin-Settings.money-decimals.trillion", "%number%T");
        callbackLifetimeSeconds = Math.max(5, cfg.getInt("Plugin-Settings.message-callback-settings.lifetime", 30));
        callbackCancelPhrase = cfg.getString("Plugin-Settings.message-callback-settings.cancel-phrase", "cancel");
        inviteLifetimeSeconds = Math.max(5L, cfg.getLong("Plugin-Settings.invite-settings.lifetime", 60L));
        teleportTimerSeconds = Math.max(0, cfg.getInt("Plugin-Settings.teleportation-timer", 5));

        enableEnderchest = cfg.getBoolean("Plugin-Settings.toggle-features.enderchest", true);
        enableBank = cfg.getBoolean("Plugin-Settings.toggle-features.bank", true);
        enableHome = cfg.getBoolean("Plugin-Settings.toggle-features.home", true);
        enableAlly = cfg.getBoolean("Plugin-Settings.toggle-features.ally", true);
        enableLeaderboardGui = cfg.getBoolean("Plugin-Settings.toggle-features.leaderboard-gui", true);
        disableEconomy = cfg.getBoolean("Plugin-Settings.toggle-features.disable-economy", false);

        deathFactor = cfg.getDouble("Plugin-Settings.leaderboard.death-factor", 3.0);
        killFactor = cfg.getDouble("Plugin-Settings.leaderboard.kill-factor", 3.0);
        moneyFactor = cfg.getDouble("Plugin-Settings.leaderboard.money-factor", 0.5);
        teamTagPlaceholder = cfg.getString("Plugin-Settings.placeholders.team-tag", "%value%");
    }

    private void loadRoles(ConfigurationSection section) {
        rolesByKey.clear();
        ascendingRoles.clear();
        leaderRole = null;
        defaultMemberRole = null;

        if (section != null) {
            for (String key : section.getKeys(false)) {
                ConfigurationSection rs = section.getConfigurationSection(key);
                if (rs == null) continue;
                String name = rs.getString("name", key);
                int priority = rs.getInt("priority", 1);
                Set<RolePermission> perms = EnumSet.noneOf(RolePermission.class);
                for (String pName : rs.getStringList("permissions")) {
                    try {
                        perms.add(RolePermission.valueOf(pName.trim().toUpperCase(Locale.ROOT)));
                    } catch (IllegalArgumentException ignored) {
                        plugin.getLogger().warning("Unknown RolePermission '" + pName + "' in role '" + key + "'");
                    }
                }
                Role role = new Role(key.toLowerCase(Locale.ROOT), name, priority, perms);
                rolesByKey.put(role.getKey(), role);
                ascendingRoles.add(role);
                if (role.isLeader()) {
                    leaderRole = role;
                }
            }
        }
        if (leaderRole == null) {
            leaderRole = new Role("leader", "Leader", Role.LEADER_PRIORITY, EnumSet.allOf(RolePermission.class));
            rolesByKey.put(leaderRole.getKey(), leaderRole);
            ascendingRoles.add(leaderRole);
        }
        if (ascendingRoles.size() <= 1) {
            Role member = new Role("member", "Member", 1, EnumSet.of(RolePermission.USE_HOME));
            rolesByKey.put(member.getKey(), member);
            ascendingRoles.add(member);
        }
        ascendingRoles.sort(Comparator.comparingInt(Role::getEffectivePriority));
        defaultMemberRole = ascendingRoles.stream().filter(r -> !r.isLeader()).findFirst().orElse(leaderRole);
    }

    private void loadColors(ConfigurationSection section) {
        colorsByKey.clear();
        colorList.clear();
        if (section != null) {
            for (String key : section.getKeys(false)) {
                ConfigurationSection cs = section.getConfigurationSection(key);
                if (cs == null) continue;
                TeamColor color = new TeamColor(
                        key.toLowerCase(Locale.ROOT),
                        cs.getString("name", key),
                        cs.getString("material", "WHITE_WOOL"),
                        cs.getString("color", "&f"),
                        cs.getString("permission", "")
                );
                colorsByKey.put(color.key(), color);
                colorList.add(color);
            }
        }
        if (colorList.isEmpty()) {
            TeamColor white = new TeamColor("white", "White", "WHITE_WOOL", "&f", "");
            colorsByKey.put("white", white);
            colorList.add(white);
        }
    }

    public Role getRole(String keyOrName) {
        if (keyOrName == null) {
            return defaultMemberRole;
        }
        String lower = keyOrName.trim().toLowerCase(Locale.ROOT);
        Role byKey = rolesByKey.get(lower);
        if (byKey != null) {
            return byKey;
        }
        for (Role role : ascendingRoles) {
            if (role.getName().equalsIgnoreCase(keyOrName.trim())) {
                return role;
            }
        }
        return defaultMemberRole;
    }

    public Role getLeaderRole() {
        return leaderRole;
    }

    public Role getDefaultMemberRole() {
        return defaultMemberRole;
    }

    public List<Role> getAscendingRoles() {
        return Collections.unmodifiableList(ascendingRoles);
    }

    public TeamColor getColor(String key) {
        if (key == null) {
            return colorList.get(0);
        }
        TeamColor found = colorsByKey.get(key.trim().toLowerCase(Locale.ROOT));
        if (found != null) {
            return found;
        }
        for (TeamColor color : colorList) {
            if (color.name().equalsIgnoreCase(key.trim())) {
                return color;
            }
        }
        return colorsByKey.getOrDefault("white", colorList.get(0));
    }

    public List<TeamColor> getColors() {
        return Collections.unmodifiableList(colorList);
    }

    public String formatMoney(double amount) {
        return NumberUtils.formatCompact(amount, thousandFormat, millionFormat, billionFormat, trillionFormat);
    }

    public int getTeamCreationCooldown() { return teamCreationCooldown; }
    public int getTeamTagMaxLength() { return teamTagMaxLength; }
    public long getTagChangeCooldownSeconds() { return tagChangeCooldownSeconds; }
    public boolean isTagChangeRequiresPayment() { return tagChangeRequiresPayment; }
    public double getTagChangePaymentAmount() { return tagChangePaymentAmount; }
    public List<String> getBannedKeywords() { return Collections.unmodifiableList(bannedKeywords); }
    public boolean isReturnBalanceOnDisband() { return returnBalanceOnDisband; }
    public boolean isDefaultFriendlyFire() { return defaultFriendlyFire; }
    public boolean isTeamCreationRequiresPayment() { return teamCreationRequiresPayment; }
    public double getTeamCreationPaymentAmount() { return teamCreationPaymentAmount; }
    public boolean isHomeMaxYEnabled() { return homeMaxYEnabled; }
    public int getHomeMaxYLevel() { return homeMaxYLevel; }
    public double getTeamBankLimit() { return teamBankLimit; }
    public int getDefaultMaxMembers() { return defaultMaxMembers; }
    public int getDefaultMaxHomes() { return defaultMaxHomes; }
    public int getDefaultMaxAllies() { return defaultMaxAllies; }
    public int getEnderchestMinMembers() { return enderchestMinMembers; }
    public int getHomeMinMembers() { return homeMinMembers; }
    public int getBankMinMembers() { return bankMinMembers; }
    public int getCallbackLifetimeSeconds() { return callbackLifetimeSeconds; }
    public String getCallbackCancelPhrase() { return callbackCancelPhrase; }
    public long getInviteLifetimeSeconds() { return inviteLifetimeSeconds; }
    public int getTeleportTimerSeconds() { return teleportTimerSeconds; }
    public boolean isEnableEnderchest() { return enableEnderchest; }
    public boolean isEnableBank() { return enableBank; }
    public boolean isEnableHome() { return enableHome; }
    public boolean isEnableAlly() { return enableAlly; }
    public boolean isEnableLeaderboardGui() { return enableLeaderboardGui; }
    public boolean isDisableEconomy() { return disableEconomy; }
    public double getDeathFactor() { return deathFactor; }
    public double getKillFactor() { return killFactor; }
    public double getMoneyFactor() { return moneyFactor; }
    public String getTeamTagPlaceholder() { return teamTagPlaceholder; }
}
