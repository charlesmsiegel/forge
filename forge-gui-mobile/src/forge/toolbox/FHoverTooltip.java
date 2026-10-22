package forge.toolbox;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Align;
import forge.Graphics;
import forge.assets.FSkinFont;

/** Draw a hover caption in parent coordinates, clamped to the visible viewport. */
public final class FHoverTooltip {
    private FHoverTooltip() { }

    public static void draw(Graphics g, String text, float anchorX, float anchorY) {
        FSkinFont font = FSkinFont.get(12);
        var visible = g.getVisibleBounds();
        var parent = g.getBounds();
        float width = Math.min(font.getBounds(text).width + 12, visible.width);
        float height = font.getLineHeight() + 10;
        float left = visible.x - parent.x;
        float top = visible.y - parent.y;
        float x = Math.max(left, Math.min(anchorX, left + visible.width - width));
        float y = Math.max(top, Math.min(anchorY - height - 6, top + visible.height - height));
        g.fillRect(Color.BLACK, x, y, width, height);
        g.drawText(text, font, Color.WHITE, x + 6, y + 5, width - 12, height - 10, false, Align.left, true);
    }
}
