package me.sochill.taz.gui.impl;

import me.sochill.taz.api.enums.CustomStatistics;
import me.sochill.taz.gui.AbstractMenu;
import me.sochill.taz.gui.GuiManager;
import me.sochill.taz.gui.MenuLayout;
import me.sochill.taz.model.Team;
import me.sochill.taz.model.TeamMember;
import me.sochill.taz.model.UserData;
import me.sochill.taz.util.ColorUtils;
import me.sochill.taz.util.ItemBuilder;
import me.sochill.taz.util.NumberUtils;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Paginated per-member statistics leaderboard GUI (menu/playerstats-gui.yml)
 * with pagination blanking, player-head-owner resolution, disable-economy handling, and admin inspect mode.
 */
public final class PlayerStatsGui extends AbstractMenu {

    private final Team team;
    private final String category;
    private final boolean adminMode;
    private final List<MemberStatRow> rows = new ArrayList<>();
    private final int maxPages;
    private final int page;

    public PlayerStatsGui(GuiManager guiManager, MenuLayout layout, Player viewer,
                          Team team, String category, int page, boolean adminMode) {
        super(guiManager, layout, viewer);
        this.team = team;
        this.category = category;
        this.adminMode = adminMode;
        for (TeamMember member : team.getMembers().values()) {
            double val = resolveStatValue(member);
            rows.add(new MemberStatRow(member, val));
        }
        rows.sort(Comparator.comparingDouble(MemberStatRow::value).reversed()
                .thenComparing(r -> r.member().getUsername(), String.CASE_INSENSITIVE_ORDER));
        int perPage = Math.max(1, layout.getPrimaryGrid().contentSlots().size());
        this.maxPages = totalPages(rows.size(), perPage);
        this.page = Math.max(0, Math.min(page, this.maxPages - 1));
    }

    private double resolveStatValue(TeamMember member) {
        UserData user = guiManager.getTeamManager().getUser(member.getUuid()).orElse(null);
        return switch (category) {
            case "kills" -> user != null ? user.getStat(CustomStatistics.KILLS) : 0;
            case "deaths" -> user != null ? user.getStat(CustomStatistics.DEATHS) : 0;
            case "mobs_killed" -> user != null ? user.getStat(CustomStatistics.MOBS_KILLED) : 0;
            case "blocks_broken" -> user != null ? user.getStat(CustomStatistics.BLOCKS_BROKEN) : 0;
            case "blocks_placed" -> user != null ? user.getStat(CustomStatistics.BLOCKS_PLACED) : 0;
            case "level" -> user != null ? user.getStat(CustomStatistics.LEVEL) : 0;
            case "money" -> guiManager.getSettings().isDisableEconomy()
                    ? 0.0
                    : guiManager.getVault().getBalance(Bukkit.getOfflinePlayer(member.getUuid()));
            case "playtime" -> {
                OfflinePlayer off = Bukkit.getOfflinePlayer(member.getUuid());
                try {
                    yield off.getStatistic(Statistic.PLAY_ONE_MINUTE) / 20.0;
                } catch (Throwable ignored) {
                    yield 0;
                }
            }
            default -> 0;
        };
    }

    private String formatStatValue(double value) {
        String templateKey = switch (category) {
            case "blocks_broken" -> "blocks-broken";
            case "blocks_placed" -> "blocks-placed";
            default -> category;
        };
        String formattedNum = switch (category) {
            case "money" -> guiManager.getSettings().formatMoney(value);
            case "playtime" -> NumberUtils.formatPlaytime((long) value);
            default -> String.valueOf((long) value);
        };
        String fallback = "money".equals(category) ? "$%value%" : "%value%";
        return ColorUtils.replacePlaceholders(layout.getStringValue(templateKey, fallback), "%value%", formattedNum);
    }

    @Override
    protected String formatTitle() {
        return ColorUtils.replacePlaceholders(layout.getTitle(),
                "%page%", String.valueOf(page + 1),
                "%total%", String.valueOf(maxPages));
    }

    @Override
    protected void populate(Inventory inv, MenuLayout.Grid grid) {
        renderStaticItemsPaginated(inv, grid, page, maxPages);

        String headMat = layout.getStringValue("player-head-material", "PLAYER_HEAD");
        String headTitle = layout.getStringValue("player-head-title", "&b%player%");
        String headOwnerTemplate = layout.getStringValue("player-head-owner", "%player%");
        List<String> headLore = layout.getStringListValue("player-head-lore");

        List<Integer> slots = grid.contentSlots();
        int start = page * slots.size();
        for (int i = 0; i < slots.size(); i++) {
            int idx = start + i;
            if (idx >= rows.size()) break;
            MemberStatRow row = rows.get(idx);
            String valueText = formatStatValue(row.value());
            String[] ph = {"%player%", row.member().getUsername(), "%value%", valueText};
            ItemBuilder builder = new ItemBuilder(ItemBuilder.resolveMaterial(headMat, Material.PLAYER_HEAD))
                    .name(applyText(headTitle, ph))
                    .lore(replaceLore(headLore, ph))
                    .hideFlags();
            String resolvedOwner = ColorUtils.replacePlaceholders(headOwnerTemplate, ph);
            if (resolvedOwner.equalsIgnoreCase(row.member().getUsername())) {
                builder.skullOwner(row.member().getUuid());
            } else {
                builder.skullOwnerName(resolvedOwner);
            }
            inv.setItem(slots.get(i), builder.build());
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
            case "go_back" -> guiManager.openStatsMenu(viewer, team, adminMode, true);
            case "to_next_page" -> {
                if (page + 1 < maxPages) guiManager.openPlayerStatsMenu(viewer, team, category, page + 1, adminMode, false);
            }
            case "to_previous_page" -> {
                if (page > 0) guiManager.openPlayerStatsMenu(viewer, team, category, page - 1, adminMode, false);
            }
            default -> {}
        }
    }

    private record MemberStatRow(TeamMember member, double value) {}
}
