package me.sochill.taz.gui.impl;

import me.sochill.taz.gui.AbstractMenu;
import me.sochill.taz.gui.GuiManager;
import me.sochill.taz.gui.MenuLayout;
import me.sochill.taz.model.Team;
import me.sochill.taz.util.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;

import java.util.Map;

/**
 * Team settings GUI (menu/settings-gui.yml) with pre-validated tag change,
 * dynamic friendly fire wool toggle, silent refresh, and admin inspect mode.
 */
public final class SettingsGui extends AbstractMenu {

    private final Team team;
    private final boolean adminMode;

    public SettingsGui(GuiManager guiManager, MenuLayout layout, Player viewer, Team team, boolean adminMode) {
        super(guiManager, layout, viewer);
        this.team = team;
        this.adminMode = adminMode;
    }

    @Override
    protected void populate(Inventory inv, MenuLayout.Grid grid) {
        boolean ff = team.isFriendlyFireEnabled();
        String toggleWord = ff
                ? layout.getStringValue("toggle-off-word", "disable")
                : layout.getStringValue("toggle-on-word", "enable");
        String toggleMat = ff
                ? layout.getStringValue("toggle-on-material", "GREEN_WOOL")
                : layout.getStringValue("toggle-off-material", "RED_WOOL");

        for (Map.Entry<Integer, Character> entry : grid.slotSymbols().entrySet()) {
            MenuLayout.MenuItemDef def = layout.getItemBySymbol(entry.getValue());
            if (def == null) continue;
            if ("friendly-fire".equals(def.key())) {
                inv.setItem(entry.getKey(), new ItemBuilder(ItemBuilder.resolveMaterial(toggleMat, Material.GREEN_WOOL))
                        .name(applyText(def.name(), "%toggle%", toggleWord, "%team_tag%", team.getTag()))
                        .lore(replaceLore(def.lore(), "%toggle%", toggleWord, "%team_tag%", team.getTag()))
                        .customModelData(def.customModelData())
                        .hideFlags()
                        .build());
            } else {
                inv.setItem(entry.getKey(), buildItem(def, "%team_tag%", team.getTag(), "%toggle%", toggleWord));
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
            case "go_back" -> guiManager.openTeamMenu(viewer, team, adminMode, true);
            case "open_color" -> guiManager.openColorMenu(viewer, team, 0, adminMode, true);
            case "friendly_fire" -> {
                guiManager.getTeamManager().toggleFriendlyFire(viewer, team, adminMode);
                guiManager.openSettingsMenu(viewer, team, adminMode, false);
            }
            case "settag" -> {
                if (!guiManager.getTeamManager().canStartTagChange(viewer, team, adminMode)) {
                    return;
                }
                viewer.closeInventory();
                guiManager.getLanguage().send(viewer, "info-chat-team-tag",
                        "%max%", String.valueOf(guiManager.getSettings().getTeamTagMaxLength()));
                guiManager.getChatInput().awaitInput(viewer, newTag -> {
                    if (!guiManager.getTeamManager().validateTag(viewer, newTag, team.getTag())) {
                        return;
                    }
                    String reason = guiManager.getConfirmReason("set-tag-reason", "Set tag: %tag%", "%tag%", newTag);
                    guiManager.openConfirmMenu(viewer, reason, () -> {
                        guiManager.getTeamManager().changeTag(viewer, team, newTag, adminMode);
                        guiManager.openSettingsMenu(viewer, team, adminMode, false);
                    }, () -> guiManager.openSettingsMenu(viewer, team, adminMode, false));
                });
            }
            default -> {}
        }
    }
}
