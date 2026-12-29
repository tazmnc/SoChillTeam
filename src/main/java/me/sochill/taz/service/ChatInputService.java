package me.sochill.taz.service;

import me.sochill.taz.config.LanguageConfig;
import me.sochill.taz.config.SettingsConfig;
import me.sochill.taz.scheduler.PlatformScheduler;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Manages pending chat text prompts (team tag, home name, invite player, ally invite)
 * with timeout and cancel phrase support, dispatching callbacks safely on the player's entity thread.
 */
public final class ChatInputService {

    private final PlatformScheduler scheduler;
    private final SettingsConfig settings;
    private final LanguageConfig language;
    private final Map<UUID, PendingInput> pending = new ConcurrentHashMap<>();

    public ChatInputService(PlatformScheduler scheduler, SettingsConfig settings, LanguageConfig language) {
        this.scheduler = scheduler;
        this.settings = settings;
        this.language = language;
    }

    public void awaitInput(Player player, Consumer<String> onInput) {
        if (player == null || onInput == null) {
            return;
        }
        long expiresAt = System.currentTimeMillis() + (settings.getCallbackLifetimeSeconds() * 1000L);
        pending.put(player.getUniqueId(), new PendingInput(onInput, expiresAt));
    }

    public boolean hasPending(UUID uuid) {
        PendingInput entry = pending.get(uuid);
        if (entry == null) {
            return false;
        }
        if (System.currentTimeMillis() > entry.expiresAtMillis()) {
            pending.remove(uuid);
            return false;
        }
        return true;
    }

    /**
     * Attempts to consume a chat message for a pending prompt.
     * Returns true if the message was intercepted.
     */
    public boolean handleChat(Player player, String rawMessage) {
        PendingInput entry = pending.remove(player.getUniqueId());
        if (entry == null) {
            return false;
        }
        if (System.currentTimeMillis() > entry.expiresAtMillis()) {
            return false;
        }
        String trimmed = rawMessage == null ? "" : rawMessage.trim();
        if (trimmed.equalsIgnoreCase(settings.getCallbackCancelPhrase())) {
            scheduler.runEntity(player, () -> language.send(player, "info-cancelled"));
            return true;
        }
        scheduler.runEntity(player, () -> entry.callback().accept(trimmed));
        return true;
    }

    public void clear(UUID uuid) {
        pending.remove(uuid);
    }

    public void clearAll() {
        pending.clear();
    }

    private record PendingInput(Consumer<String> callback, long expiresAtMillis) {}
}
