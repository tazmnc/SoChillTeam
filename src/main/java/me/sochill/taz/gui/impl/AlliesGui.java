package me.sochill.taz.gui.impl;

import me.sochill.taz.api.enums.RolePermission;
import me.sochill.taz.gui.AbstractMenu;
import me.sochill.taz.gui.GuiManager;
import me.sochill.taz.gui.MenuLayout;
import me.sochill.taz.model.Team;
import me.sochill.taz.model.TeamMember;
import me.sochill.taz.util.ColorUtils;
import me.sochill.taz.util.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Paginated alliances management GUI (menu/allies-gui.yml).
 */
public final class AlliesGui extends AbstractMenu {

    private final Team team;
    private final int page;
    private final List<Team> allies = new ArrayList<>();
    private final int maxPages;
    private final boolean canManage;
    private final int maxAllies;
    private final Map<Integer, Team> slotToAlly = new HashMap<>();
    private final Map<Integer, Boolean> inviteSlots = new HashMap<>();

    public AlliesGui(GuiManager guiManager, MenuLayout layout, Player viewer, Team team, int page) {
        super(guiManager, layout, viewer);
        this.team = team;
        for (UUID allyId : team.getAllies()) {
            guiManager.getTeamManager().getTeam(allyId).ifPresent(allies::add);
        }
        TeamMember viewerMember = team.getMember(viewer.getUniqueId());
        this.canManage = viewerMember != null && viewerMember.hasPermission(RolePermission.MANAGE_ALLIANCE);
        this.maxAllies = guiManager.getTeamManager().getMaxAllies(viewer);
        int perPage = Math.max(1, layout.getPrimaryGrid().contentSlots().size());
        int totalDisplaySlots = Math.max(allies.size(), maxAllies);
        this.maxPages = totalPages(totalDisplaySlots, perPage);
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
        slotToAlly.clear();
        inviteSlots.clear();

        for (Map.Entry<Integer, Character> entry : grid.slotSymbols().entrySet()) {
            MenuLayout.MenuItemDef def = layout.getItemBySymbol(entry.getValue());
            if (def == null) continue;
            if ("owner".equals(def.key())) {
                inv.setItem(entry.getKey(), new ItemBuilder(ItemBuilder.resolveMaterial(def.material(), Material.PLAYER_HEAD))
                        .name(ColorUtils.replacePlaceholders(def.name(), "%team%", team.getTag()))
                        .lore(replaceLore(def.lore(), "%team%", team.getTag()))
                        .skullOwner(team.getOwnerUuid())
                        .hideFlags()
                        .build());
            } else {
                inv.setItem(entry.getKey(), buildItem(def));
            }
        }

        List<Integer> slots = grid.contentSlots();
        int start = page * slots.size();

        String normalName = layout.getStringValue("ally-item-name", "&b%team%");
        String normalMat = layout.getStringValue("ally-item-material", "PLAYER_HEAD");
        String variantName = layout.getStringValue("ally-item-variant-name", "&a%team%");
        String variantMat = layout.getStringValue("ally-item-variant-material", "PLAYER_HEAD");
        List<String> variantLore = layout.getStringListValue("ally-item-variant-lore");

        String emptyName = layout.getStringValue("empty-slot-name", "&a&lClick to invite ally!");
        String emptyMat = layout.getStringValue("empty-slot-material", "GREEN_STAINED_GLASS_PANE");

        for (int i = 0; i < slots.size(); i++) {
            int slot = slots.get(i);
            int idx = start + i;
            if (idx < allies.size()) {
                Team ally = allies.get(idx);
                slotToAlly.put(slot, ally);
                if (canManage) {
                    inv.setItem(slot, new ItemBuilder(ItemBuilder.resolveMaterial(variantMat, Material.PLAYER_HEAD))
                            .name(ColorUtils.replacePlaceholders(variantName, "%team%", ally.getTag()))
                            .lore(replaceLore(variantLore, "%team%", ally.getTag()))
                            .skullOwner(ally.getOwnerUuid())
                            .hideFlags()
                            .build());
                } else {
                    inv.setItem(slot, new ItemBuilder(ItemBuilder.resolveMaterial(normalMat, Material.PLAYER_HEAD))
                            .name(ColorUtils.replacePlaceholders(normalName, "%team%", ally.getTag()))
                            .skullOwner(ally.getOwnerUuid())
                            .hideFlags()
                            .build());
                }
            } else if (idx < maxAllies && canManage) {
                inviteSlots.put(slot, Boolean.TRUE);
                inv.setItem(slot, new ItemBuilder(ItemBuilder.resolveMaterial(emptyMat, Material.GREEN_STAINED_GLASS_PANE))
                        .name(emptyName)
                        .hideFlags()
                        .build());
            }
        }
    }

    @Override
    public void onClick(InventoryClickEvent event) {
        int slot = event.getRawSlot();
        MenuLayout.MenuItemDef def = itemDefAt(slot);
        if (def != null) {
            String action = def.resolveAction(event.getClick());
            if (action == null) return;
            playClick();
            switch (action) {
                case "go_back" -> guiManager.openTeamMenu(viewer);
                case "to_next_page" -> {
                    if (page + 1 < maxPages) guiManager.openAlliesMenu(viewer, page + 1);
                }
                case "to_previous_page" -> {
                    if (page > 0) guiManager.openAlliesMenu(viewer, page - 1);
                }
                default -> {}
            }
            return;
        }

        if (inviteSlots.containsKey(slot)) {
            playClick();
            viewer.closeInventory();
            guiManager.getLanguage().send(viewer, "info-chat-add-ally");
            guiManager.getChatInput().awaitInput(viewer, targetName -> guiManager.getTeamManager().sendAllyInvite(viewer, targetName));
            return;
        }

        Team ally = slotToAlly.get(slot);
        if (ally != null && canManage && event.getClick() == ClickType.RIGHT) {
            playClick();
            String reason = guiManager.getConfirmReason("delete-ally", "Break alliance?");
            guiManager.openConfirmMenu(viewer, reason, () -> {
                guiManager.getTeamManager().removeAlly(viewer, team, ally);
                guiManager.openAlliesMenu(viewer, page);
            }, () -> guiManager.openAlliesMenu(viewer, page));
        }
    }
}
