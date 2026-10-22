package forge.adventure.util;

import forge.Graphics;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Align;
import forge.adventure.campaign.CampaignCollection;
import forge.assets.EditionLabelRenderer;
import forge.assets.EditionSymbols;
import forge.assets.FSkinFont;
import forge.card.CardRenderer;
import forge.card.CardZoom;
import forge.game.card.CardView;
import forge.gui.GuiBase;
import forge.item.PaperCard;
import forge.toolbox.FDisplayObject;
import forge.toolbox.FHoverTooltip;
import java.util.List;

/**
 * Exact ante printings, with edition labels below proportional card images.
 * The immutable printing list supplies both zoom and labels; presentation never changes the ante pot.
 * A shared layout reserves label space and separates the two sides, including multi-card reclamation.
 * Symbol metadata/rendering and viewport-clamped tooltips reuse the card-list presentation path.
 */
public final class AnteCardDisplay extends FDisplayObject {
    private final List<PaperCard> cards;
    private final int split;
    private List<CardView> views;
    private float hoverX;
    private float hoverY;

    public AnteCardDisplay(List<PaperCard> cards, int split) {
        this.cards = List.copyOf(cards);
        this.split = split;
    }

    private AnteCardLayout layout() {
        return new AnteCardLayout(getWidth(), getHeight(), cards.size(), split, 48);
    }

    public String editionAt(float x, float y) {
        var layout = layout();
        for (int i = 0; i < cards.size(); i++) {
            var bounds = layout.label(i);
            bounds.height /= 2;
            if (bounds.width > 0 && bounds.height > 0 && bounds.contains(x, y)) return cards.get(i).getEdition();
        }
        return null;
    }

    private List<CardView> views() {
        if (views == null) views = cards.stream().map(CardView::getCardForUi).toList();
        return views;
    }

    @Override public boolean tap(float x, float y, int count) {
        int index = layout().indexAt(x, y);
        if (index >= 0) CardZoom.show(views().get(index));
        return true;
    }

    @Override public boolean longPress(float x, float y) { return tap(x, y, 1); }

    @Override public void buildTouchListeners(float x, float y, List<FDisplayObject> listeners) {
        super.buildTouchListeners(x, y, listeners);
        setHovered(!GuiBase.isMobile() && isEnabled() && isVisible() && screenPos.contains(x, y));
        hoverX = screenToLocalX(x);
        hoverY = screenToLocalY(y);
    }

    @Override protected void drawOnContainer(Graphics g) {
        if (!isHovered() || !isEnabled()) return;
        String edition = editionAt(hoverX, hoverY);
        if (edition != null) FHoverTooltip.draw(g, EditionSymbols.describe(edition).tooltip(),
                getLeft() + hoverX, getTop() + hoverY);
    }

    @Override public void draw(Graphics g) {
        var layout = layout();
        var font = FSkinFont.get(12);
        for (int i = 0; i < cards.size(); i++) {
            var image = layout.card(i);
            if (image.width <= 0 || image.height <= 0) continue;
            CardRenderer.drawCard(g, views().get(i), image.x, image.y, image.width, image.height,
                    CardRenderer.CardStackPosition.Top);
            var label = layout.label(i);
            EditionLabelRenderer.draw(g, font, cards.get(i).getEdition(), Color.WHITE,
                    label.x, label.y, label.width, label.height / 2);
            g.drawText(CampaignCollection.printingDetails(cards.get(i)), font, Color.WHITE,
                    label.x, label.y + label.height / 2, label.width, label.height / 2, false, Align.center, true);
        }
    }
}
