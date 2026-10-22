package forge.adventure.stage;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import forge.adventure.util.UIActor;
import forge.adventure.util.KeyBinding;
import org.testng.annotations.Test;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import static org.testng.Assert.*;

public class CampaignPortraitBindingsTest {
    @Test public void campaignPortraitRoutesKeyboardAndControllerWithoutAddingHintLabels() {
        withHud(ui -> {
            GameHUD.bindCampaignPortraitKeys(ui, true, false);
            assertSame(ui.buttonPressed(Input.Keys.ESCAPE), ui.findActor("menu"));
            assertSame(ui.buttonPressed(Input.Keys.BUTTON_START), ui.findActor("menu"));
            assertSame(ui.buttonPressed(Input.Keys.Q), ui.findActor("logbook"));
            assertSame(ui.buttonPressed(Input.Keys.BUTTON_Y), ui.findActor("logbook"));
            assertSame(ui.buttonPressed(Input.Keys.E), ui.findActor("deck"));
            assertSame(ui.buttonPressed(Input.Keys.I), ui.findActor("inventory"));
            assertSame(ui.buttonPressed(Input.Keys.M), ui.findActor("openmap"));
            assertSame(ui.buttonPressed(Input.Keys.F4), ui.findActor("exittoworldmap"));
            assertSame(ui.buttonPressed(Input.Keys.B), ui.findActor("bookmark"));
            assertEquals(ui.keyLabels.size, 0, "Do not crowd portrait's icon-only buttons");
            for (var actor : ui.getChildren()) assertEquals(((Button) actor).getChildren().size, 0);
        });
    }

    @Test public void otherPlanesAndLandscapeKeepTheirConfiguredBindings() {
        withHud(ui -> {
            GameHUD.bindCampaignPortraitKeys(ui, false, false);
            assertNull(ui.buttonPressed(Input.Keys.ESCAPE));
            GameHUD.bindCampaignPortraitKeys(ui, true, true);
            assertNull(ui.buttonPressed(Input.Keys.ESCAPE));
        });
    }

    @Test public void explicitlyConfiguredBindingTakesPrecedenceOverPortraitFallback() {
        withHud(ui -> {
            ui.bindIfAbsent(KeyBinding.Menu, "bookmark");
            GameHUD.bindCampaignPortraitKeys(ui, true, false);
            assertSame(ui.buttonPressed(Input.Keys.ESCAPE), ui.findActor("bookmark"));
        });
    }

    private static void withHud(java.util.function.Consumer<UIActor> check) {
        Application previous = Gdx.app;
        com.badlogic.gdx.Files previousFiles = Gdx.files;
        try {
            // Scene2D Cell uses this service's identity while constructing its defaults.
            Gdx.files = (com.badlogic.gdx.Files) Proxy.newProxyInstance(com.badlogic.gdx.Files.class.getClassLoader(),
                    new Class<?>[]{com.badlogic.gdx.Files.class}, (proxy, method, args) -> {
                        throw new UnsupportedOperationException(method.getName());
                    });
            Gdx.app = (Application) Proxy.newProxyInstance(Application.class.getClassLoader(),
                    new Class<?>[]{Application.class}, (proxy, method, args) -> {
                        if (method.getName().equals("getType")) return Application.ApplicationType.HeadlessDesktop;
                        return null;
                    });
            // Exercise the real UIActor dispatch map, with no textures or font dependency.
            UIActor ui = new UIActor(new FileHandle() {
                @Override public InputStream read() {
                    return new ByteArrayInputStream("{width:270,height:480,elements:[]}".getBytes(StandardCharsets.UTF_8));
                }
            });
            for (String name : new String[]{"menu", "logbook", "deck", "inventory", "openmap", "exittoworldmap", "bookmark"}) {
                Button button = new Button(new Button.ButtonStyle());
                button.setName(name);
                ui.addActor(button);
            }
            check.accept(ui);
        } finally {
            Gdx.app = previous;
            Gdx.files = previousFiles;
        }
    }
}
