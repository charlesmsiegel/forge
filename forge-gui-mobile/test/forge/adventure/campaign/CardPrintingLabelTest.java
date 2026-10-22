package forge.adventure.campaign;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Files;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import forge.adventure.util.CardPrintingLabel;
import forge.adventure.util.EditionBadge;
import forge.card.CardRarity;
import forge.card.CardRules;
import forge.item.PaperCard;
import org.testng.annotations.Test;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import static org.testng.Assert.*;

public class CardPrintingLabelTest {
    @Test public void symbolLabelKeepsNameCollectorArtAndFoilAsSeparateReadableDetails() {
        Application previousApp = Gdx.app;
        Files previousFiles = Gdx.files;
        try {
            Gdx.app = (Application) Proxy.newProxyInstance(Application.class.getClassLoader(),
                    new Class<?>[]{Application.class}, (p, m, a) ->
                            m.getName().equals("getType") ? Application.ApplicationType.HeadlessDesktop : null);
            Gdx.files = (Files) Proxy.newProxyInstance(Files.class.getClassLoader(),
                    new Class<?>[]{Files.class}, (p, m, a) -> null);
            var font = new BitmapFont(new BitmapFont.BitmapFontData(), new TextureRegion(), false);
            var style = new Label.LabelStyle(font, Color.WHITE);
            var badge = new EditionBadge(new EditionPresentation.Display("TMP", "", "Tempest (1997)"), null, style);
            var card = new PaperCard(CardRules.getUnsupportedCardNamed("Test Printing"), "TMP",
                    CardRarity.Common, 2, true, "123", "Artist", "");
            var display = new CardPrintingLabel(card, badge, style);
            List<String> text = new ArrayList<>();
            labels(display, text);
            assertTrue(text.contains("Test Printing"), text.toString());
            assertTrue(text.contains("#123 \u2022 Art 2 \u2022 foil"), text.toString());
            assertTrue(badge.isDescendantOf(display), "The metadata badge must belong to this printing");
            assertEquals(card.getEdition(), "TMP");
            assertEquals(card.getCollectorNumber(), "123");
            assertEquals(card.getArtIndex(), 2);
            assertTrue(card.isFoil());
        } finally {
            Gdx.app = previousApp;
            Gdx.files = previousFiles;
        }
    }

    private static void labels(Group group, List<String> text) {
        for (var child : group.getChildren()) {
            if (child instanceof Label label) text.add(label.getText().toString());
            if (child instanceof Group nested) labels(nested, text);
        }
    }
}
