package me.sochill.taz.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * InventoryHolder for shared Team Enderchest inventories.
 */
public final class TeamEnderchestHolder implements InventoryHolder {

    private final UUID teamUuid;
    private Inventory inventory;

    public TeamEnderchestHolder(UUID teamUuid) {
        this.teamUuid = teamUuid;
    }

    public UUID getTeamUuid() {
        return teamUuid;
    }

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
