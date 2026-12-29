package me.sochill.taz.listener;

import me.sochill.taz.api.enums.CustomStatistics;
import me.sochill.taz.model.Team;
import me.sochill.taz.model.TeamMember;
import me.sochill.taz.model.UserData;
import me.sochill.taz.service.ChatInputService;
import me.sochill.taz.service.TeamManager;
import me.sochill.taz.service.TeleportService;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerLevelChangeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Optional;

/**
 * Tracks player statistics, friendly-fire/ally protection, teleport cancellation, and join/quit persistence.
 */
public final class PlayerListener implements Listener {

    private final TeamManager teamManager;
    private final TeleportService teleportService;
    private final ChatInputService chatInput;

    public PlayerListener(TeamManager teamManager, TeleportService teleportService, ChatInputService chatInput) {
        this.teamManager = teamManager;
        this.teleportService = teleportService;
        this.chatInput = chatInput;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UserData user = teamManager.getOrCreateUser(player);
        user.setStat(CustomStatistics.LEVEL, player.getLevel());
        teamManager.getTeamByPlayer(player).ifPresent(team -> {
            if (team.isOwner(player.getUniqueId()) && !player.getName().equals(team.getOwnerName())) {
                team.setOwnerName(player.getName());
            }
            TeamMember member = team.getMember(player.getUniqueId());
            if (member != null && !player.getName().equals(member.getUsername())) {
                member.setUsername(player.getName());
                teamManager.saveTeamAsync(team);
            }
        });
        teamManager.saveUserAsync(user);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        teleportService.cancelSilently(player.getUniqueId());
        chatInput.clear(player.getUniqueId());
        teamManager.cleanupPlayerTransientState(player.getUniqueId());
        teamManager.getUser(player.getUniqueId()).ifPresent(teamManager::saveUserAsync);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        UserData victimData = teamManager.getOrCreateUser(victim);
        victimData.addStat(CustomStatistics.DEATHS, 1);
        teamManager.saveUserAsync(victimData);

        Player killer = victim.getKiller();
        if (killer != null && !killer.getUniqueId().equals(victim.getUniqueId())) {
            UserData killerData = teamManager.getOrCreateUser(killer);
            killerData.addStat(CustomStatistics.KILLS, 1);
            teamManager.saveUserAsync(killerData);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDeath(EntityDeathEvent event) {
        if (event.getEntity() instanceof Player) {
            return;
        }
        Player killer = event.getEntity().getKiller();
        if (killer != null) {
            UserData data = teamManager.getOrCreateUser(killer);
            data.addStat(CustomStatistics.MOBS_KILLED, 1);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        UserData data = teamManager.getOrCreateUser(event.getPlayer());
        data.addStat(CustomStatistics.BLOCKS_BROKEN, 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        UserData data = teamManager.getOrCreateUser(event.getPlayer());
        data.addStat(CustomStatistics.BLOCKS_PLACED, 1);
    }

    @EventHandler
    public void onLevelChange(PlayerLevelChangeEvent event) {
        UserData data = teamManager.getOrCreateUser(event.getPlayer());
        data.setStat(CustomStatistics.LEVEL, event.getNewLevel());
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (event.getTo() == null) {
            return;
        }
        if (event.getFrom().getBlockX() != event.getTo().getBlockX()
                || event.getFrom().getBlockY() != event.getTo().getBlockY()
                || event.getFrom().getBlockZ() != event.getTo().getBlockZ()) {
            teleportService.checkMove(event.getPlayer(), event.getTo());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player victim) {
            teleportService.cancelTeleport(victim);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamageByEntity(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        Player attacker = resolvePlayerAttacker(event.getDamager());
        if (attacker == null || attacker.getUniqueId().equals(victim.getUniqueId())) {
            return;
        }
        Optional<Team> victimTeamOpt = teamManager.getTeamByPlayer(victim);
        Optional<Team> attackerTeamOpt = teamManager.getTeamByPlayer(attacker);
        if (victimTeamOpt.isEmpty() || attackerTeamOpt.isEmpty()) {
            return;
        }
        Team victimTeam = victimTeamOpt.get();
        Team attackerTeam = attackerTeamOpt.get();
        if (victimTeam.getTeamUuid().equals(attackerTeam.getTeamUuid())) {
            if (!victimTeam.isFriendlyFireEnabled()) {
                event.setCancelled(true);
            }
        } else if (victimTeam.isAlliedWith(attackerTeam.getTeamUuid())) {
            if (!victimTeam.isFriendlyFireEnabled() || !attackerTeam.isFriendlyFireEnabled()) {
                event.setCancelled(true);
            }
        }
    }

    private Player resolvePlayerAttacker(Entity damager) {
        if (damager instanceof Player p) {
            return p;
        }
        if (damager instanceof Projectile proj && proj.getShooter() instanceof Player p) {
            return p;
        }
        return null;
    }
}
