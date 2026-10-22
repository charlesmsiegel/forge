package forge.adventure.campaign;

import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import forge.assets.EditionLabelRenderer;
import org.testng.annotations.Test;
import static org.testng.Assert.*;

public class EditionLabelRendererTest {
    @Test public void symbolLayoutUsesOnlyAvailableGlyphsAndOtherwiseRequestsTextFallback() {
        var font = new BitmapFont(new BitmapFont.BitmapFontData(), new TextureRegion(), false);
        var glyph = new BitmapFont.Glyph();
        glyph.id = '\ue61f'; glyph.width = 12; glyph.height = 10; glyph.xadvance = 12;
        font.getData().setGlyph(glyph.id, glyph);
        font.getData().capHeight = 10;
        font.getData().missingGlyph = new BitmapFont.Glyph();
        var display = new EditionPresentation.Display("TMP", "\ue61f", "Tempest (1997)");
        var layout = EditionLabelRenderer.symbolLayout(display, font);
        assertNotNull(layout);
        assertTrue(layout.width > 0);
        assertNull(EditionLabelRenderer.symbolLayout(display, null));
        assertNull(EditionLabelRenderer.symbolLayout(new EditionPresentation.Display("ZZZ", "", "ZZZ (unknown set)"), font));
        assertNull(EditionLabelRenderer.symbolLayout(new EditionPresentation.Display("EXO", "\ue621", "Exodus (1998)"), font));
    }

    @Test public void listSetBoundsMatchSecondLineAtRightEdgeIncludingScrolledOffsets() {
        var bounds = EditionLabelRenderer.cardListBounds(4, -18, 300, 28, 12, 20, 3, 1);
        assertEquals(bounds.x, 277f);
        assertEquals(bounds.y, 5f);
        assertEquals(bounds.width, 28f);
        assertEquals(bounds.height, 14f);
        assertTrue(bounds.contains(285, 10));
        assertFalse(bounds.contains(100, 10), "Card name/type must not trigger the set tooltip");
        assertFalse(bounds.contains(285, 0), "The row above must not trigger the set tooltip");
    }
}
