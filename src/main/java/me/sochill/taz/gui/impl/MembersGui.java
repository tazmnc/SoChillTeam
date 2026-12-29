package me.sochill.taz.gui.impl;

import me.sochill.taz.api.enums.RolePermission;
import me.sochill.taz.gui.AbstractMenu;
import me.sochill.taz.gui.GuiManager;
import me.sochill.taz.gui.MenuLayout;
import me.sochill.taz.model.Role;
import me.sochill.taz.model.Team;
import me.sochill.taz.model.TeamMember;
import me.sochill.taz.util.ColorUtils;
import me.sochill.taz.util.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Paginated members management GUI (menu/members-gui.yml).
 */
public final class MembersGui extends AbstractMenu {

    private final Team team;
    private final int page;
    private final List<TeamMember> members;
    private final int maxPages;
    private final boolean canManage;
    private final Map<Integer, TeamMember> slotToMember = new HashMap<>();
    private final Map<Integer, Boolean> inviteSlots = new HashMap<>();

    public MembersGui(GuiManager guiManager, MenuLayout layout, Player viewer, Team team, int page) {
        super(guiManager, layout, viewer);
        this.team = team;
        this.members = team.getNonOwnerMembersSorted();
        int perPage = Math.max(1, layout.getPrimaryGrid().contentSlots().size());
        Player ownerOnline = Bukkit.getPlayer(team.getOwnerUuid());
        int maxMembers = guiManager.getTeamManager().getMaxMembers(ownerOnline != null ? ownerOnline : viewer);
        int totalDisplaySlots = Math.max(members.size(), Math.max(0, maxMembers - 1));
        this.maxPages = totalPages(totalDisplaySlots, perPage);
        this.page = Math.max(0, Math.min(page, this.maxPages - 1));
        TeamMember viewerMember = team.getMember(viewer.getUniqueId());
        this.canManage = viewerMember != null && viewerMember.hasPermission(RolePermission.MANAGE_MEMBERS);
    }

    @Override
    protected String formatTitle() {
        return ColorUtils.replacePlaceholders(layout.getTitle(),
                "%page%", String.valueOf(page + 1),
                "%total%", String.valueOf(maxPages));
    }

    @Override
    protected void populate(Inventory inv, MenuLayout.Grid grid) {
        slotToMember.clear();
        inviteSlots.clear();

        // Static items with special handling for owner head
        for (Map.Entry<Integer, Character> entry : grid.slotSymbols().entrySet()) {
            MenuLayout.MenuItemDef def = layout.getItemBySymbol(entry.getValue());
            if (def == null) continue;
            if ("owner".equals(def.key())) {
                String name = ColorUtils.replacePlaceholders(def.name(), "%player%", team.getOwnerName());
                inv.setItem(entry.getKey(), new ItemBuilder(ItemBuilder.resolveMaterial(def.material(), Material.PLAYER_HEAD))
                        .name(name)
                        .lore(def.lore())
                        .skullOwner(team.getOwnerUuid())
                        .hideFlags()
                        .build());
            } else {
                inv.setItem(entry.getKey(), buildItem(def));
            }
        }

        List<Integer> slots = grid.contentSlots();
        int start = page * slots.size();
        Player ownerOnline = Bukkit.getPlayer(team.getOwnerUuid());
        int maxNonOwner = Math.max(0, guiManager.getTeamManager().getMaxMembers(ownerOnline != null ? ownerOnline : viewer) - 1);

        String normalName = layout.getStringValue("member-item-name", "&b%player% &8(&7%role%&8)");
        String normalMat = layout.getStringValue("member-item-material", "PLAYER_HEAD");
        String variantName = layout.getStringValue("member-item-variant-name", "&a%player%");
        String variantMat = layout.getStringValue("member-item-variant-material", "PLAYER_HEAD");
        List<String> variantLore = layout.getStringListValue("member-item-variant-lore");

        String emptyName = layout.getStringValue("empty-slot-name", "&a&lClick to invite !");
        String emptyMat = layout.getStringValue("empty-slot-material", "GREEN_STAINED_GLASS_PANE");

        TeamMember viewerMember = team.getMember(viewer.getUniqueId());
        List<Role> ascRoles = guiManager.getSettings().getAscendingRoles();

        for (int i = 0; i < slots.size(); i++) {
            int slot = slots.get(i);
            int idx = start + i;
            if (idx < members.size()) {
                TeamMember member = members.get(idx);
                slotToMember.put(slot, member);
                String roleName = member.getRole() != null ? member.getRole().getName() : "Member";
                boolean showVariant = canManage && viewerMember != null && !member.getUuid().equals(viewer.getUniqueId())
                        && viewerMember.isHigherThan(member);
                if (showVariant) {
                    Role promo = TeamMember.getNextPromotionRole(member.getRole(), ascRoles);
                    Role demo = TeamMember.getNextDemotionRole(member.getRole(), ascRoles);
                    String promoLabel = (promo != null && (viewerMember.getRole().isLeader() || viewerMember.getRole().isHigherThan(promo)))
                            ? promo.getName() : "Max";
                    String demoLabel = demo != null ? demo.getName() : "Min";
                    inv.setItem(slot, new ItemBuilder(ItemBuilder.resolveMaterial(variantMat, Material.PLAYER_HEAD))
                            .name(ColorUtils.replacePlaceholders(variantName, "%player%", member.getUsername(), "%role%", roleName))
                            .lore(replaceLore(variantLore,
                                    "%player%", member.getUsername(),
                                    "%role%", roleName,
                                    "%promote_role%", promoLabel,
                                    "%demote_role%", demoLabel))
                            .skullOwner(member.getUuid())
                            .hideFlags()
                            .build());
                } else {
                    inv.setItem(slot, new ItemBuilder(ItemBuilder.resolveMaterial(normalMat, Material.PLAYER_HEAD))
                            .name(ColorUtils.replacePlaceholders(normalName, "%player%", member.getUsername(), "%role%", roleName))
                            .skullOwner(member.getUuid())
                            .hideFlags()
                            .build());
                }
            } else if (idx < maxNonOwner && canManage) {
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
                    if (page + 1 < maxPages) guiManager.openMembersMenu(viewer, page + 1);
                }
                case "to_previous_page" -> {
                    if (page > 0) guiManager.openMembersMenu(viewer, page - 1);
                }
                default -> {}
            }
            return;
        }

        if (inviteSlots.containsKey(slot)) {
            playClick();
            viewer.closeInventory();
            guiManager.getLanguage().send(viewer, "info-invite-player");
            guiManager.getChatInput().awaitInput(viewer, targetName -> guiManager.getTeamManager().invitePlayer(viewer, targetName));
            return;
        }

        TeamMember target = slotToMember.get(slot);
        if (target == null || !canManage) {
            return;
        }
        ClickType click = event.getClick();
        playClick();
        if (click == ClickType.SHIFT_LEFT || click == ClickType.SHIFT_RIGHT) {
            String reason = guiManager.getConfirmReason("kick-reason", "Kick %player%", "%player%", target.getUsername());
            guiManager.openConfirmMenu(viewer, reason, () -> {
                guiManager.getTeamManager().kickMember(viewer, team, target);
                guiManager.openMembersMenu(viewer, page);
            }, () -> guiManager.openMembersMenu(viewer, page));
        } else if (click == ClickType.LEFT) {
            guiManager.getTeamManager().promoteMember(viewer, team, target);
            guiManager.openMembersMenu(viewer, page);
        } else if (click == ClickType.RIGHT) {
            guiManager.getTeamManager().demoteMember(viewer, team, target);
            guiManager.openMembersMenu(viewer, page);
        }
    }
}
