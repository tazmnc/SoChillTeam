package me.sochill.taz.gui;

import me.sochill.taz.util.ColorUtils;
import me.sochill.taz.util.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Base class for all SoChillTeam GUI menus with PAPI support, AIR slots,
 * skull texture/owner parsing, and smart pagination arrow blanking.
 */
public abstract class AbstractMenu {

    protected final GuiManager guiManager;
    protected final MenuLayout layout;
    protected final Player viewer;

    protected AbstractMenu(GuiManager guiManager, MenuLayout layout, Player viewer) {
        this.guiManager = guiManager;
        this.layout = layout;
        this.viewer = viewer;
    }

    protected MenuLayout.Grid activeGrid() {
        return layout.getPrimaryGrid();
    }

    protected String formatTitle() {
        return layout.getTitle();
    }

    public void open() {
        MenuLayout.Grid grid = activeGrid();
        SoChillGuiHolder holder = new SoChillGuiHolder(this, viewer.getUniqueId());
        String resolvedTitle = guiManager.getLanguage().applyPapi(viewer, formatTitle());
        Inventory inv;
        if (grid.hopper()) {
            inv = Bukkit.createInventory(holder, InventoryType.HOPPER, ColorUtils.toComponent(resolvedTitle));
        } else {
            inv = Bukkit.createInventory(holder, grid.size(), ColorUtils.toComponent(resolvedTitle));
        }
        holder.setInventory(inv);
        populate(inv, grid);
        viewer.openInventory(inv);
    }

    protected abstract void populate(Inventory inv, MenuLayout.Grid grid);

    public abstract void onClick(InventoryClickEvent event);

    protected void renderStaticItems(Inventory inv, MenuLayout.Grid grid, String... placeholders) {
        for (Map.Entry<Integer, Character> entry : grid.slotSymbols().entrySet()) {
            MenuLayout.MenuItemDef def = layout.getItemBySymbol(entry.getValue());
            if (def != null) {
                inv.setItem(entry.getKey(), buildItem(def, placeholders));
            }
        }
    }

    protected void renderStaticItemsPaginated(Inventory inv, MenuLayout.Grid grid, int page, int maxPages, String... placeholders) {
        MenuLayout.MenuItemDef blankDef = layout.getItemBySymbol('-');
        if (blankDef == null) {
            blankDef = layout.getItemByKey("blank");
        }
        for (Map.Entry<Integer, Character> entry : grid.slotSymbols().entrySet()) {
            MenuLayout.MenuItemDef def = layout.getItemBySymbol(entry.getValue());
            if (def == null) continue;
            if (isPrevPageItem(def) && page <= 0) {
                inv.setItem(entry.getKey(), blankDef != null ? buildItem(blankDef, placeholders) : null);
                continue;
            }
            if (isNextPageItem(def) && page + 1 >= maxPages) {
                inv.setItem(entry.getKey(), blankDef != null ? buildItem(blankDef, placeholders) : null);
                continue;
            }
            inv.setItem(entry.getKey(), buildItem(def, placeholders));
        }
    }

    protected boolean isPrevPageItem(MenuLayout.MenuItemDef def) {
        return def.hasActionIgnoreCase("to_previous_page") || def.hasActionIgnoreCase("previous");
    }

    protected boolean isNextPageItem(MenuLayout.MenuItemDef def) {
        return def.hasActionIgnoreCase("to_next_page") || def.hasActionIgnoreCase("next");
    }

    protected ItemStack buildItem(MenuLayout.MenuItemDef def, String... placeholders) {
        Material mat = ItemBuilder.resolveMaterial(def.material(), Material.STONE);
        if (mat == Material.AIR) {
            return null;
        }
        String name = applyText(def.name(), placeholders);
        List<String> lore = new ArrayList<>(def.lore().size());
        for (String line : def.lore()) {
            lore.add(applyText(line, placeholders));
        }
        ItemBuilder builder;
        if (def.textureHead() != null && !def.textureHead().isBlank()) {
            builder = new ItemBuilder(Material.PLAYER_HEAD).skullTexture(def.textureHead());
        } else if (def.ownerHead() != null && !def.ownerHead().isBlank()) {
            String owner = applyText(def.ownerHead(), placeholders);
            builder = new ItemBuilder(Material.PLAYER_HEAD).skullOwnerName(owner);
        } else {
            builder = new ItemBuilder(mat);
        }
        return builder
                .name(name)
                .lore(lore)
                .customModelData(def.customModelData())
                .hideFlags()
                .build();
    }

    protected String applyText(String raw, String... placeholders) {
        String replaced = ColorUtils.replacePlaceholders(raw, placeholders);
        return guiManager.getLanguage().applyPapi(viewer, replaced);
    }

    protected MenuLayout.MenuItemDef itemDefAt(int slot) {
        Character sym = activeGrid().slotSymbols().get(slot);
        return sym == null ? null : layout.getItemBySymbol(sym);
    }

    protected void playClick() {
        guiManager.getSounds().play(viewer, "ui-click");
    }

    protected int totalPages(int itemCount, int perPage) {
        if (perPage <= 0 || itemCount <= 0) {
            return 1;
        }
        return (int) Math.ceil((double) itemCount / perPage);
    }

    protected List<String> replaceLore(List<String> template, String... placeholders) {
        List<String> out = new ArrayList<>(template.size());
        for (String line : template) {
            out.add(applyText(line, placeholders));
        }
        return out;
    }
}
