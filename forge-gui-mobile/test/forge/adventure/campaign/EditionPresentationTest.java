package forge.adventure.campaign;

import forge.card.CardEdition;
import org.testng.annotations.Test;
import java.io.File;
import java.util.Map;
import static org.testng.Assert.*;

public class EditionPresentationTest {
    private static CardEdition tempest() {
        return new CardEdition.Reader(new File("../forge-gui/res/editions")) {
            CardEdition load() { return read(new File("../forge-gui/res/editions/Tempest.txt")); }
        }.load();
    }

    // A missing normalization/metadata lookup must not turn a known set into an opaque code.
    @Test public void knownEditionUsesItsSymbolAndFullReleaseMetadata() {
        var edition = tempest();
        var display = EditionPresentation.describe(" tmp ", edition, Map.of("TMP", "\ue61f"));
        assertEquals(display.code(), "TMP");
        assertEquals(display.symbol(), "\ue61f");
        assertEquals(display.tooltip(), "Tempest (1997)");
        assertEquals(edition.getCode(), "TMP");
    }

    @Test public void missingSymbolRetainsMetadataAndReadableCode() {
        var display = EditionPresentation.describe("TMP", tempest(), Map.of());
        assertEquals(display.symbol(), "");
        assertEquals(display.text(), "TMP");
        assertEquals(display.tooltip(), "Tempest (1997)");
    }

    @Test public void legacyAliasUsesCanonicalEditionWithoutChangingTheInput() {
        String alias = "TE";
        var display = EditionPresentation.describe(alias, tempest(), Map.of("TMP", "\ue61f"));
        assertEquals(display.code(), "TMP");
        assertEquals(display.text(), "\ue61f");
        assertEquals(display.tooltip(), "Tempest (1997)");
        assertEquals(alias, "TE");
    }

    @Test public void unknownEditionDoesNotInventAReleaseYearOrSymbol() {
        var display = EditionPresentation.describe(" custom ", null, Map.of("CUSTOM", "\ue61f"));
        assertEquals(display.text(), "CUSTOM");
        assertEquals(display.tooltip(), "CUSTOM (unknown set)");
        assertEquals(display.symbol(), "");
        assertEquals(EditionPresentation.describe(null, CardEdition.UNKNOWN, Map.of()).text(), "???");
    }
}
