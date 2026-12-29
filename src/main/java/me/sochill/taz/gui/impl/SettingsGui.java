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

import java.util.Map;

/**
 * Team settings GUI (menu/settings-gui.yml) with tag change, color picker, and friendly fire toggle.
 */
public final class SettingsGui extends AbstractMenu {

    private final Team team;

    public SettingsGui(GuiManager guiManager, MenuLayout layout, Player viewer, Team team) {
        super(guiManager, layout, viewer);
        this.team = team;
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
                        .name(ColorUtils.replacePlaceholders(def.name(), "%toggle%", toggleWord, "%team_tag%", team.getTag()))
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
            case "go_back" -> guiManager.openTeamMenu(viewer);
            case "open_color" -> guiManager.openColorMenu(viewer, 0);
            case "friendly_fire" -> {
                guiManager.getTeamManager().toggleFriendlyFire(viewer, team);
                guiManager.openSettingsMenu(viewer);
            }
            case "settag" -> {
                if (!team.isOwner(viewer.getUniqueId())) {
                    guiManager.getLanguage().send(viewer, "error-not-owner");
                    guiManager.getSounds().play(viewer, "error");
                    return;
                }
                viewer.closeInventory();
                guiManager.getLanguage().send(viewer, "info-chat-team-tag",
                        "%max%", String.valueOf(guiManager.getSettings().getTeamTagMaxLength()));
                guiManager.getChatInput().awaitInput(viewer, newTag -> {
                    String reason = guiManager.getConfirmReason("set-tag-reason", "Set tag: %tag%", "%tag%", newTag);
                    guiManager.openConfirmMenu(viewer, reason, () -> {
                        guiManager.getTeamManager().changeTag(viewer, team, newTag);
                        guiManager.openSettingsMenu(viewer);
                    }, () -> guiManager.openSettingsMenu(viewer));
                });
            }
            default -> {}
        }
    }
}
