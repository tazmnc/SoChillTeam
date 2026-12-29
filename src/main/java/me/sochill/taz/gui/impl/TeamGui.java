package me.sochill.taz.gui.impl;

import me.sochill.taz.gui.AbstractMenu;
import me.sochill.taz.gui.GuiManager;
import me.sochill.taz.gui.MenuLayout;
import me.sochill.taz.util.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;

import java.util.List;
import java.util.Map;

/**
 * Main team menu (menu/team-gui.yml). Switches between disposition (in team) and
 * disposition-alternative (no team).
 */
public final class TeamGui extends AbstractMenu {

    private final boolean hasTeam;

    public TeamGui(GuiManager guiManager, MenuLayout layout, Player viewer) {
        super(guiManager, layout, viewer);
        this.hasTeam = guiManager.getTeamManager().hasTeam(viewer);
    }

    @Override
    protected MenuLayout.Grid activeGrid() {
        if (!hasTeam && layout.getAlternativeGrid() != null) {
            return layout.getAlternativeGrid();
        }
        return layout.getPrimaryGrid();
    }

    @Override
    protected void populate(Inventory inv, MenuLayout.Grid grid) {
        String createLeaveTitle = hasTeam
                ? layout.getStringValue("leave-team-title", "&e&lLEAVE TEAM")
                : layout.getStringValue("create-team-title", "&e&lCREATE TEAM");
        String createLeaveMat = hasTeam
                ? layout.getStringValue("leave-team-material", "DARK_OAK_DOOR")
                : layout.getStringValue("create-team-material", "GREEN_BED");
        List<String> createLeaveLore = hasTeam
                ? layout.getStringListValue("leave-team-lore")
                : layout.getStringListValue("create-team-lore");

        for (Map.Entry<Integer, Character> entry : grid.slotSymbols().entrySet()) {
            MenuLayout.MenuItemDef def = layout.getItemBySymbol(entry.getValue());
            if (def == null) continue;
            if ("create-team".equals(def.key())) {
                inv.setItem(entry.getKey(), new ItemBuilder(ItemBuilder.resolveMaterial(createLeaveMat, Material.GREEN_BED))
                        .name(createLeaveTitle)
                        .lore(createLeaveLore)
                        .customModelData(def.customModelData())
                        .hideFlags()
                        .build());
            } else {
                inv.setItem(entry.getKey(), buildItem(def));
            }
        }
    }

    @Override
    public void onClick(InventoryClickEvent event) {
        MenuLayout.MenuItemDef def = itemDefAt(event.getRawSlot());
        if (def == null) return;
        String action = def.resolveAction(event.getClick());
        if (action == null) return;
        playClick();

        switch (action) {
            case "create_or_leave_team" -> {
                if (hasTeam) {
                    String reason = guiManager.getConfirmReason("leave-reason", "Quit your team");
                    guiManager.openConfirmMenu(viewer, reason, () -> {
                        viewer.closeInventory();
                        guiManager.getTeamManager().leaveOrDisband(viewer);
                    }, () -> guiManager.openTeamMenu(viewer));
                } else {
                    if (!guiManager.getTeamManager().canStartTeamCreation(viewer)) {
                        return;
                    }
                    String reason = guiManager.getConfirmReason("create-reason", "Create new team");
                    guiManager.openConfirmMenu(viewer, reason, () -> {
                        viewer.closeInventory();
                        guiManager.getLanguage().send(viewer, "info-chat-team-tag",
                                "%max%", String.valueOf(guiManager.getSettings().getTeamTagMaxLength()));
                        guiManager.getChatInput().awaitInput(viewer, tag -> {
                            if (guiManager.getTeamManager().createTeam(viewer, tag)) {
                                guiManager.openTeamMenu(viewer);
                            }
                        });
                    }, () -> guiManager.openTeamMenu(viewer));
                }
            }
            case "show_invites" -> guiManager.openMailboxMenu(viewer, 0);
            case "show_stats" -> guiManager.openStatsMenu(viewer);
            case "open_home_menu" -> guiManager.openHomeMenu(viewer, 0);
            case "show_team_enderchest" -> guiManager.openEnderchest(viewer);
            case "show_members" -> guiManager.openMembersMenu(viewer, 0);
            case "open_team_bank" -> guiManager.openBankMenu(viewer);
            case "show_allies" -> guiManager.openAlliesMenu(viewer, 0);
            case "open_settings" -> guiManager.openSettingsMenu(viewer);
            default -> {}
        }
    }
}
