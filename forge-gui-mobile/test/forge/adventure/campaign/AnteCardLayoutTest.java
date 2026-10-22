package forge.adventure.campaign;

import forge.adventure.util.AnteCardLayout;
import org.testng.annotations.Test;
import static org.testng.Assert.*;

public class AnteCardLayoutTest {
    @Test public void singleCardReservesPrintingLabelWithoutStretching() {
        var layout = new AnteCardLayout(300, 180, 1, 0, 40);
        var card = layout.card(0);
        assertEquals(card.width, 100f, 0.001f);
        assertEquals(card.height, 140f, 0.001f);
        assertEquals(card.x, 100f, 0.001f);
        assertEquals(layout.label(0).y, 140f, 0.001f);
        assertEquals(layout.indexAt(150, 60), 0);
        assertEquals(layout.indexAt(150, 160), -1, "Label must not open card zoom");
        assertEquals(layout.indexAt(20, 60), -1);
    }

    @Test public void reclamationCardsFitNarrowWidthAndKeepSidesSeparated() {
        var layout = new AnteCardLayout(240, 180, 4, 3, 40);
        for (int i = 0; i < 4; i++) {
            var card = layout.card(i);
            var label = layout.label(i);
            assertTrue(card.x >= 0 && card.x + card.width <= 240.001f);
            assertEquals(card.height / card.width, 1.4f, 0.001f);
            assertTrue(label.y >= card.y + card.height);
            assertTrue(label.y + label.height <= 180.001f);
            assertEquals(layout.indexAt(card.x + card.width / 2, card.height / 2), i);
            if (i > 0) assertTrue(layout.label(i - 1).x + layout.label(i - 1).width < label.x);
        }
        float sameSideGap = layout.card(1).x - layout.card(0).x - layout.card(0).width;
        float opposingGap = layout.card(3).x - layout.card(2).x - layout.card(2).width;
        assertTrue(opposingGap > sameSideGap);
        assertEquals(layout.indexAt(layout.card(2).x + layout.card(2).width + opposingGap / 2, 10), -1);
    }

    @Test public void emptyAndUnlaidOutPanelsHaveNoClickableCards() {
        assertEquals(new AnteCardLayout(240, 180, 0, 0, 40).indexAt(1, 1), -1);
        assertEquals(new AnteCardLayout(0, 0, 2, 1, 40).indexAt(0, 0), -1);
    }
}
