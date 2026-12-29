package me.sochill.taz.scheduler;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Abstraction layer for scheduling tasks natively on both Folia and Paper/Spigot
 * without ever calling BukkitScheduler when running on Folia.
 */
public final class PlatformScheduler {

    private final Plugin plugin;
    private final boolean folia;
    private final Set<ScheduledTaskHandle> activeHandles = ConcurrentHashMap.newKeySet();

    public PlatformScheduler(Plugin plugin) {
        this.plugin = plugin;
        this.folia = detectFolia();
    }

    private static boolean detectFolia() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            return true;
        } catch (ClassNotFoundException ignored) {
            return false;
        }
    }

    public boolean isFolia() {
        return folia;
    }

    public ScheduledTaskHandle runAsync(Runnable task) {
        if (folia) {
            ScheduledTask scheduled = Bukkit.getAsyncScheduler().runNow(plugin, t -> task.run());
            return track(scheduled::cancel);
        }
        BukkitTask bt = Bukkit.getScheduler().runTaskAsynchronously(plugin, task);
        return track(bt::cancel);
    }

    public ScheduledTaskHandle runAsyncTimer(Runnable task, long delaySeconds, long periodSeconds) {
        long safeDelay = Math.max(1L, delaySeconds);
        long safePeriod = Math.max(1L, periodSeconds);
        if (folia) {
            ScheduledTask scheduled = Bukkit.getAsyncScheduler().runAtFixedRate(
                    plugin, t -> task.run(), safeDelay, safePeriod, TimeUnit.SECONDS);
            return track(scheduled::cancel);
        }
        BukkitTask bt = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, task, safeDelay * 20L, safePeriod * 20L);
        return track(bt::cancel);
    }

    public ScheduledTaskHandle runGlobal(Runnable task) {
        if (folia) {
            ScheduledTask scheduled = Bukkit.getGlobalRegionScheduler().run(plugin, t -> task.run());
            return track(scheduled::cancel);
        }
        BukkitTask bt = Bukkit.getScheduler().runTask(plugin, task);
        return track(bt::cancel);
    }

    public ScheduledTaskHandle runGlobalLater(Runnable task, long delayTicks) {
        long safeDelay = Math.max(1L, delayTicks);
        if (folia) {
            ScheduledTask scheduled = Bukkit.getGlobalRegionScheduler().runDelayed(plugin, t -> task.run(), safeDelay);
            return track(scheduled::cancel);
        }
        BukkitTask bt = Bukkit.getScheduler().runTaskLater(plugin, task, safeDelay);
        return track(bt::cancel);
    }

    public ScheduledTaskHandle runEntity(Entity entity, Runnable task) {
        if (entity == null) {
            return ScheduledTaskHandle.NOOP;
        }
        if (folia) {
            ScheduledTask scheduled = entity.getScheduler().run(plugin, t -> task.run(), null);
            return scheduled == null ? ScheduledTaskHandle.NOOP : track(scheduled::cancel);
        }
        BukkitTask bt = Bukkit.getScheduler().runTask(plugin, () -> {
            if (entity.isValid() || entity instanceof Player) {
                task.run();
            }
        });
        return track(bt::cancel);
    }

    public ScheduledTaskHandle runEntityTimer(Entity entity, Runnable task, long delayTicks, long periodTicks) {
        if (entity == null) {
            return ScheduledTaskHandle.NOOP;
        }
        long safeDelay = Math.max(1L, delayTicks);
        long safePeriod = Math.max(1L, periodTicks);
        if (folia) {
            ScheduledTask scheduled = entity.getScheduler().runAtFixedRate(plugin, t -> task.run(), null, safeDelay, safePeriod);
            return scheduled == null ? ScheduledTaskHandle.NOOP : track(scheduled::cancel);
        }
        BukkitTask bt = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!entity.isValid() && !(entity instanceof Player p && p.isOnline())) {
                return;
            }
            task.run();
        }, safeDelay, safePeriod);
        return track(bt::cancel);
    }

    public CompletableFuture<Boolean> teleportAsync(Player player, Location target) {
        if (player == null || target == null || target.getWorld() == null) {
            return CompletableFuture.completedFuture(false);
        }
        try {
            return player.teleportAsync(target);
        } catch (Throwable ignored) {
            CompletableFuture<Boolean> future = new CompletableFuture<>();
            runEntity(player, () -> {
                try {
                    future.complete(player.teleport(target));
                } catch (Throwable ex) {
                    future.completeExceptionally(ex);
                }
            });
            return future;
        }
    }

    public void cancelAll() {
        for (ScheduledTaskHandle handle : activeHandles) {
            try {
                handle.cancel();
            } catch (Throwable ignored) {
            }
        }
        activeHandles.clear();
        if (folia) {
            Bukkit.getAsyncScheduler().cancelTasks(plugin);
            Bukkit.getGlobalRegionScheduler().cancelTasks(plugin);
        } else {
            Bukkit.getScheduler().cancelTasks(plugin);
        }
    }

    private ScheduledTaskHandle track(ScheduledTaskHandle raw) {
        ScheduledTaskHandle wrapped = new ScheduledTaskHandle() {
            private volatile boolean cancelled;

            @Override
            public void cancel() {
                if (cancelled) {
                    return;
                }
                cancelled = true;
                activeHandles.remove(this);
                raw.cancel();
            }
        };
        activeHandles.add(wrapped);
        return wrapped;
    }

    @FunctionalInterface
    public interface ScheduledTaskHandle {
        ScheduledTaskHandle NOOP = () -> {};

        void cancel();
    }
}
