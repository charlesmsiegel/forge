package forge.adventure.util;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Tooltip;
import com.badlogic.gdx.utils.Align;
import forge.adventure.campaign.EditionPresentation;
import forge.assets.EditionSymbols;

/** An edition symbol is a readable label with metadata, never a replacement for its saved code. */
public final class EditionBadge extends Label {
    public EditionBadge(EditionPresentation.Display display, LabelStyle symbolStyle, LabelStyle textStyle) {
        super(supported(display, symbolStyle) ? display.symbol() : display.code(),
                supported(display, symbolStyle) ? symbolStyle : textStyle);
        setAlignment(Align.center);
        setTouchable(Touchable.enabled);
        addListener(new Tooltip<>(new Label(display.tooltip(), textStyle)));
    }

    private static boolean supported(EditionPresentation.Display display, LabelStyle style) {
        return style != null && style.font != null && display.symbol().length() == 1
                // hasGlyph also accepts missingGlyph, which would display a placeholder instead of a set.
                && style.font.getData().getGlyph(display.symbol().charAt(0)) != null;
    }

    public static EditionBadge create(String code) {
        var textStyle = new LabelStyle(Controls.getSkin().get(LabelStyle.class));
        var font = EditionSymbols.font(16);
        var badge = new EditionBadge(EditionSymbols.describe(code),
                font == null ? null : new LabelStyle(font, Color.WHITE), textStyle);
        for (var listener : badge.getListeners()) {
            if (listener instanceof Tooltip<?> tooltip) {
                tooltip.getContainer().background(Controls.getSkin().getDrawable("thinwindow10Patch")).pad(4);
            }
        }
        return badge;
    }
}
