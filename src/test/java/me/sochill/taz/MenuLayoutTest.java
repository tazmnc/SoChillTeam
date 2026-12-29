package me.sochill.taz;

import me.sochill.taz.config.MenuConfigManager;
import me.sochill.taz.gui.MenuLayout;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class MenuLayoutTest {

    private static final File MENU_DIR = new File("src/main/resources/menu");

    private MenuLayout load(String name) {
        File file = new File(MENU_DIR, name);
        assertTrue(file.exists(), "Missing menu file: " + file.getPath());
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        return MenuLayout.parse(cfg);
    }

    @Test
    void allThirteenMenusParseCleanly() {
        assertEquals(13, MenuConfigManager.MENU_FILES.size());
        for (String name : MenuConfigManager.MENU_FILES) {
            MenuLayout layout = load(name);
            assertNotNull(layout.getTitle(), "Title missing for " + name);
            assertFalse(layout.getTitle().isBlank(), "Title blank for " + name);
            assertNotNull(layout.getPrimaryGrid(), "Primary grid missing for " + name);
        }
    }

    @Test
    void confirmGuiIsFiveSlotHopperWithStrictLeftClick() {
        MenuLayout layout = load("confirm-gui.yml");
        assertTrue(layout.getPrimaryGrid().hopper());
        assertEquals(5, layout.getPrimaryGrid().size());
        assertEquals(Set.of('b', 'c'), Set.copyOf(layout.getPrimaryGrid().slotSymbols().values()));
        assertEquals("confirm", layout.getItemBySymbol('c').resolveAction(ClickType.LEFT));
        assertEquals("cancel", layout.getItemBySymbol('b').resolveAction(ClickType.LEFT));
        // Strict click-type enforcement: right click must NOT fall back to left-click action
        assertNull(layout.getItemBySymbol('c').resolveAction(ClickType.RIGHT));
        assertNull(layout.getItemBySymbol('b').resolveAction(ClickType.RIGHT));
    }

    @Test
    void matchesClickTypeStrictlyChecksConfiguredVariants() {
        assertTrue(MenuLayout.matchesClickType("left-click", ClickType.LEFT));
        assertFalse(MenuLayout.matchesClickType("left-click", ClickType.RIGHT));
        assertTrue(MenuLayout.matchesClickType("right-click", ClickType.RIGHT));
        assertFalse(MenuLayout.matchesClickType("right-click", ClickType.LEFT));
        assertTrue(MenuLayout.matchesClickType("shift-click", ClickType.SHIFT_LEFT));
        assertTrue(MenuLayout.matchesClickType("shift-click", ClickType.SHIFT_RIGHT));
        assertFalse(MenuLayout.matchesClickType("shift-click", ClickType.LEFT));
        assertTrue(MenuLayout.matchesClickType("shift-left-click", ClickType.SHIFT_LEFT));
        assertFalse(MenuLayout.matchesClickType("shift-left-click", ClickType.SHIFT_RIGHT));
        assertTrue(MenuLayout.matchesClickType("shift-right-click", ClickType.SHIFT_RIGHT));
        assertFalse(MenuLayout.matchesClickType("shift-right-click", ClickType.SHIFT_LEFT));
    }

    @Test
    void paginatedMenusExpandWildcardRowsCorrectly() {
        MenuLayout members = load("members-gui.yml");
        assertEquals(36, members.getPrimaryGrid().size());
        assertEquals(18, members.getPrimaryGrid().contentSlots().size());

        MenuLayout allies = load("allies-gui.yml");
        assertEquals(36, allies.getPrimaryGrid().size());
        assertEquals(18, allies.getPrimaryGrid().contentSlots().size());

        MenuLayout home = load("home-gui.yml");
        assertEquals(36, home.getPrimaryGrid().size());
        assertEquals(18, home.getPrimaryGrid().contentSlots().size());

        MenuLayout color = load("color-gui.yml");
        assertEquals(45, color.getPrimaryGrid().size());
        assertEquals(27, color.getPrimaryGrid().contentSlots().size());

        MenuLayout mailbox = load("mailbox-gui.yml");
        assertEquals(36, mailbox.getPrimaryGrid().size());
        assertEquals(27, mailbox.getPrimaryGrid().contentSlots().size());

        MenuLayout playerStats = load("playerstats-gui.yml");
        assertEquals(36, playerStats.getPrimaryGrid().size());
        assertEquals(27, playerStats.getPrimaryGrid().contentSlots().size());

        // Single-line disposition '----l----' with rows: 6 expands to 1 podium slot (4) + 4*7 framed slots + p---c---n bar
        MenuLayout leaderboard = load("leaderboard-gui.yml");
        assertEquals(54, leaderboard.getPrimaryGrid().size());
        assertEquals(29, leaderboard.getPrimaryGrid().contentSlots().size());
        assertEquals(4, leaderboard.getPrimaryGrid().contentSlots().get(0));
        assertEquals(Character.valueOf('p'), leaderboard.getPrimaryGrid().slotSymbols().get(45));
        assertEquals(Character.valueOf('c'), leaderboard.getPrimaryGrid().slotSymbols().get(49));
        assertEquals(Character.valueOf('n'), leaderboard.getPrimaryGrid().slotSymbols().get(53));
    }

    @Test
    void bankGuiHasAllFourteenMoneyActions() {
        MenuLayout bank = load("bank-gui.yml");
        assertEquals(27, bank.getPrimaryGrid().size());
        Set<String> actions = bank.getItemsByKey().values().stream()
                .flatMap(def -> def.actions().values().stream())
                .collect(Collectors.toSet());
        for (String expected : new String[]{
                "add_1", "add_10", "add_100", "add_1000", "add_10k", "add_100k", "add_1m",
                "take_1", "take_10", "take_100", "take_1000", "take_10k", "take_100k", "take_1m",
                "explain", "go_back"
        }) {
            assertTrue(actions.contains(expected), "Missing bank action: " + expected);
        }
    }

    @Test
    void teamGuiHasBothDispositionsAndTitlePlaceholder() {
        MenuLayout team = load("team-gui.yml");
        assertEquals(27, team.getPrimaryGrid().size());
        assertNotNull(team.getAlternativeGrid());
        assertEquals(27, team.getAlternativeGrid().size());
        assertTrue(team.getAlternativeGrid().contentSlots().isEmpty(), "Alternative star rows should act as filler");
        assertTrue(team.getAlternativeGrid().slotSymbols().containsValue('i'));
        assertTrue(team.getAlternativeGrid().slotSymbols().containsValue('c'));
        assertFalse(team.getAlternativeGrid().slotSymbols().containsValue('x'));
        assertTrue(team.getItemByKey("create-team").name().contains("%title%"));
    }

    @Test
    void enderchestAndSettingsAndStatsParse() {
        MenuLayout ec = load("enderchest-gui.yml");
        assertEquals(4, ec.getRowsOverride());
        assertEquals(36, ec.getPrimaryGrid().size());

        MenuLayout settings = load("settings-gui.yml");
        assertEquals(9, settings.getPrimaryGrid().size());
        assertEquals("friendly_fire", settings.getItemBySymbol('f').resolveAction(ClickType.LEFT));
        assertNull(settings.getItemBySymbol('f').resolveAction(ClickType.RIGHT));

        MenuLayout stats = load("stats-gui.yml");
        assertEquals(27, stats.getPrimaryGrid().size());
        assertEquals("kills", stats.getItemBySymbol('k').resolveAction(ClickType.LEFT));
        assertEquals("level", stats.getItemBySymbol('v').resolveAction(ClickType.LEFT));
    }
}
