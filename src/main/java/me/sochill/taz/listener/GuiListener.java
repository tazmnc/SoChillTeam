package me.sochill.taz.listener;

import me.sochill.taz.gui.SoChillGuiHolder;
import me.sochill.taz.gui.TeamEnderchestHolder;
import me.sochill.taz.service.TeamManager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryHolder;

/**
 * Handles clicks/drags inside SoChillTeam GUIs and persists Team Endercests on close.
 */
public final class GuiListener implements Listener {

    private final TeamManager teamManager;

    public GuiListener(TeamManager teamManager) {
        this.teamManager = teamManager;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent event) {
        InventoryHolder topHolder = event.getView().getTopInventory().getHolder();
        if (topHolder instanceof SoChillGuiHolder guiHolder) {
            event.setCancelled(true);
            if (event.getRawSlot() >= 0 && event.getRawSlot() < event.getView().getTopInventory().getSize()) {
                guiHolder.getMenu().onClick(event);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof SoChillGuiHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent event) {
        InventoryHolder holder = event.getView().getTopInventory().getHolder();
        if (holder instanceof TeamEnderchestHolder ecHolder) {
            teamManager.saveEnderchestAsync(ecHolder.getTeamUuid());
        }
    }
}
