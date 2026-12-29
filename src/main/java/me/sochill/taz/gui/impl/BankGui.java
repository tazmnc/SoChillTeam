package me.sochill.taz.gui.impl;

import me.sochill.taz.gui.AbstractMenu;
import me.sochill.taz.gui.GuiManager;
import me.sochill.taz.gui.MenuLayout;
import me.sochill.taz.model.Team;
import me.sochill.taz.util.ColorUtils;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;

import java.util.Map;

/**
 * Team bank deposit/withdraw GUI (menu/bank-gui.yml) with silent refresh and admin inspect mode.
 */
public final class BankGui extends AbstractMenu {

    private static final Map<String, Double> AMOUNTS = Map.ofEntries(
            Map.entry("add_1", 1.0),
            Map.entry("add_10", 10.0),
            Map.entry("add_100", 100.0),
            Map.entry("add_1000", 1_000.0),
            Map.entry("add_10k", 10_000.0),
            Map.entry("add_100k", 100_000.0),
            Map.entry("add_1m", 1_000_000.0),
            Map.entry("take_1", -1.0),
            Map.entry("take_10", -10.0),
            Map.entry("take_100", -100.0),
            Map.entry("take_1000", -1_000.0),
            Map.entry("take_10k", -10_000.0),
            Map.entry("take_100k", -100_000.0),
            Map.entry("take_1m", -1_000_000.0)
    );

    private final Team team;
    private final boolean adminMode;

    public BankGui(GuiManager guiManager, MenuLayout layout, Player viewer, Team team, boolean adminMode) {
        super(guiManager, layout, viewer);
        this.team = team;
        this.adminMode = adminMode;
    }

    @Override
    protected String formatTitle() {
        return ColorUtils.replacePlaceholders(layout.getTitle(),
                "%money%", guiManager.getSettings().formatMoney(team.getBankBalance()));
    }

    @Override
    protected void populate(Inventory inv, MenuLayout.Grid grid) {
        renderStaticItems(inv, grid, "%money%", guiManager.getSettings().formatMoney(team.getBankBalance()));
    }

    @Override
    public void onClick(InventoryClickEvent event) {
        MenuLayout.MenuItemDef def = itemDefAt(event.getRawSlot());
        if (def == null) return;
        String action = def.resolveAction(event.getClick());
        if (action == null) return;
        playClick();

        switch (action) {
            case "go_back" -> guiManager.openTeamMenu(viewer, team, adminMode, true);
            case "explain" -> guiManager.getLanguage().send(viewer, "info-bank-explain");
            default -> {
                Double delta = AMOUNTS.get(action);
                if (delta == null) return;
                if (delta > 0) {
                    guiManager.getTeamManager().depositBank(viewer, team, delta, adminMode);
                } else {
                    guiManager.getTeamManager().withdrawBank(viewer, team, -delta, adminMode);
                }
                guiManager.openBankMenu(viewer, team, adminMode, false);
            }
        }
    }
}
