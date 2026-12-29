package me.sochill.taz.model;

/**
 * Configurable team color option shown in color-gui.yml.
 */
public record TeamColor(String key, String name, String material, String color, String permission) {

    public boolean requiresPermission() {
        return permission != null && !permission.isBlank();
    }
}
