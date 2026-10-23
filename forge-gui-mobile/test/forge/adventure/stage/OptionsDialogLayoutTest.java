package forge.adventure.stage;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Files;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.Dialog;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Widget;
import com.badlogic.gdx.scenes.scene2d.ui.Window;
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

    private static void check(float stageHeight, float messageHeight, boolean scrolls) {
        Application previous = Gdx.app;
        Files previousFiles = Gdx.files;
        try {
            Gdx.app = (Application) Proxy.newProxyInstance(Application.class.getClassLoader(),
                    new Class<?>[]{Application.class}, (p, m, a) ->
                            m.getName().equals("getType") ? Application.ApplicationType.HeadlessDesktop : null);
            Gdx.files = (Files) Proxy.newProxyInstance(Files.class.getClassLoader(),
                    new Class<?>[]{Files.class}, (p, m, a) -> null);
            BitmapFont font = new BitmapFont(new BitmapFont.BitmapFontData(), new TextureRegion(), false);
            Dialog dialog = new Dialog("", new Window.WindowStyle(font, Color.WHITE, null));
            Widget message = new Widget() {
                @Override public float getPrefHeight() { return messageHeight; }
                @Override public float getPrefWidth() { return 260; }
            };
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
        }
    }
}
