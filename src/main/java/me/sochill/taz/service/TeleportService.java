package me.sochill.taz.service;

import me.sochill.taz.config.LanguageConfig;
import me.sochill.taz.config.SettingsConfig;
import me.sochill.taz.config.SoundConfig;
import me.sochill.taz.scheduler.PlatformScheduler;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Folia-safe countdown teleport service that cancels on player movement or damage
 * and uses Player#teleportAsync on completion.
 */
public final class TeleportService {

    private final PlatformScheduler scheduler;
    private final SettingsConfig settings;
    private final LanguageConfig language;
    private final SoundConfig sounds;
    private final Map<UUID, ActiveTeleport> active = new ConcurrentHashMap<>();

    public TeleportService(PlatformScheduler scheduler, SettingsConfig settings, LanguageConfig language, SoundConfig sounds) {
        this.scheduler = scheduler;
        this.settings = settings;
        this.language = language;
        this.sounds = sounds;
    }

    public void teleportWithCountdown(Player player, Location target) {
        if (player == null || target == null || target.getWorld() == null) {
            return;
        }
        UUID uuid = player.getUniqueId();
        if (active.containsKey(uuid)) {
            language.send(player, "info-already-teleporting");
            sounds.play(player, "error");
            return;
        }

        int timerSeconds = settings.getTeleportTimerSeconds();
        if (timerSeconds <= 0 || player.hasPermission("sochillteam.admin")) {
            executeTeleport(player, target);
            return;
        }

        Location start = player.getLocation().clone();
        AtomicInteger remaining = new AtomicInteger(timerSeconds);

        language.send(player, "info-teleporting", "%time%", String.valueOf(timerSeconds));
        sounds.play(player, "teleport-timer");

        PlatformScheduler.ScheduledTaskHandle handle = scheduler.runEntityTimer(player, () -> {
            if (!player.isOnline()) {
                cancelSilently(uuid);
                return;
            }
            if (hasMovedBlock(start, player.getLocation())) {
                cancelTeleport(player);
                return;
            }
            int left = remaining.decrementAndGet();
            if (left <= 0) {
                ActiveTeleport removed = active.remove(uuid);
                if (removed != null) {
                    removed.handle().cancel();
                }
                executeTeleport(player, target);
            } else {
                language.send(player, "info-teleporting", "%time%", String.valueOf(left));
                sounds.play(player, "teleport-timer");
            }
        }, 20L, 20L);

        active.put(uuid, new ActiveTeleport(handle, start));
    }

    private void executeTeleport(Player player, Location target) {
        scheduler.teleportAsync(player, target).thenAccept(ok -> {
            if (Boolean.TRUE.equals(ok)) {
                scheduler.runEntity(player, () -> {
                    language.send(player, "info-teleported-home");
                    sounds.play(player, "teleported");
                });
            }
        });
    }

    public boolean isTeleporting(UUID uuid) {
        return active.containsKey(uuid);
    }

    public void checkMove(Player player, Location to) {
        if (player == null || to == null) {
            return;
        }
        ActiveTeleport entry = active.get(player.getUniqueId());
        if (entry != null && hasMovedBlock(entry.startLocation(), to)) {
            cancelTeleport(player);
        }
    }

    public void cancelTeleport(Player player) {
        if (player == null) {
            return;
        }
        ActiveTeleport removed = active.remove(player.getUniqueId());
        if (removed != null) {
            removed.handle().cancel();
            language.send(player, "info-teleportation-cancel");
            sounds.play(player, "error");
        }
    }

    public void cancelSilently(UUID uuid) {
        ActiveTeleport removed = active.remove(uuid);
        if (removed != null) {
            removed.handle().cancel();
        }
    }

    public void cancelAll() {
        for (ActiveTeleport entry : active.values()) {
            entry.handle().cancel();
        }
        active.clear();
    }

    private static boolean hasMovedBlock(Location a, Location b) {
        if (a.getWorld() == null || b.getWorld() == null || !a.getWorld().equals(b.getWorld())) {
            return true;
        }
        return a.getBlockX() != b.getBlockX() || a.getBlockY() != b.getBlockY() || a.getBlockZ() != b.getBlockZ();
    }

    private record ActiveTeleport(PlatformScheduler.ScheduledTaskHandle handle, Location startLocation) {}
}
