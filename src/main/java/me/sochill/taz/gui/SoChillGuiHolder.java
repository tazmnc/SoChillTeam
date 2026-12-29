package me.sochill.taz.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * InventoryHolder tying an open Bukkit Inventory back to its AbstractMenu controller.
 */
public final class SoChillGuiHolder implements InventoryHolder {

    private final AbstractMenu menu;
    private final UUID viewerUuid;
    private Inventory inventory;

    public SoChillGuiHolder(AbstractMenu menu, UUID viewerUuid) {
        this.menu = menu;
        this.viewerUuid = viewerUuid;
    }

    public AbstractMenu getMenu() {
        return menu;
    }

    public UUID getViewerUuid() {
        return viewerUuid;
    }

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
