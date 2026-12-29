package me.sochill.taz.gui.impl;

import me.sochill.taz.gui.AbstractMenu;
import me.sochill.taz.gui.GuiManager;
import me.sochill.taz.gui.MenuLayout;
import me.sochill.taz.model.Team;
import me.sochill.taz.util.ColorUtils;
import me.sochill.taz.util.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;

import java.util.List;
import java.util.Map;

/**
 * Main team menu (menu/team-gui.yml). Switches between disposition (in team / admin inspect)
 * and disposition-alternative (no team).
 */
public final class TeamGui extends AbstractMenu {

    private final Team targetTeam;
    private final boolean adminMode;
    private final boolean showTeamLayout;

    public TeamGui(GuiManager guiManager, MenuLayout layout, Player viewer) {
        this(guiManager, layout, viewer, guiManager.getTeamManager().getTeamByPlayer(viewer).orElse(null), false);
    }

    public TeamGui(GuiManager guiManager, MenuLayout layout, Player viewer, Team targetTeam, boolean adminMode) {
        super(guiManager, layout, viewer);
        this.targetTeam = targetTeam;
        this.adminMode = adminMode;
        this.showTeamLayout = adminMode || targetTeam != null;
    }

    @Override
    protected MenuLayout.Grid activeGrid() {
        if (!showTeamLayout && layout.getAlternativeGrid() != null) {
            return layout.getAlternativeGrid();
        }
        return layout.getPrimaryGrid();
    }

    @Override
    protected void populate(Inventory inv, MenuLayout.Grid grid) {
        String createLeaveTitle = showTeamLayout
                ? layout.getStringValue("leave-team-title", "&e&lLEAVE TEAM")
                : layout.getStringValue("create-team-title", "&e&lCREATE TEAM");
        String createLeaveMat = showTeamLayout
                ? layout.getStringValue("leave-team-material", "DARK_OAK_DOOR")
                : layout.getStringValue("create-team-material", "GREEN_BED");
        List<String> createLeaveLore = showTeamLayout
                ? layout.getStringListValue("leave-team-lore")
                : layout.getStringListValue("create-team-lore");

        for (Map.Entry<Integer, Character> entry : grid.slotSymbols().entrySet()) {
            MenuLayout.MenuItemDef def = layout.getItemBySymbol(entry.getValue());
            if (def == null) continue;
            if ("create-team".equals(def.key())) {
                String nameTemplate = (def.name() == null || def.name().isBlank()) ? "%title%" : def.name();
                String resolvedName = applyText(ColorUtils.replacePlaceholders(nameTemplate, "%title%", createLeaveTitle));
                List<String> resolvedLore = replaceLore(createLeaveLore);
                inv.setItem(entry.getKey(), new ItemBuilder(ItemBuilder.resolveMaterial(createLeaveMat, Material.GREEN_BED))
                        .name(resolvedName)
                        .lore(resolvedLore)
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
                if (adminMode) {
                    guiManager.getLanguage().send(viewer, "info-use-disband-command");
                    guiManager.getSounds().play(viewer, "error");
                    return;
                }
                if (showTeamLayout) {
                    String reason = guiManager.getConfirmReason("leave-reason", "Quit your team");
                    guiManager.openConfirmMenu(viewer, reason, () -> {
                        viewer.closeInventory();
                        guiManager.getTeamManager().leaveOrDisband(viewer);
                    }, () -> guiManager.openTeamMenu(viewer));
                } else {
                    if (!guiManager.getTeamManager().canStartTeamCreation(viewer)) {
                        return;
                    }
                    viewer.closeInventory();
                    guiManager.getLanguage().send(viewer, "info-chat-team-tag",
                            "%max%", String.valueOf(guiManager.getSettings().getTeamTagMaxLength()));
                    guiManager.getChatInput().awaitInput(viewer, tag -> {
                        if (!guiManager.getTeamManager().validateTag(viewer, tag, null)) {
                            return;
                        }
                        String reason = guiManager.getConfirmReason("create-reason", "Create new team");
                        guiManager.openConfirmMenu(viewer, reason, () -> {
                            if (guiManager.getTeamManager().createTeam(viewer, tag)) {
                                viewer.closeInventory();
                            }
                        }, () -> {
                            guiManager.getLanguage().send(viewer, "info-cancelled");
                            guiManager.openTeamMenu(viewer);
                        });
                    });
                }
            }
            case "show_invites" -> {
                if (!adminMode) {
                    guiManager.openMailboxMenu(viewer, 0, true);
                }
            }
            case "show_stats" -> guiManager.openStatsMenu(viewer, targetTeam, adminMode, true);
            case "open_home_menu" -> guiManager.openHomeMenu(viewer, targetTeam, 0, adminMode, true);
            case "show_team_enderchest" -> guiManager.openEnderchest(viewer, targetTeam, adminMode);
            case "show_members" -> guiManager.openMembersMenu(viewer, targetTeam, 0, adminMode, true);
            case "open_team_bank" -> guiManager.openBankMenu(viewer, targetTeam, adminMode, true);
            case "show_allies" -> guiManager.openAlliesMenu(viewer, targetTeam, 0, adminMode, true);
            case "open_settings" -> guiManager.openSettingsMenu(viewer, targetTeam, adminMode, true);
            default -> {}
        }
    }
}
