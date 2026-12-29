package me.sochill.taz.model;

import me.sochill.taz.api.enums.RolePermission;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * Team role definition. Priority -1 designates the Leader role (strictly highest).
 * Among non-leader roles, higher numeric priority outranks lower numeric priority.
 */
public final class Role {

    public static final int LEADER_PRIORITY = -1;

    private final String key;
    private final String name;
    private final int priority;
    private final Set<RolePermission> permissions;

    public Role(String key, String name, int priority, Set<RolePermission> permissions) {
        this.key = key;
        this.name = name;
        this.priority = priority;
        EnumSet<RolePermission> copy = EnumSet.noneOf(RolePermission.class);
        if (permissions != null) {
            copy.addAll(permissions);
        }
        this.permissions = Collections.unmodifiableSet(copy);
    }

    public String getKey() {
        return key;
    }

    public String getName() {
        return name;
    }

    public int getPriority() {
        return priority;
    }

    public boolean isLeader() {
        return priority == LEADER_PRIORITY;
    }

    public Set<RolePermission> getPermissions() {
        return permissions;
    }

    public boolean hasPermission(RolePermission permission) {
        return isLeader() || permissions.contains(permission);
    }

    /**
     * Effective comparable priority where Leader (-1) becomes Integer.MAX_VALUE.
     */
    public int getEffectivePriority() {
        return isLeader() ? Integer.MAX_VALUE : priority;
    }

    public boolean isHigherThan(Role other) {
        if (other == null) {
            return true;
        }
        return this.getEffectivePriority() > other.getEffectivePriority();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Role role)) return false;
        return priority == role.priority && Objects.equals(name, role.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, priority);
    }

    @Override
    public String toString() {
        return name;
    }
}
