package me.sochill.taz.gui.impl;

import me.sochill.taz.gui.AbstractMenu;
import me.sochill.taz.gui.GuiManager;
import me.sochill.taz.gui.MenuLayout;
import me.sochill.taz.model.Team;
import me.sochill.taz.model.TeamColor;
import me.sochill.taz.util.ColorUtils;
import me.sochill.taz.util.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Paginated team color selector GUI (menu/color-gui.yml) with pagination blanking,
 * silent refresh, and admin inspect mode.
 */
public final class ColorGui extends AbstractMenu {

    private final Team team;
    private final List<TeamColor> colors;
    private final int maxPages;
    private final int page;
    private final boolean adminMode;
    private final Map<Integer, TeamColor> slotToColor = new HashMap<>();

    public ColorGui(GuiManager guiManager, MenuLayout layout, Player viewer, Team team, int page, boolean adminMode) {
        super(guiManager, layout, viewer);
        this.team = team;
        this.adminMode = adminMode;
        this.colors = guiManager.getSettings().getColors();
        int perPage = Math.max(1, layout.getPrimaryGrid().contentSlots().size());
        this.maxPages = totalPages(colors.size(), perPage);
        this.page = Math.max(0, Math.min(page, this.maxPages - 1));
    }

    @Override
    protected String formatTitle() {
        return ColorUtils.replacePlaceholders(layout.getTitle(),
                "%page%", String.valueOf(page + 1),
                "%total%", String.valueOf(maxPages));
    }

    @Override
    protected void populate(Inventory inv, MenuLayout.Grid grid) {
        slotToColor.clear();
        renderStaticItemsPaginated(inv, grid, page, maxPages);

        String itemName = layout.getStringValue("color-item-name", "%color%&l%name%");
        List<String> availableLore = layout.getStringListValue("color-item-lore");
        List<String> selectedLore = layout.getStringListValue("color-item-selected-lore");
        List<String> lockedLore = layout.getStringListValue("color-item-locked-lore");

        List<Integer> slots = grid.contentSlots();
        int start = page * slots.size();
        for (int i = 0; i < slots.size(); i++) {
            int idx = start + i;
            if (idx >= colors.size()) break;
            TeamColor color = colors.get(idx);
            int slot = slots.get(i);
            slotToColor.put(slot, color);

            boolean selected = color.key().equalsIgnoreCase(team.getColorKey());
            boolean locked = !adminMode && color.requiresPermission() && !viewer.hasPermission(color.permission());
            List<String> lore = selected ? selectedLore : (locked ? lockedLore : availableLore);

            inv.setItem(slot, new ItemBuilder(ItemBuilder.resolveMaterial(color.material(), Material.WHITE_WOOL))
                    .name(applyText(itemName, "%color%", color.color(), "%name%", color.name()))
                    .lore(replaceLore(lore, "%color%", color.color(), "%name%", color.name()))
                    .glow(selected)
                    .hideFlags()
                    .build());
        }
    }

    @Override
    public void onClick(InventoryClickEvent event) {
        int slot = event.getRawSlot();
        MenuLayout.MenuItemDef def = itemDefAt(slot);
        if (def != null) {
            if (isPrevPageItem(def) && page <= 0) return;
            if (isNextPageItem(def) && page + 1 >= maxPages) return;
            String action = def.resolveAction(event.getClick());
            if (action == null) return;
            playClick();
            switch (action) {
                case "go_back" -> guiManager.openSettingsMenu(viewer, team, adminMode, true);
                case "to_next_page" -> {
                    if (page + 1 < maxPages) guiManager.openColorMenu(viewer, team, page + 1, adminMode, false);
                }
                case "to_previous_page" -> {
                    if (page > 0) guiManager.openColorMenu(viewer, team, page - 1, adminMode, false);
                }
                default -> {}
            }
            return;
        }

        TeamColor chosen = slotToColor.get(slot);
        if (chosen == null) return;
        playClick();
        guiManager.getTeamManager().changeColor(viewer, team, chosen, adminMode);
        guiManager.openColorMenu(viewer, team, page, adminMode, false);
    }
}
