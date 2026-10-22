package forge.assets;

import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Align;
import forge.Graphics;
import forge.adventure.campaign.EditionPresentation;

/** Layout shared by immediate-mode edition drawing and its hover hit testing. */
public final class EditionLabelRenderer {
    private EditionLabelRenderer() { }

    public static void draw(Graphics g, FSkinFont textFont, String code, Color color,
                            float x, float y, float w, float h) {
        var display = EditionSymbols.describe(code);
        var font = EditionSymbols.font(Math.max(1, Math.round(Math.min(h, textFont.getCapHeight()))));
        if (symbolLayout(display, font) == null) {
            g.drawText(display.code(), textFont, color, x, y, w, h, false, Align.center, true);
        } else {
            g.drawSymbol(display.symbol(), font, color, x, y, w, h);
        }
    }

    public static GlyphLayout symbolLayout(EditionPresentation.Display display, BitmapFont font) {
        if (font == null || display.symbol().length() != 1
                || font.getData().getGlyph(display.symbol().charAt(0)) == null) {
            return null;
        }
        return new GlyphLayout(font, display.symbol());
    }

    public static Rectangle cardListBounds(float x, float y, float width, float setWidth,
                                           float lineHeight, float manaSize, float padding, float margin) {
        return new Rectangle(x + width - setWidth + margin, y + manaSize + padding,
                setWidth, lineHeight + 2 * margin);
    }
}
