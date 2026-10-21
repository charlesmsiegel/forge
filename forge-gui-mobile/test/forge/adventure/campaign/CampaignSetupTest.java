package forge.adventure.campaign;

import forge.adventure.data.ConfigData;
import forge.card.ColorSet;
import forge.adventure.world.WorldSave;
import forge.adventure.util.AdventureModes;
import org.testng.annotations.Test;
import java.util.ArrayList;
import java.util.List;
import static org.testng.Assert.*;

public class CampaignSetupTest extends AdventureTestBase {
    private CampaignConfig config() {
        CampaignConfig config = new CampaignConfig(); config.campaignId = "setup-test";
        config.universe.allowedEditions = new String[]{"M10"};
        return config;
    }

    @Test public void customSelectionIsIsolatedAndItsSnapshotSurvivesReload() {
        CampaignConfig source = config();
        CardUniverse previous = CardUniverse.capture(source, new ConfigData());
        var selection = new CampaignSetup.Selection("Custom", List.of("TMP", "STH", "EXO"),
                List.of("Counterspell"), List.of("Shock"));
        CampaignConfig selected = CampaignSetup.withSelection(source, selection);
        CardUniverse snapshot = CardUniverse.capture(selected, new ConfigData());
        CardUniverse loaded = new CardUniverse(); loaded.load(snapshot.save());
        assertTrue(loaded.allowsEdition("TMP")); assertTrue(loaded.allowsEdition("STH")); assertTrue(loaded.allowsEdition("EXO"));
        assertFalse(loaded.allowsEdition("M10"));
        assertTrue(loaded.isBanned("Counterspell")); assertTrue(loaded.isRestricted("Shock"));
        assertEquals(loaded.editionCodes(), java.util.Set.of("TMP", "STH", "EXO"));
        assertTrue(loaded.bannedNames().contains("Counterspell"));
        assertEquals(source.universe.allowedEditions, new String[]{"M10"});
        assertFalse(previous.isBanned("Counterspell")); assertFalse(previous.isRestricted("Shock"));
        assertTrue(previous.allowsEdition("M10")); assertFalse(previous.allowsEdition("TMP"));
    }

    @Test public void selectionsCopyInputsAndNormalizeDuplicateWhitespaceEntries() {
        List<String> editions = new ArrayList<>(List.of(" tmp ", "STH", "TMP"));
        var selection = new CampaignSetup.Selection("Custom", editions, List.of(" Counterspell ", "Counterspell"), List.of(" Shock "));
        editions.clear();
        assertThrows(UnsupportedOperationException.class, () -> selection.editions().add("EXO"));
        CampaignConfig selected = CampaignSetup.withSelection(config(), selection);
        assertEquals(selected.universe.allowedEditions, new String[]{"STH", "TMP"});
        assertEquals(selected.cards.bannedCards, new String[]{"Counterspell"});
        assertEquals(selected.cards.restrictedCards, new String[]{"Shock"});
    }

    @Test public void invalidSelectionsNeverReplaceTheExistingCampaign() {
        CampaignState previous = CampaignState.instance(); CampaignConfig source = config();
        for (var selection : List.of(
                new CampaignSetup.Selection("Custom", List.of(), List.of(), List.of()),
                new CampaignSetup.Selection("Custom", List.of("NOT_A_SET"), List.of(), List.of()),
                new CampaignSetup.Selection("Custom", List.of("TMP"), List.of("Not a real Magic card"), List.of()),
                new CampaignSetup.Selection("Custom", List.of("TMP"), List.of(), List.of("Not a real Magic card")))) {
            assertThrows(IllegalArgumentException.class, () -> CampaignSetup.withSelection(source, selection));
            assertSame(CampaignState.instance(), previous);
            assertEquals(source.universe.allowedEditions, new String[]{"M10"});
        }
    }

    @Test public void noOverridePreservesPlaneDefaultsWithoutSharingMutableConfiguration() {
        CampaignConfig source = config();
        CampaignConfig selected = CampaignSetup.withSelection(source, null);
        assertEquals(selected.universe.allowedEditions, new String[]{"M10"});
        selected.universe.allowedEditions[0] = "TMP";
        assertEquals(source.universe.allowedEditions, new String[]{"M10"});
    }

    @Test public void newGameRejectsInvalidSelectionBeforeReplacingTheCampaignOrPlayer() {
        var save = WorldSave.getCurrentSave();
        var player = save.getPlayer();
        int life = player.getLife();
        CampaignState previous = CampaignState.instance();
        var invalid = new CampaignSetup.Selection("Custom", List.of("NOT_A_SET"), List.of(), List.of());
        assertThrows(IllegalArgumentException.class, () -> WorldSave.generateNewWorldWithSelection("Rejected", true, 0, 0,
                ColorSet.fromNames("U".toCharArray()), null, AdventureModes.Standard, 0, null, 0, invalid));
        assertSame(CampaignState.instance(), previous);
        assertSame(WorldSave.getCurrentSave().getPlayer(), player);
        assertEquals(player.getLife(), life);
    }

    @Test public void failedStarterPreparationDoesNotChangeTheOldSnapshotOrState() {
        CampaignConfig source = config(); CampaignState previous = CampaignState.instance();
        CardUniverse old = CardUniverse.capture(source, new ConfigData());
        List<String> banned = old.legalNames().stream().filter(name -> !card(name).getRules().getType().isBasicLand()).toList();
        var selection = new CampaignSetup.Selection("Custom", List.of("M10"), banned, List.of());
        CampaignConfig selected = CampaignSetup.withSelection(source, selection);
        CardUniverse emptySpells = CardUniverse.capture(selected, new ConfigData());
        assertThrows(IllegalArgumentException.class, () -> CampaignSetup.starter(deckOf(card("Island", "M10"), 40),
                ColorSet.fromNames("U".toCharArray()), selected, emptySpells));
        assertSame(CampaignState.instance(), previous);
        assertFalse(old.isBanned("Air Elemental"));
        assertEquals(source.cards.bannedCards.length, 0);
    }
}
