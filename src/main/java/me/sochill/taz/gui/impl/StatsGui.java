package me.sochill.taz.gui.impl;

import me.sochill.taz.gui.AbstractMenu;
import me.sochill.taz.gui.GuiManager;
import me.sochill.taz.gui.MenuLayout;
import me.sochill.taz.model.Team;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;

import java.util.Set;

/**
 * Team statistics category selector GUI (menu/stats-gui.yml) with admin inspect mode.
 */
public final class StatsGui extends AbstractMenu {

    private static final Set<String> VALID_CATEGORIES = Set.of(
            "kills", "deaths", "mobs_killed", "blocks_broken", "blocks_placed", "money", "playtime", "level"
    );

    private final Team team;
    private final boolean adminMode;

    public StatsGui(GuiManager guiManager, MenuLayout layout, Player viewer, Team team, boolean adminMode) {
        super(guiManager, layout, viewer);
        this.team = team;
        this.adminMode = adminMode;
    }

    @Override
    protected void populate(Inventory inv, MenuLayout.Grid grid) {
        renderStaticItems(inv, grid, "%team_tag%", team.getTag());
    }

    @Override
    public void onClick(InventoryClickEvent event) {
        MenuLayout.MenuItemDef def = itemDefAt(event.getRawSlot());
        if (def == null) return;
        String action = def.resolveAction(event.getClick());
        if (action == null) return;
        playClick();
        if ("go_back".equals(action)) {
            guiManager.openTeamMenu(viewer, team, adminMode, true);
        } else if (VALID_CATEGORIES.contains(action)) {
            guiManager.openPlayerStatsMenu(viewer, team, action, 0, adminMode, true);
        }
    }
}
