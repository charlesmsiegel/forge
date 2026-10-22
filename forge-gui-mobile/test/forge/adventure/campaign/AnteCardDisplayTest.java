package forge.adventure.campaign;

import forge.adventure.util.AnteCardDisplay;
import forge.card.CardRarity;
import forge.card.CardRules;
import forge.item.PaperCard;
import org.testng.annotations.Test;
import java.util.ArrayList;
import java.util.List;
import static org.testng.Assert.*;

public class AnteCardDisplayTest {
    @Test public void editionHoverBelongsToTheExactPrintingLabelNotImageOrGap() {
        var first = new PaperCard(CardRules.getUnsupportedCardNamed("First"), "TMP", CardRarity.Common);
        var second = new PaperCard(CardRules.getUnsupportedCardNamed("Second"), "ZZZ", CardRarity.Common);
        var cards = new ArrayList<>(List.of(first, second));
        var display = new AnteCardDisplay(cards, 1);
        display.setSize(300, 180);
        cards.clear();
        assertEquals(display.editionAt(80, 145), "TMP");
        assertEquals(display.editionAt(210, 145), "ZZZ");
        assertNull(display.editionAt(80, 40), "Card image must not trigger the edition tooltip");
        assertNull(display.editionAt(150, 145), "The opposing-side gap has no printing");
        assertEquals(first.getEdition(), "TMP");
        assertEquals(second.getEdition(), "ZZZ");
    }
}
