package forge.adventure.campaign;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Tooltip;
import forge.adventure.util.EditionBadge;
import org.testng.annotations.Test;
import java.lang.reflect.Proxy;
import static org.testng.Assert.*;

public class EditionBadgeTest {
    @Test public void bundledSymbolFontGeneratesVisibleGlyphsWithoutLatinLetters() {
        com.badlogic.gdx.utils.GdxNativesLoader.load();
        var generator = new com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator(
                new com.badlogic.gdx.files.FileHandle("../forge-gui/res/fonts/keyrune/keyrune.ttf"));
        var packer = new com.badlogic.gdx.graphics.g2d.PixmapPacker(256, 256,
                com.badlogic.gdx.graphics.Pixmap.Format.RGBA8888, 1, false);
        try {
            var parameters = new com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator.FreeTypeFontParameter();
            parameters.characters = "\ue61f\ue620\ue621";
            parameters.size = 16;
            parameters.packer = packer; // Rasterize real glyphs, but do not upload a GL texture in this test.
            var data = generator.generateData(parameters, forge.assets.EditionSymbols.fontData(parameters.characters));
            for (char glyph : parameters.characters.toCharArray()) {
                assertNotNull(data.getGlyph(glyph));
                assertTrue(data.getGlyph(glyph).width > 0);
                assertTrue(data.getGlyph(glyph).height > 0);
            }
        } finally {
            packer.dispose();
            generator.dispose();
        }
    }

    private static Label.LabelStyle style(String glyphs) {
        BitmapFont font = new BitmapFont(new BitmapFont.BitmapFontData(), new TextureRegion(), false);
        for (char c : glyphs.toCharArray()) {
            var glyph = new BitmapFont.Glyph();
            glyph.id = c;
            glyph.xadvance = 10;
            font.getData().setGlyph(c, glyph);
        }
        return new Label.LabelStyle(font, Color.WHITE);
    }

    @Test public void badgeShowsSupportedSymbolAndAttachesFullMetadataTooltip() {
        checkBadge(true);
    }

    @Test public void missingFontGlyphFallsBackToCodeButKeepsMetadataTooltip() {
        checkBadge(false);
    }

    private static void checkBadge(boolean hasGlyph) {
        Application previous = Gdx.app;
        try {
            Gdx.app = (Application) Proxy.newProxyInstance(Application.class.getClassLoader(),
                    new Class<?>[]{Application.class}, (proxy, method, args) -> {
                        if (method.getName().equals("getType")) return Application.ApplicationType.HeadlessDesktop;
                        return null;
                    });
            var text = style("TMPTempest (1997)");
            var symbols = style(hasGlyph ? "\ue61f" : "");
            symbols.font.getData().missingGlyph = new BitmapFont.Glyph();
            var badge = new EditionBadge(new EditionPresentation.Display("TMP", "\ue61f", "Tempest (1997)"), symbols, text);
            assertEquals(badge.getText().toString(), hasGlyph ? "\ue61f" : "TMP");
            assertSame(badge.getStyle().font, hasGlyph ? symbols.font : text.font);
            assertEquals(badge.getTouchable(), com.badlogic.gdx.scenes.scene2d.Touchable.enabled,
                    "Labels normally ignore input; the symbol must receive mouse hover");
            Tooltip<?> tooltip = null;
            for (var listener : badge.getListeners()) if (listener instanceof Tooltip<?> t) tooltip = t;
            assertNotNull(tooltip, "The displayed badge must own its hover listener");
            assertEquals(((Label) tooltip.getActor()).getText().toString(), "Tempest (1997)");
        } finally {
            Gdx.app = previous;
        }
    }
}
