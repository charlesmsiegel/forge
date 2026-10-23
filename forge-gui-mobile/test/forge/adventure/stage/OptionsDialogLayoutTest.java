package forge.adventure.stage;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Files;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.TextureData;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.Dialog;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Widget;
import com.badlogic.gdx.scenes.scene2d.ui.Window;
import com.github.tommyettinger.textra.Font;
import com.github.tommyettinger.textra.TypingLabel;
import org.testng.annotations.Test;

import java.lang.reflect.Proxy;

import static org.testng.Assert.*;

public class OptionsDialogLayoutTest {
    @Test public void sixReplayChoicesLeaveScrollableMessageInsideLandscapeViewport() {
        check(270, 160, true);
    }

    @Test public void portraitKeepsFittingMessageFullyVisible() {
        check(480, 100, false);
    }

    @Test public void replayExplanationWrapsWithinScrollableWidth() {
        check(270, -1, true);
    }

    private static void check(float stageHeight, float messageHeight, boolean scrolls) {
        Application previous = Gdx.app;
        Files previousFiles = Gdx.files;
        GL20 previousGl = Gdx.gl;
        GL20 previousGl20 = Gdx.gl20;
        com.badlogic.gdx.Graphics previousGraphics = Gdx.graphics;
        try {
            Gdx.app = (Application) Proxy.newProxyInstance(Application.class.getClassLoader(),
                    new Class<?>[]{Application.class}, (p, m, a) -> {
                        if (m.getName().equals("getType")) return Application.ApplicationType.HeadlessDesktop;
                        if (m.getName().equals("hashCode")) return System.identityHashCode(p);
                        if (m.getName().equals("equals")) return p == a[0];
                        return null;
                    });
            Gdx.files = (Files) Proxy.newProxyInstance(Files.class.getClassLoader(),
                    new Class<?>[]{Files.class}, (p, m, a) -> {
                        if (a == null || a.length == 0) return null;
                        return new com.badlogic.gdx.files.FileHandle((String) a[0]) {
                            @Override public java.io.InputStream read() {
                                java.io.InputStream resource = getClass().getClassLoader().getResourceAsStream(path());
                                return resource == null ? super.read() : resource;
                            }
                            @Override public com.badlogic.gdx.files.FileHandle sibling(String name) {
                                String sibling = parent().child(name).path();
                                return new com.badlogic.gdx.files.FileHandle(sibling) {
                                    @Override public java.io.InputStream read() {
                                        return getClass().getClassLoader().getResourceAsStream(path());
                                    }
                                };
                            }
                        };
                    });
            BitmapFont font = new BitmapFont(new BitmapFont.BitmapFontData(), new TextureRegion(), false);
            Dialog dialog = new Dialog("", new Window.WindowStyle(font, Color.WHITE, null));
            Widget message = new Widget() {
                @Override public float getPrefHeight() { return messageHeight; }
                @Override public float getPrefWidth() { return 260; }
            };
            if (messageHeight < 0) {
                com.badlogic.gdx.utils.GdxNativesLoader.load();
                // Only the GPU boundary is inert; real font metrics and wrapping still run.
                Gdx.graphics = (com.badlogic.gdx.Graphics) Proxy.newProxyInstance(
                        com.badlogic.gdx.Graphics.class.getClassLoader(),
                        new Class<?>[]{com.badlogic.gdx.Graphics.class}, (p, m, a) ->
                                m.getReturnType() == boolean.class ? false : null);
                Gdx.gl = Gdx.gl20 = (GL20) Proxy.newProxyInstance(GL20.class.getClassLoader(),
                        new Class<?>[]{GL20.class}, (p, m, a) ->
                                m.getReturnType() == int.class ? 1 : null);
                TextureData pixels = (TextureData) Proxy.newProxyInstance(TextureData.class.getClassLoader(),
                        new Class<?>[]{TextureData.class}, (p, m, a) -> {
                            if (m.getName().equals("getType")) return TextureData.TextureDataType.Custom;
                            if (m.getName().equals("isPrepared")) return true;
                            if (m.getReturnType() == boolean.class) return false;
                            if (m.getReturnType() == int.class) return 256;
                            return null;
                        });
                BitmapFont.BitmapFontData data = new BitmapFont.BitmapFontData();
                data.fontFile = new com.badlogic.gdx.files.FileHandle("layout-fixture.fnt");
                data.lineHeight = 16;
                data.capHeight = 16;
                for (int ch = 32; ch < 127; ch++) {
                    BitmapFont.Glyph glyph = new BitmapFont.Glyph();
                    glyph.id = ch;
                    glyph.xadvance = 8;
                    glyph.width = 8;
                    glyph.height = 16;
                    data.setGlyph(ch, glyph);
                }
                Font textFont = new Font(new BitmapFont(data, new TextureRegion(new Texture(pixels)), false));
                TypingLabel label = new TypingLabel("The Rath Cycle\nOnly your deck and sideboard come with you. "
                        + "Opponents and rewards follow each set; your cards remain unrestricted. "
                        + "Retreat keeps your haul and the latest set checkpoint.", textFont);
                label.setWrap(true);
                label.skipToTheEnd();
                message = label;
            }
            dialog.getContentTable().add(message).width(260);
            Actor[] buttons = new Actor[6];
            for (int i = 0; i < buttons.length; i++) {
                buttons[i] = new Button(new Button.ButtonStyle());
                dialog.getButtonTable().add(buttons[i]).width(240).height(32).row();
            }
            ScrollPane scroll = GameStage.fitOptionsDialog(dialog, stageHeight, new ScrollPane.ScrollPaneStyle());
            dialog.pack(); // showDialog packs again: the limit must survive that boundary.
            dialog.validate();
            scroll.validate();
            if (message instanceof TypingLabel label) {
                label.validate();
                assertTrue(label.getWorkingLayout().getWidth() <= label.getWidth(),
                        "All explanation lines must wrap inside the scrollable viewport");
                assertTrue(label.getPrefHeight() > 32,
                        "The paragraph must occupy more than its two explicit unwrapped lines");
            }
            assertTrue(dialog.getHeight() <= stageHeight, "The complete replay dialog must fit the screen");
            assertTrue(scroll.getHeight() > 0, "The introduction must have a visible viewport");
            assertEquals(scroll.isScrollY(), scrolls, "Only an overflowing message needs scrolling");
            for (int i = 0; i < buttons.length; i++) {
                assertSame(dialog.getButtonTable().getCells().get(i).getActor(), buttons[i],
                        "Preserve the existing keyboard focus/activation list");
                assertEquals(buttons[i].getHeight(), 32f, "Keep choices readable without shrinking buttons");
            }
        } finally {
            Gdx.app = previous;
            Gdx.files = previousFiles;
            Gdx.gl = previousGl;
            Gdx.gl20 = previousGl20;
            Gdx.graphics = previousGraphics;
        }
    }
}
