package me.sochill.taz.gui.impl;

import me.sochill.taz.gui.AbstractMenu;
import me.sochill.taz.gui.GuiManager;
import me.sochill.taz.gui.MenuLayout;
import me.sochill.taz.util.ColorUtils;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;

/**
 * 5-slot Hopper confirmation dialog GUI (menu/confirm-gui.yml).
 */
public final class ConfirmGui extends AbstractMenu {

    private final String reason;
    private final Runnable onConfirm;
    private final Runnable onCancel;

    public ConfirmGui(GuiManager guiManager, MenuLayout layout, Player viewer,
                      String reason, Runnable onConfirm, Runnable onCancel) {
        super(guiManager, layout, viewer);
        this.reason = reason == null ? "" : reason;
        this.onConfirm = onConfirm;
        this.onCancel = onCancel;
    }

    @Override
    protected String formatTitle() {
        return ColorUtils.replacePlaceholders(layout.getTitle(), "%reason%", reason);
    }

    @Override
    protected void populate(Inventory inv, MenuLayout.Grid grid) {
        renderStaticItems(inv, grid, "%reason%", reason);
    }

    @Override
    public void onClick(InventoryClickEvent event) {
        MenuLayout.MenuItemDef def = itemDefAt(event.getRawSlot());
        if (def == null) return;
        String action = def.resolveAction(event.getClick());
        if (action == null) return;
        playClick();
        if ("confirm".equals(action)) {
            if (onConfirm != null) {
                onConfirm.run();
            } else {
                viewer.closeInventory();
            }
        } else if ("cancel".equals(action)) {
            if (onCancel != null) {
                onCancel.run();
            } else {
                viewer.closeInventory();
            }
        }
    }
}
