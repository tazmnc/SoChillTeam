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

/**
 * 6-row paginated team leaderboard GUI (menu/leaderboard-gui.yml) with podium layout,
 * pagination blanking, silent refresh, and compact score formatting.
 */
public final class LeaderboardGui extends AbstractMenu {

    private final List<Team> teams;
    private final int maxPages;
    private final int page;

    public LeaderboardGui(GuiManager guiManager, MenuLayout layout, Player viewer, int page) {
        super(guiManager, layout, viewer);
        int maxLoaded = Math.max(1, layout.getIntSetting("max-loaded-elements", 32));
        List<Team> all = guiManager.getTeamManager().getRankedTeams();
        this.teams = all.size() > maxLoaded ? all.subList(0, maxLoaded) : all;
        int perPage = Math.max(1, layout.getPrimaryGrid().contentSlots().size());
        this.maxPages = totalPages(teams.size(), perPage);
        this.page = Math.max(0, Math.min(page, this.maxPages - 1));
    }

    @Override
    protected String formatTitle() {
        return ColorUtils.replacePlaceholders(layout.getTitle(),
                "%page%", String.valueOf(page + 1),
                "%max%", String.valueOf(maxPages),
                "%total%", String.valueOf(maxPages));
    }

    @Override
    protected void populate(Inventory inv, MenuLayout.Grid grid) {
        renderStaticItemsPaginated(inv, grid, page, maxPages);

        MenuLayout.MenuItemDef teamDef = layout.getItemByKey("team");
        if (teamDef == null) {
            return;
        }
        List<Integer> slots = grid.contentSlots();
        int start = page * slots.size();
        for (int i = 0; i < slots.size(); i++) {
            int idx = start + i;
            if (idx >= teams.size()) break;
            Team team = teams.get(idx);
            int kills = guiManager.getTeamManager().getTotalKills(team);
            int deaths = guiManager.getTeamManager().getTotalDeaths(team);
            String[] ph = {
                    "%rank%", String.valueOf(team.getRank() > 0 ? team.getRank() : idx + 1),
                    "%team_tag%", team.getTag(),
                    "%team_score%", guiManager.getSettings().formatMoney(team.getScore()),
                    "%team_bank%", guiManager.getSettings().formatMoney(team.getBankBalance()),
                    "%team_kills%", String.valueOf(kills),
                    "%team_deaths%", String.valueOf(deaths),
                    "%team_members%", String.valueOf(team.getMembers().size())
            };
            inv.setItem(slots.get(i), new ItemBuilder(ItemBuilder.resolveMaterial(teamDef.material(), Material.PLAYER_HEAD))
                    .name(applyText(teamDef.name(), ph))
                    .lore(replaceLore(teamDef.lore(), ph))
                    .customModelData(teamDef.customModelData())
                    .skullOwner(team.getOwnerUuid())
                    .hideFlags()
                    .build());
        }
    }

    @Override
    public void onClick(InventoryClickEvent event) {
        MenuLayout.MenuItemDef def = itemDefAt(event.getRawSlot());
        if (def == null) return;
        if (isPrevPageItem(def) && page <= 0) return;
        if (isNextPageItem(def) && page + 1 >= maxPages) return;
        String action = def.resolveAction(event.getClick());
        if (action == null) return;
        playClick();
        switch (action) {
            case "go_back" -> guiManager.openTeamMenu(viewer);
            case "next", "to_next_page" -> {
                if (page + 1 < maxPages) guiManager.openLeaderboardMenu(viewer, page + 1, false);
            }
            case "previous", "to_previous_page" -> {
                if (page > 0) guiManager.openLeaderboardMenu(viewer, page - 1, false);
            }
            default -> {}
        }
    }
}
