package me.sochill.taz.model;

import java.util.UUID;

/**
 * Represents a pending team or ally invite inside a player's mailbox.
 */
public record InviteEntry(
        UUID senderUuid,
        String senderName,
        UUID senderTeamUuid,
        String senderTeamTag,
        long createdAtMillis,
        boolean allyInvite
) {
    public boolean isExpired(long lifetimeSeconds) {
        if (lifetimeSeconds <= 0) {
            return false;
        }
        return (System.currentTimeMillis() - createdAtMillis) > (lifetimeSeconds * 1000L);
    }
}
