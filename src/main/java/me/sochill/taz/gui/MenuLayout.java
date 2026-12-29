package me.sochill.taz.gui;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.inventory.ClickType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pure-Java parser and model for menu/*.yml configurations.
 * Supports 5-slot hopper layouts (e.g., confirm-gui.yml), 9-column chest layouts
 * with whole-row wildcard ("*") or inline wildcard ('*'), spaces as air,
 * and single-row leaderboard podium expansion ("----l----" with rows >= 3).
 */
public final class MenuLayout {

    private final String title;
    private final Grid primaryGrid;
    private final Grid alternativeGrid;
    private final Integer rowsOverride;
    private final Map<String, Object> values;
    private final Map<String, Object> settings;
    private final Map<String, MenuItemDef> itemsByKey;
    private final Map<Character, MenuItemDef> itemsBySymbol;

    public MenuLayout(String title,
                      Grid primaryGrid,
                      Grid alternativeGrid,
                      Integer rowsOverride,
                      Map<String, Object> values,
                      Map<String, Object> settings,
                      Map<String, MenuItemDef> itemsByKey,
                      Map<Character, MenuItemDef> itemsBySymbol) {
        this.title = title;
        this.primaryGrid = primaryGrid;
        this.alternativeGrid = alternativeGrid;
        this.rowsOverride = rowsOverride;
        this.values = Collections.unmodifiableMap(values);
        this.settings = Collections.unmodifiableMap(settings);
        this.itemsByKey = Collections.unmodifiableMap(itemsByKey);
        this.itemsBySymbol = Collections.unmodifiableMap(itemsBySymbol);
    }

    public static MenuLayout parse(YamlConfiguration cfg) {
        String title = cfg.getString("inventory.title", "");
        Integer rowsOverride = cfg.contains("inventory.rows") ? cfg.getInt("inventory.rows") : null;
        List<String> dispLines = readDispositionLines(cfg, "inventory.disposition");
        Grid primary = dispLines.isEmpty()
                ? Grid.emptyChest(rowsOverride != null ? rowsOverride : 3)
                : parseDisposition(dispLines, rowsOverride, false);

        List<String> altLines = readDispositionLines(cfg, "inventory.disposition-alternative");
        Grid alt = altLines.isEmpty() ? null : parseDisposition(altLines, null, true);

        Map<String, Object> values = new LinkedHashMap<>();
        ConfigurationSection valSec = cfg.getConfigurationSection("values");
        if (valSec != null) {
            for (String k : valSec.getKeys(false)) {
                values.put(k, valSec.get(k));
            }
        }

        Map<String, Object> settings = new LinkedHashMap<>();
        ConfigurationSection setSec = cfg.getConfigurationSection("settings");
        if (setSec != null) {
            for (String k : setSec.getKeys(false)) {
                settings.put(k, setSec.get(k));
            }
        }

        Map<String, MenuItemDef> byKey = new LinkedHashMap<>();
        Map<Character, MenuItemDef> bySymbol = new HashMap<>();
        ConfigurationSection itemsSec = cfg.getConfigurationSection("items");
        if (itemsSec != null) {
            for (String key : itemsSec.getKeys(false)) {
                ConfigurationSection is = itemsSec.getConfigurationSection(key);
                if (is == null) continue;
                String name = is.getString("name", "");
                List<String> lore = is.getStringList("lore");
                String material = is.getString("material", "STONE");
                Integer cmd = is.contains("custom-model-data") ? is.getInt("custom-model-data") : null;
                String textureHead = is.getString("texture-head", null);
                String ownerHead = is.getString("owner-head", null);
                String symStr = is.getString("symbol", "");
                Character symbol = (symStr != null && !symStr.isEmpty()) ? symStr.charAt(0) : null;
                Map<String, String> actions = new LinkedHashMap<>();
                ConfigurationSection actSec = is.getConfigurationSection("actions");
                if (actSec != null) {
                    for (String ak : actSec.getKeys(false)) {
                        String av = actSec.getString(ak, "");
                        if (!av.isBlank()) {
                            actions.put(ak.trim().toLowerCase(Locale.ROOT), av.trim());
                        }
                    }
                }
                MenuItemDef def = new MenuItemDef(
                        key, name, lore, material, cmd, textureHead, ownerHead, symbol, Collections.unmodifiableMap(actions)
                );
                byKey.put(key, def);
                if (symbol != null) {
                    bySymbol.put(symbol, def);
                }
            }
        }

        return new MenuLayout(title, primary, alt, rowsOverride, values, settings, byKey, bySymbol);
    }

    private static List<String> readDispositionLines(YamlConfiguration cfg, String path) {
        if (cfg.isList(path)) {
            return cfg.getStringList(path);
        }
        String single = cfg.getString(path);
        if (single != null && !single.isBlank()) {
            return List.of(single);
        }
        return Collections.emptyList();
    }

    public static Grid parseDisposition(List<String> lines, Integer rowsOverride, boolean starIsFiller) {
        if (lines == null || lines.isEmpty()) {
            return Grid.emptyChest(rowsOverride != null ? rowsOverride : 3);
        }
        // Single 5-character row => Hopper inventory (confirm-gui.yml: "bbbbc")
        if (lines.size() == 1 && lines.get(0).length() == 5) {
            String row = lines.get(0);
            Map<Integer, Character> symbols = new LinkedHashMap<>();
            List<Integer> contentSlots = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                char c = row.charAt(i);
                if (c == '*') {
                    contentSlots.add(i);
                } else if (c != ' ') {
                    symbols.put(i, c);
                }
            }
            return new Grid(true, 5, Collections.unmodifiableMap(symbols), Collections.unmodifiableList(contentSlots));
        }

        // Single 9-character leaderboard podium row (original LeaderboardGuiConfig: "----l----" with rows >= 3)
        if (lines.size() == 1 && lines.get(0).length() == 9 && rowsOverride != null && rowsOverride >= 3 && lines.get(0).contains("l")) {
            int totalRows = Math.min(6, rowsOverride);
            List<String> lbRows = new ArrayList<>(totalRows);
            lbRows.add(lines.get(0).replace('l', '*'));
            for (int r = 1; r < totalRows - 1; r++) {
                lbRows.add("-*******-");
            }
            lbRows.add("p---c---n");
            return buildChestGrid(lbRows);
        }

        int starRowCount = 0;
        for (String line : lines) {
            if ("*".equals(line.trim())) {
                starRowCount++;
            }
        }

        List<String> expandedRows = new ArrayList<>();
        for (String raw : lines) {
            String trimmed = raw.trim();
            if ("*".equals(trimmed)) {
                if (starIsFiller) {
                    expandedRows.add("---------");
                } else if (starRowCount == 1 && rowsOverride != null && rowsOverride > 0) {
                    for (int r = 0; r < rowsOverride; r++) {
                        expandedRows.add("*********");
                    }
                } else {
                    expandedRows.add("*********");
                }
            } else {
                String padded = raw;
                if (padded.length() < 9) {
                    padded = padded + "-".repeat(9 - padded.length());
                } else if (padded.length() > 9) {
                    padded = padded.substring(0, 9);
                }
                expandedRows.add(padded);
            }
        }

        return buildChestGrid(expandedRows);
    }

    private static Grid buildChestGrid(List<String> expandedRows) {
        int totalRows = Math.max(1, Math.min(6, expandedRows.size()));
        Map<Integer, Character> symbols = new LinkedHashMap<>();
        List<Integer> contentSlots = new ArrayList<>();
        for (int r = 0; r < totalRows; r++) {
            String row = expandedRows.get(r);
            for (int c = 0; c < 9; c++) {
                int slot = r * 9 + c;
                char ch = row.charAt(c);
                if (ch == '*') {
                    contentSlots.add(slot);
                } else if (ch != ' ') {
                    symbols.put(slot, ch);
                }
            }
        }
        return new Grid(false, totalRows * 9, Collections.unmodifiableMap(symbols), Collections.unmodifiableList(contentSlots));
    }

    /**
     * Strictly checks whether a Bukkit ClickType matches a YAML click-type string.
     */
    public static boolean matchesClickType(String configClickType, ClickType actual) {
        if (configClickType == null || configClickType.isBlank() || actual == null) {
            return false;
        }
        String norm = configClickType.trim().toLowerCase(Locale.ROOT);
        return switch (norm) {
            case "left", "left-click" -> actual == ClickType.LEFT;
            case "right", "right-click" -> actual == ClickType.RIGHT;
            case "shift-left", "shift-left-click" -> actual == ClickType.SHIFT_LEFT;
            case "shift-right", "shift-right-click" -> actual == ClickType.SHIFT_RIGHT;
            case "shift", "shift-click" -> actual == ClickType.SHIFT_LEFT || actual == ClickType.SHIFT_RIGHT;
            case "middle", "middle-click" -> actual == ClickType.MIDDLE;
            case "any" -> true;
            default -> false;
        };
    }

    public String getTitle() {
        return title;
    }

    public Grid getPrimaryGrid() {
        return primaryGrid;
    }

    public Grid getAlternativeGrid() {
        return alternativeGrid;
    }

    public Integer getRowsOverride() {
        return rowsOverride;
    }

    public String getStringValue(String key, String fallback) {
        Object v = values.get(key);
        return v == null ? fallback : String.valueOf(v);
    }

    public List<String> getStringListValue(String key) {
        Object v = values.get(key);
        if (v instanceof List<?> list) {
            List<String> out = new ArrayList<>(list.size());
            for (Object o : list) {
                out.add(String.valueOf(o));
            }
            return out;
        }
        return Collections.emptyList();
    }

    public int getIntSetting(String key, int fallback) {
        Object v = settings.get(key);
        if (v instanceof Number n) {
            return n.intValue();
        }
        if (v != null) {
            try {
                return Integer.parseInt(String.valueOf(v).trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return fallback;
    }

    public MenuItemDef getItemByKey(String key) {
        return itemsByKey.get(key);
    }

    public MenuItemDef getItemBySymbol(char symbol) {
        return itemsBySymbol.get(symbol);
    }

    public Map<String, MenuItemDef> getItemsByKey() {
        return itemsByKey;
    }

    public record Grid(boolean hopper, int size, Map<Integer, Character> slotSymbols, List<Integer> contentSlots) {
        public static Grid emptyChest(int rows) {
            int clamped = Math.max(1, Math.min(6, rows));
            return new Grid(false, clamped * 9, Collections.emptyMap(), Collections.emptyList());
        }
    }

    public record MenuItemDef(
            String key,
            String name,
            List<String> lore,
            String material,
            Integer customModelData,
            String textureHead,
            String ownerHead,
            Character symbol,
            Map<String, String> actions
    ) {
        public String resolveAction(ClickType clickType) {
            if (actions == null || actions.isEmpty() || clickType == null) {
                return null;
            }
            for (Map.Entry<String, String> entry : actions.entrySet()) {
                if (matchesClickType(entry.getKey(), clickType)) {
                    return entry.getValue();
                }
            }
            return null;
        }

        public boolean hasActionIgnoreCase(String targetAction) {
            if (actions == null || targetAction == null) {
                return false;
            }
            for (String v : actions.values()) {
                if (targetAction.equalsIgnoreCase(v)) {
                    return true;
                }
            }
            return false;
        }
    }
}
