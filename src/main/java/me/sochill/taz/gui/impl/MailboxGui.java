package me.sochill.taz.gui.impl;

import me.sochill.taz.gui.AbstractMenu;
import me.sochill.taz.gui.GuiManager;
import me.sochill.taz.gui.MenuLayout;
import me.sochill.taz.model.InviteEntry;
import me.sochill.taz.model.UserData;
import me.sochill.taz.util.ColorUtils;
import me.sochill.taz.util.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Paginated mailbox displaying incoming team and ally invites (menu/mailbox-gui.yml)
 * with pagination blanking and silent refresh.
 */
public final class MailboxGui extends AbstractMenu {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
            .withZone(ZoneId.systemDefault());

    private final List<InviteEntry> invites = new ArrayList<>();
    private final int maxPages;
    private final int page;
    private final Map<Integer, InviteEntry> slotToInvite = new HashMap<>();

    public MailboxGui(GuiManager guiManager, MenuLayout layout, Player viewer, int page) {
        super(guiManager, layout, viewer);
        UserData user = guiManager.getTeamManager().getOrCreateUser(viewer);
        user.pruneExpiredInvites(guiManager.getSettings().getInviteLifetimeSeconds());
        invites.addAll(user.getTeamInvites().values());
        invites.addAll(user.getAllyInvites().values());
        invites.sort(Comparator.comparingLong(InviteEntry::createdAtMillis).reversed());
        int perPage = Math.max(1, layout.getPrimaryGrid().contentSlots().size());
        this.maxPages = totalPages(invites.size(), perPage);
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
        slotToInvite.clear();
        renderStaticItemsPaginated(inv, grid, page, maxPages);

        String teamTitle = layout.getStringValue("team-invite-title", "&b%player% Invited You");
        String teamMat = layout.getStringValue("team-invite-material", "PLAYER_HEAD");
        List<String> teamLore = layout.getStringListValue("team-invite-lore");

        String allyTitle = layout.getStringValue("ally-invite-title", "&b%player% Proposed Alliance");
        String allyMat = layout.getStringValue("ally-invite-material", "PLAYER_HEAD");
        List<String> allyLore = layout.getStringListValue("ally-invite-lore");

        List<Integer> slots = grid.contentSlots();
        int start = page * slots.size();
        for (int i = 0; i < slots.size(); i++) {
            int idx = start + i;
            if (idx >= invites.size()) break;
            InviteEntry invite = invites.get(idx);
            int slot = slots.get(i);
            slotToInvite.put(slot, invite);
            String date = DATE_FMT.format(Instant.ofEpochMilli(invite.createdAtMillis()));
            String[] ph = {"%player%", invite.senderName(), "%team%", invite.senderTeamTag(), "%date%", date};
            if (invite.allyInvite()) {
                inv.setItem(slot, new ItemBuilder(ItemBuilder.resolveMaterial(allyMat, Material.PLAYER_HEAD))
                        .name(applyText(allyTitle, ph))
                        .lore(replaceLore(allyLore, ph))
                        .skullOwner(invite.senderUuid())
                        .hideFlags()
                        .build());
            } else {
                inv.setItem(slot, new ItemBuilder(ItemBuilder.resolveMaterial(teamMat, Material.PLAYER_HEAD))
                        .name(applyText(teamTitle, ph))
                        .lore(replaceLore(teamLore, ph))
                        .skullOwner(invite.senderUuid())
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
            if (isPrevPageItem(def) && page <= 0) return;
            if (isNextPageItem(def) && page + 1 >= maxPages) return;
            String action = def.resolveAction(event.getClick());
            if (action == null) return;
            playClick();
            switch (action) {
                case "go_back" -> guiManager.openTeamMenu(viewer);
                case "to_next_page" -> {
                    if (page + 1 < maxPages) guiManager.openMailboxMenu(viewer, page + 1, false);
                }
                case "to_previous_page" -> {
                    if (page > 0) guiManager.openMailboxMenu(viewer, page - 1, false);
                }
                default -> {}
            }
            return;
        }

        InviteEntry invite = slotToInvite.get(slot);
        if (invite == null) return;
        ClickType click = event.getClick();
        if (click == ClickType.LEFT) {
            playClick();
            if (invite.allyInvite()) {
                guiManager.getTeamManager().acceptAllyInvite(viewer, invite);
                guiManager.openMailboxMenu(viewer, page, false);
            } else {
                if (guiManager.getTeamManager().acceptTeamInvite(viewer, invite)) {
                    guiManager.openTeamMenu(viewer);
                } else {
                    guiManager.openMailboxMenu(viewer, page, false);
                }
            }
        } else if (click == ClickType.RIGHT) {
            playClick();
            if (invite.allyInvite()) {
                guiManager.getTeamManager().denyAllyInvite(viewer, invite);
            } else {
                guiManager.getTeamManager().denyTeamInvite(viewer, invite);
            }
            guiManager.openMailboxMenu(viewer, page, false);
        }
    }
}
