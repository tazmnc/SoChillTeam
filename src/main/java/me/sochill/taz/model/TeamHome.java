package me.sochill.taz.model;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

/**
 * Serializable team home entry. Stores world name so worlds loaded later or missing worlds are handled safely.
 */
public record TeamHome(String name, String worldName, double x, double y, double z, float yaw, float pitch) {

    public Location toLocation() {
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            return null;
        }
        return new Location(world, x, y, z, yaw, pitch);
    }

    public static TeamHome fromLocation(String name, Location loc) {
        return new TeamHome(
                name,
                loc.getWorld() != null ? loc.getWorld().getName() : "world",
                loc.getX(),
                loc.getY(),
                loc.getZ(),
                loc.getYaw(),
                loc.getPitch()
        );
    }
}
