package forge.adventure.util;

import com.badlogic.gdx.math.Rectangle;
import forge.toolbox.FCardPanel;

/** Shared card and printing-label geometry for ante drawing and hit testing. */
public final class AnteCardLayout {
    private final int count;
    private final int split;
    private final float cardWidth;
    private final float cardHeight;
    private final float labelHeight;
    private final float start;
    private final float gap;

    public AnteCardLayout(float width, float height, int count, int split, float labelHeight) {
        this.count = count;
        this.split = split > 0 && split < count ? split : count;
        this.labelHeight = Math.min(Math.max(0, height), Math.max(0, labelHeight));
        float units = count + Math.max(0, count - 1) * 0.15f + (this.split < count ? 0.3f : 0);
        cardWidth = count == 0 ? 0 : Math.max(0, Math.min(width / units,
                (height - this.labelHeight) / FCardPanel.ASPECT_RATIO));
        cardHeight = cardWidth * FCardPanel.ASPECT_RATIO;
        gap = cardWidth * 0.15f;
        start = Math.max(0, (width - cardWidth * units) / 2);
    }

    public Rectangle card(int index) {
        return new Rectangle(start + index * (cardWidth + gap) + (index >= split ? 2 * gap : 0),
                0, cardWidth, cardHeight);
    }

    public Rectangle label(int index) {
        return new Rectangle(card(index).x, cardHeight, cardWidth, labelHeight);
    }

    public int indexAt(float x, float y) {
        if (cardWidth <= 0 || cardHeight <= 0) return -1;
        for (int i = 0; i < count; i++) if (card(i).contains(x, y)) return i;
        return -1;
    }
}
