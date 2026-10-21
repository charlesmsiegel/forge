package forge.adventure.campaign;

import forge.adventure.player.AdventurePlayer;
import forge.adventure.util.SaveFileData;
import org.testng.annotations.Test;

import static org.testng.Assert.*;

/**
 * Milestone 7: life carries between duels inside a persistent-life dungeon, using the existing
 * Adventure life total (no second HP system).
 */
public class DungeonLifeTest extends AdventureTestBase {

    private static AdventurePlayer player() {
        AdventurePlayer player = newPlayer(deckOf(card("Lightning Bolt", "M10"), 3, card("Mountain", "M10"), 37));
        assertEquals(player.getMaxLife(), 12);
        return player;
    }

    @Test
    public void ordinaryDuelsResetStoredLifeToMaximum() {
        AdventurePlayer player = player();
        for (int life : new int[] {4, 25}) {
            player.setLife(life);
            assertEquals(DungeonLife.prepareStartingLife(player, true, false, null), 12);
            assertEquals(player.getLife(), 12);
        }
    }

    @Test
    public void persistentDuelsPreserveStoredLife() {
        AdventurePlayer player = player();
        for (int life : new int[] {4, 25}) {
            player.setLife(life);
            assertEquals(DungeonLife.prepareStartingLife(player, true, true, null), life);
            assertEquals(player.getLife(), life);
        }
    }

    @Test
    public void limitedAndOtherPlanesRetainTheirLifeRules() {
        AdventurePlayer player = player();
        player.setLife(4);
        assertEquals(DungeonLife.prepareStartingLife(player, true, false, 20), 20);
        assertEquals(player.getLife(), 4);
        assertEquals(DungeonLife.prepareStartingLife(player, true, true, 20), 20);
        assertEquals(player.getLife(), 4);
        assertEquals(DungeonLife.prepareStartingLife(player, false, false, null), 4);
        assertEquals(player.getLife(), 4);
    }

    @Test
    public void enteringTheDungeonStartsAtMaximumLife() {
        AdventurePlayer player = player();
        player.setLife(4);
        DungeonLife.onEnter(player);
        assertEquals(player.getLife(), 12);
    }

    @Test
    public void winningCarriesTheEndingLifeIntoTheNextDuel() {
        AdventurePlayer player = player();
        DungeonLife.onEnter(player);
        DungeonLife.onDuelEnd(player, true, 5);
        assertEquals(player.getLife(), 5, "next duel starts at the life the last one ended with");
        DungeonLife.onDuelEnd(player, true, 2);
        assertEquals(player.getLife(), 2);
    }

    @Test
    public void lifeGainAboveTheMaximumIsKept() {
        AdventurePlayer player = player();
        DungeonLife.onEnter(player);
        DungeonLife.onDuelEnd(player, true, 25);
        assertEquals(player.getLife(), 25, "Stream of Life style gains matter across the dungeon");
    }

    @Test
    public void losingLeavesTheDefeatHandlingToForge() {
        AdventurePlayer player = player();
        DungeonLife.onEnter(player);
        DungeonLife.onDuelEnd(player, false, 0);
        assertEquals(player.getLife(), 12, "a loss does not write the (zero) ending life back");
        assertFalse(player.defeated(), "Forge's defeat handling then applies the configured life loss");
        assertTrue(player.getLife() < 12);
    }

    @Test
    public void carriedLifeSurvivesSaveAndLoad() {
        AdventurePlayer player = player();
        DungeonLife.onDuelEnd(player, true, 7);
        SaveFileData data = player.save();
        AdventurePlayer loaded = new AdventurePlayer();
        loaded.load(data);
        assertEquals(loaded.getLife(), 7);
        assertEquals(loaded.getMaxLife(), 12);
    }
    @Test public void aTownPortalDoesNotHealInsideItsPersistentDungeon() {
        assertFalse(DungeonLife.shouldAutoHealLocation("town", true, true));
        assertTrue(DungeonLife.shouldAutoHealLocation("town", false, true));
        assertTrue(DungeonLife.shouldAutoHealLocation("capital", true, false), "Other planes retain normal location behavior");
        assertFalse(DungeonLife.shouldAutoHealLocation("dungeon", false, true));
    }

    @Test public void townTravelStartsDungeonLifeButConnectedMapsAndHistoricalProgressDoNotResetIt() {
        assertTrue(DungeonLife.shouldResetAtEntry(false,false,true,false,true), "A resumed town can hold less than maximum life");
        assertTrue(DungeonLife.shouldResetAtEntry(true,false,true,false,true), "World-map dungeon entrance");
        assertFalse(DungeonLife.shouldResetAtEntry(false,true,true,false,true), "Carry life through connected dungeon maps");
        assertFalse(DungeonLife.shouldResetAtEntry(false,false,true,true,true), "Historical entry/checkpoint policy owns its own life boundary");
        assertFalse(DungeonLife.shouldResetAtEntry(false,true,false,false,true), "Leaving a dungeon is not an entry reset");
        assertFalse(DungeonLife.shouldResetAtEntry(false,false,true,false,false), "Other planes retain their prior child-map behavior");
    }

}
