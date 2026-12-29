package me.sochill.taz.gui.impl;

import me.sochill.taz.api.enums.RolePermission;
import me.sochill.taz.gui.AbstractMenu;
import me.sochill.taz.gui.GuiManager;
import me.sochill.taz.gui.MenuLayout;
import me.sochill.taz.model.Team;
import me.sochill.taz.model.TeamHome;
import me.sochill.taz.model.TeamMember;
import me.sochill.taz.util.ColorUtils;
import me.sochill.taz.util.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Paginated team homes GUI (menu/home-gui.yml) with pre-validation before closing,
 * pagination blanking, silent refresh, and admin inspect instant teleport.
 */
public final class HomeGui extends AbstractMenu {

    private final Team team;
    private final int maxPages;
    private final int page;
    private final boolean adminMode;
    private final List<TeamHome> homes;
    private final Map<Integer, TeamHome> slotToHome = new HashMap<>();

    public HomeGui(GuiManager guiManager, MenuLayout layout, Player viewer, Team team, int page, boolean adminMode) {
        super(guiManager, layout, viewer);
        this.team = team;
        this.adminMode = adminMode;
        this.homes = new ArrayList<>(team.getHomes().values());
        this.homes.sort(Comparator.comparing(TeamHome::name, String.CASE_INSENSITIVE_ORDER));
        int perPage = Math.max(1, layout.getPrimaryGrid().contentSlots().size());
        this.maxPages = totalPages(homes.size(), perPage);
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
        slotToHome.clear();
        renderStaticItemsPaginated(inv, grid, page, maxPages);

        String itemName = layout.getStringValue("home-item-name", "&e&l%home%");
        String itemMat = layout.getStringValue("home-item-material", "RED_BED");
        List<String> itemLore = layout.getStringListValue("home-item-lore");

        List<Integer> slots = grid.contentSlots();
        int start = page * slots.size();
        for (int i = 0; i < slots.size(); i++) {
            int idx = start + i;
            if (idx >= homes.size()) break;
            TeamHome home = homes.get(idx);
            int slot = slots.get(i);
            slotToHome.put(slot, home);
            String[] ph = {
                    "%home%", home.name(),
                    "%world%", home.worldName(),
                    "%x%", String.valueOf((int) Math.floor(home.x())),
                    "%y%", String.valueOf((int) Math.floor(home.y())),
                    "%z%", String.valueOf((int) Math.floor(home.z()))
            };
            inv.setItem(slot, new ItemBuilder(ItemBuilder.resolveMaterial(itemMat, Material.RED_BED))
                    .name(applyText(itemName, ph))
                    .lore(replaceLore(itemLore, ph))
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
                case "go_back" -> guiManager.openTeamMenu(viewer, team, adminMode, true);
                case "to_next_page" -> {
                    if (page + 1 < maxPages) guiManager.openHomeMenu(viewer, team, page + 1, adminMode, false);
                }
                case "to_previous_page" -> {
                    if (page > 0) guiManager.openHomeMenu(viewer, team, page - 1, adminMode, false);
                }
                case "set_home" -> handleSetHomeClick();
                default -> {}
            }
            return;
        }

        TeamHome home = slotToHome.get(slot);
        if (home == null) return;
        ClickType click = event.getClick();
        TeamMember member = team.getMember(viewer.getUniqueId());

        if (click == ClickType.SHIFT_LEFT || click == ClickType.SHIFT_RIGHT) {
            playClick();
            if (!adminMode && (member == null || !member.hasPermission(RolePermission.SET_HOME))) {
                guiManager.getLanguage().send(viewer, "error-not-allowed");
                guiManager.getSounds().play(viewer, "error");
                return;
            }
            String reason = guiManager.getConfirmReason("delete-home-reason", "Delete home %home%", "%home%", home.name());
            guiManager.openConfirmMenu(viewer, reason, () -> {
                guiManager.getTeamManager().deleteHome(viewer, team, home.name(), adminMode);
                guiManager.openHomeMenu(viewer, team, page, adminMode, false);
            }, () -> guiManager.openHomeMenu(viewer, team, page, adminMode, false));
        } else if (click == ClickType.LEFT) {
            playClick();
            if (!adminMode) {
                if (member == null || !member.hasPermission(RolePermission.USE_HOME)) {
                    guiManager.getLanguage().send(viewer, "error-not-allowed");
                    guiManager.getSounds().play(viewer, "error");
                    return;
                }
                if (team.getMembers().size() < guiManager.getSettings().getHomeMinMembers()) {
                    guiManager.getLanguage().send(viewer, "error-not-enough-members",
                            "%min%", String.valueOf(guiManager.getSettings().getHomeMinMembers()));
                    guiManager.getSounds().play(viewer, "error");
                    return;
                }
            }
            Location loc = home.toLocation();
            if (loc == null) {
                guiManager.getLanguage().send(viewer, "error-home-not-found", "%home%", home.name());
                guiManager.getSounds().play(viewer, "error");
                return;
            }
            viewer.closeInventory();
            if (adminMode) {
                guiManager.getScheduler().teleportAsync(viewer, loc).thenAccept(ok -> {
                    if (Boolean.TRUE.equals(ok)) {
                        guiManager.getScheduler().runEntity(viewer, () -> {
                            guiManager.getLanguage().send(viewer, "info-teleported-home");
                            guiManager.getSounds().play(viewer, "teleported");
                        });
                    }
                });
            } else {
                guiManager.getTeleportService().teleportWithCountdown(viewer, loc);
            }
        }
    }

    private void handleSetHomeClick() {
        if (!adminMode) {
            TeamMember member = team.getMember(viewer.getUniqueId());
            if (member == null || !member.hasPermission(RolePermission.SET_HOME)) {
                guiManager.getLanguage().send(viewer, "error-not-allowed");
                guiManager.getSounds().play(viewer, "error");
                return;
            }
            if (team.getMembers().size() < guiManager.getSettings().getHomeMinMembers()) {
                guiManager.getLanguage().send(viewer, "error-not-enough-members",
                        "%min%", String.valueOf(guiManager.getSettings().getHomeMinMembers()));
                guiManager.getSounds().play(viewer, "error");
                return;
            }
            if (guiManager.getSettings().isHomeMaxYEnabled()
                    && viewer.getLocation().getY() > guiManager.getSettings().getHomeMaxYLevel()) {
                guiManager.getLanguage().send(viewer, "error-home-too-high");
                guiManager.getSounds().play(viewer, "error");
                return;
            }
            Player ownerOnline = Bukkit.getPlayer(team.getOwnerUuid());
            int maxHomes = Math.max(team.getMaxHomes(), guiManager.getTeamManager().getMaxHomes(ownerOnline != null ? ownerOnline : viewer));
            if (team.getHomes().size() >= maxHomes) {
                guiManager.getLanguage().send(viewer, "error-home-limit", "%max%", String.valueOf(maxHomes));
                guiManager.getSounds().play(viewer, "error");
                return;
            }
        }
        viewer.closeInventory();
        guiManager.getLanguage().send(viewer, "info-chat-home-name", "%max%", "16");
        Location capture = viewer.getLocation().clone();
        guiManager.getChatInput().awaitInput(viewer, name -> {
            if (guiManager.getTeamManager().setHome(viewer, team, name, capture, adminMode)) {
                guiManager.openHomeMenu(viewer, team, 0, adminMode, false);
            }
        });
    }
}
