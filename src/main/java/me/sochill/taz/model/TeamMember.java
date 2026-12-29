package me.sochill.taz.model;

import me.sochill.taz.api.enums.RolePermission;

import java.util.List;
import java.util.UUID;

/**
 * Represents a member (including the owner) of a Team.
 */
public final class TeamMember {

    private final UUID uuid;
    private volatile String username;
    private volatile Role role;

    public TeamMember(UUID uuid, String username, Role role) {
        this.uuid = uuid;
        this.username = username == null ? uuid.toString() : username;
        this.role = role;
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

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public boolean hasPermission(RolePermission permission) {
        return role != null && role.hasPermission(permission);
    }

    public boolean isHigherThan(TeamMember other) {
        return other != null && this.role != null && this.role.isHigherThan(other.role);
    }

    /**
     * Checks whether this actor can promote target to the next higher non-leader role.
     */
    public boolean canPromote(TeamMember target, List<Role> ascendingRoles) {
        if (target == null || this.uuid.equals(target.uuid) || !hasPermission(RolePermission.MANAGE_MEMBERS)) {
            return false;
        }
        if (target.role == null || target.role.isLeader() || !this.isHigherThan(target)) {
            return false;
        }
        Role next = getNextPromotionRole(target.role, ascendingRoles);
        if (next == null || next.isLeader()) {
            return false;
        }
        // Only the leader can promote someone to equal non-leader top rank; otherwise must stay strictly below actor
        return this.role.isLeader() || this.role.isHigherThan(next);
    }

    public boolean canDemote(TeamMember target, List<Role> ascendingRoles) {
        if (target == null || this.uuid.equals(target.uuid) || !hasPermission(RolePermission.MANAGE_MEMBERS)) {
            return false;
        }
        if (target.role == null || target.role.isLeader() || !this.isHigherThan(target)) {
            return false;
        }
        return getNextDemotionRole(target.role, ascendingRoles) != null;
    }

    public boolean canKick(TeamMember target) {
        if (target == null || this.uuid.equals(target.uuid) || !hasPermission(RolePermission.MANAGE_MEMBERS)) {
            return false;
        }
        return target.role != null && !target.role.isLeader() && this.isHigherThan(target);
    }

    /**
     * Returns the next higher non-leader role relative to {@code current} from an ascending-sorted role list.
     */
    public static Role getNextPromotionRole(Role current, List<Role> ascendingRoles) {
        if (current == null || current.isLeader() || ascendingRoles == null) {
            return null;
        }
        Role candidate = null;
        for (Role r : ascendingRoles) {
            if (r.isLeader()) {
                continue;
            }
            if (r.getPriority() > current.getPriority()) {
                if (candidate == null || r.getPriority() < candidate.getPriority()) {
                    candidate = r;
                }
            }
        }
        return candidate;
    }

    /**
     * Returns the next lower non-leader role relative to {@code current}.
     */
    public static Role getNextDemotionRole(Role current, List<Role> ascendingRoles) {
        if (current == null || current.isLeader() || ascendingRoles == null) {
            return null;
        }
        Role candidate = null;
        for (Role r : ascendingRoles) {
            if (r.isLeader()) {
                continue;
            }
            if (r.getPriority() < current.getPriority()) {
                if (candidate == null || r.getPriority() > candidate.getPriority()) {
                    candidate = r;
                }
            }
        }
        return candidate;
    }
}
