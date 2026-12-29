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
 * Base class for all SoChillTeam GUI menus.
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
        Inventory inv;
        if (grid.hopper()) {
            inv = Bukkit.createInventory(holder, InventoryType.HOPPER, ColorUtils.toComponent(formatTitle()));
        } else {
            inv = Bukkit.createInventory(holder, grid.size(), ColorUtils.toComponent(formatTitle()));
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

    protected ItemStack buildItem(MenuLayout.MenuItemDef def, String... placeholders) {
        String name = ColorUtils.replacePlaceholders(def.name(), placeholders);
        List<String> lore = new ArrayList<>(def.lore().size());
        for (String line : def.lore()) {
            lore.add(ColorUtils.replacePlaceholders(line, placeholders));
        }
        return new ItemBuilder(ItemBuilder.resolveMaterial(def.material(), Material.STONE))
                .name(name)
                .lore(lore)
                .customModelData(def.customModelData())
                .hideFlags()
                .build();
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

    protected String replaceListLine(String line, String... placeholders) {
        return ColorUtils.replacePlaceholders(line, placeholders);
    }

    protected List<String> replaceLore(List<String> template, String... placeholders) {
        List<String> out = new ArrayList<>(template.size());
        for (String line : template) {
            out.add(ColorUtils.replacePlaceholders(line, placeholders));
        }
        return out;
    }
}
