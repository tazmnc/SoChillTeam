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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Paginated members management GUI (menu/members-gui.yml) with dynamic variant lore filtering,
 * configurable empty-slot click type/action, pagination blanking, and shared live refresh.
 */
public final class MembersGui extends AbstractMenu {

    private final Team team;
    private final int page;
    private final boolean adminMode;
    private final List<TeamMember> members;
    private final int maxPages;
    private final boolean canManage;
    private final Map<Integer, TeamMember> slotToMember = new HashMap<>();
    private final Map<Integer, Boolean> inviteSlots = new HashMap<>();

    public MembersGui(GuiManager guiManager, MenuLayout layout, Player viewer, Team team, int page, boolean adminMode) {
        super(guiManager, layout, viewer);
        this.team = team;
        this.adminMode = adminMode;
        this.members = team.getNonOwnerMembersSorted();
        int perPage = Math.max(1, layout.getPrimaryGrid().contentSlots().size());
        Player ownerOnline = Bukkit.getPlayer(team.getOwnerUuid());
        int maxMembers = guiManager.getTeamManager().getMaxMembers(ownerOnline != null ? ownerOnline : viewer);
        int totalDisplaySlots = Math.max(members.size(), Math.max(0, maxMembers - 1));
        this.maxPages = totalPages(totalDisplaySlots, perPage);
        this.page = Math.max(0, Math.min(page, this.maxPages - 1));
        TeamMember viewerMember = team.getMember(viewer.getUniqueId());
        this.canManage = adminMode || (viewerMember != null && viewerMember.hasPermission(RolePermission.MANAGE_MEMBERS));
    }

    public UUID getTeamUuid() { return team.getTeamUuid(); }
    public int getPage() { return page; }
    public boolean isAdminMode() { return adminMode; }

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

        renderStaticItemsPaginated(inv, grid, page, maxPages);

        // Replace owner slot with leader skull
        for (Map.Entry<Integer, Character> entry : grid.slotSymbols().entrySet()) {
            MenuLayout.MenuItemDef def = layout.getItemBySymbol(entry.getValue());
            if (def != null && "owner".equals(def.key())) {
                String name = applyText(def.name(), "%player%", team.getOwnerName());
                inv.setItem(entry.getKey(), new ItemBuilder(ItemBuilder.resolveMaterial(def.material(), Material.PLAYER_HEAD))
                        .name(name)
                        .lore(replaceLore(def.lore(), "%player%", team.getOwnerName()))
                        .skullOwner(team.getOwnerUuid())
                        .hideFlags()
                        .build());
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
                boolean showVariant = adminMode
                        || (canManage && viewerMember != null && !member.getUuid().equals(viewer.getUniqueId())
                        && viewerMember.isHigherThan(member));
                if (showVariant) {
                    boolean canPromote = adminMode
                            ? (member.getRole() != null && !member.getRole().isLeader() && TeamMember.getNextPromotionRole(member.getRole(), ascRoles) != null)
                            : viewerMember.canPromote(member, ascRoles);
                    boolean canDemote = adminMode
                            ? (member.getRole() != null && !member.getRole().isLeader() && TeamMember.getNextDemotionRole(member.getRole(), ascRoles) != null)
                            : viewerMember.canDemote(member, ascRoles);
                    boolean canKick = adminMode
                            ? (member.getRole() != null && !member.getRole().isLeader())
                            : viewerMember.canKick(member);
                    Role promo = canPromote ? TeamMember.getNextPromotionRole(member.getRole(), ascRoles) : null;
                    Role demo = canDemote ? TeamMember.getNextDemotionRole(member.getRole(), ascRoles) : null;

                    List<String> filteredLore = buildFilteredVariantLore(variantLore, member, roleName, promo, demo, canKick);
                    inv.setItem(slot, new ItemBuilder(ItemBuilder.resolveMaterial(variantMat, Material.PLAYER_HEAD))
                            .name(applyText(variantName, "%player%", member.getUsername(), "%role%", roleName))
                            .lore(filteredLore)
                            .skullOwner(member.getUuid())
                            .hideFlags()
                            .build());
                } else {
                    inv.setItem(slot, new ItemBuilder(ItemBuilder.resolveMaterial(normalMat, Material.PLAYER_HEAD))
                            .name(applyText(normalName, "%player%", member.getUsername(), "%role%", roleName))
                            .skullOwner(member.getUuid())
                            .hideFlags()
                            .build());
                }
            } else if (idx < maxNonOwner && canManage && !adminMode) {
                inviteSlots.put(slot, Boolean.TRUE);
                inv.setItem(slot, new ItemBuilder(ItemBuilder.resolveMaterial(emptyMat, Material.GREEN_STAINED_GLASS_PANE))
                        .name(applyText(emptyName))
                        .hideFlags()
                        .build());
            }
        }
    }

    private List<String> buildFilteredVariantLore(List<String> template, TeamMember member,
                                                  String roleName, Role promo, Role demo, boolean canKick) {
        List<String> out = new ArrayList<>();
        for (String line : template) {
            if (line.contains("%promote_role%") && promo == null) continue;
            if (line.contains("%demote_role%") && demo == null) continue;
            if (!canKick && line.toLowerCase().contains("kick")) continue;
            String resolved = applyText(line,
                    "%player%", member.getUsername(),
                    "%role%", roleName,
                    "%promote_role%", promo != null ? promo.getName() : "",
                    "%demote_role%", demo != null ? demo.getName() : "");
            boolean isSpacer = ColorUtils.stripColor(resolved).trim().isEmpty();
            if (isSpacer && (out.isEmpty() || ColorUtils.stripColor(out.get(out.size() - 1)).trim().isEmpty())) {
                continue;
            }
            out.add(resolved);
        }
        while (!out.isEmpty() && ColorUtils.stripColor(out.get(out.size() - 1)).trim().isEmpty()) {
            out.remove(out.size() - 1);
        }
        return out;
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
                case "go_back" -> guiManager.openTeamMenu(viewer, team, adminMode, true);
                case "to_next_page" -> {
                    if (page + 1 < maxPages) guiManager.openMembersMenu(viewer, team, page + 1, adminMode, false);
                }
                case "to_previous_page" -> {
                    if (page > 0) guiManager.openMembersMenu(viewer, team, page - 1, adminMode, false);
                }
                default -> {}
            }
            return;
        }

        if (inviteSlots.containsKey(slot)) {
            String requiredClick = layout.getStringValue("empty-slot-click-type", "left-click");
            String action = layout.getStringValue("empty-slot-action", "invite_player");
            if (!MenuLayout.matchesClickType(requiredClick, event.getClick())) {
                return;
            }
            playClick();
            if ("invite_player".equalsIgnoreCase(action)) {
                viewer.closeInventory();
                guiManager.getLanguage().send(viewer, "info-invite-player");
                guiManager.getChatInput().awaitInput(viewer, targetName -> guiManager.getTeamManager().invitePlayer(viewer, targetName));
            }
            return;
        }

        TeamMember target = slotToMember.get(slot);
        if (target == null || !canManage) {
            return;
        }
        ClickType click = event.getClick();
        if (click == ClickType.SHIFT_LEFT || click == ClickType.SHIFT_RIGHT) {
            playClick();
            String reason = guiManager.getConfirmReason("kick-reason", "Kick %player%", "%player%", target.getUsername());
            guiManager.openConfirmMenu(viewer, reason, () -> {
                guiManager.getTeamManager().kickMember(viewer, team, target, adminMode);
                guiManager.openMembersMenu(viewer, team, page, adminMode, false);
                guiManager.refreshTeamMembersGuis(team.getTeamUuid());
            }, () -> guiManager.openMembersMenu(viewer, team, page, adminMode, false));
        } else if (click == ClickType.LEFT) {
            playClick();
            guiManager.getTeamManager().promoteMember(viewer, team, target, adminMode);
            guiManager.refreshTeamMembersGuis(team.getTeamUuid());
        } else if (click == ClickType.RIGHT) {
            playClick();
            guiManager.getTeamManager().demoteMember(viewer, team, target, adminMode);
            guiManager.refreshTeamMembersGuis(team.getTeamUuid());
        }
    }
}
