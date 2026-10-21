package forge.adventure.campaign;

import forge.adventure.scene.AdventureDeckEditor;
import forge.deck.CardPool;
import forge.deck.Deck;
import forge.deck.DeckSection;
import forge.deck.FDeckEditor;
import forge.item.PaperCard;
import org.testng.Assert;
import org.testng.annotations.Test;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.AfterMethod;
import forge.assets.Assets;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.Map;

public class AdventureEditorLandsTest extends AdventureTestBase {
    private Assets previousAssets;
    private com.badlogic.gdx.Graphics previousGraphics;

    @BeforeMethod
    public void prepareHeadlessAssets() throws Exception {
        previousAssets = Assets.instance;
        // Skin enum registration needs its map, but no textures or GL context.
        Assets.instance = allocate(Assets.class);
        for (int size = 8; size <= 200; size++) {
            Assets.instance.fonts().put(size, allocate(forge.assets.FSkinFont.class));
        }
        previousGraphics = com.badlogic.gdx.Gdx.graphics;
        com.badlogic.gdx.Gdx.graphics = (com.badlogic.gdx.Graphics) Proxy.newProxyInstance(
                com.badlogic.gdx.Graphics.class.getClassLoader(), new Class<?>[]{com.badlogic.gdx.Graphics.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getWidth": return 1280;
                        case "getHeight": return 720;
                        case "getDensity": return 1f;
                        case "getPpcX":
                        case "getPpcY": return 38f;
                        default: throw new UnsupportedOperationException(method.getName());
                    }
                });
    }

    @AfterMethod
    public void restoreAssets() {
        Assets.instance = previousAssets;
        com.badlogic.gdx.Gdx.graphics = previousGraphics;
    }

    @Test
    public void limitedBasicsNeverEnterCampaignInventoryHandling() throws Exception {
        for (boolean expedition : new boolean[]{false, true}) {
            CampaignState previous = CampaignState.instance();
            try {
                CampaignState.setInstance(new CampaignState());
                if (expedition) {
                    CampaignState.instance().enterExpedition("test", newPlayer(deckOf(card("Plains", "TMP"), 40)));
                }
                HeadlessEditor editor = allocate(HeadlessEditor.class);
                editor.limited = true;
                editor.main = allocate(HeadlessMainPage.class);
                editor.main.cards = new CardPool();
                CardPool lands = new CardPool();
                lands.add(card("Plains", "TMP"), 17);

                editor.addChosenBasicLands(lands);

                Assert.assertEquals(editor.main.cards.count(card("Plains", "TMP")), 17);
                Assert.assertFalse(editor.inventoryReached,
                        "Limited basics must not fall through into campaign inventory acquisition");
            } finally {
                CampaignState.setInstance(previous);
            }
        }
    }

    @Test
    public void ordinaryBasicsStillUseInventoryButAreBlockedOnExpeditions() throws Exception {
        CampaignState previous = CampaignState.instance();
        try {
            CampaignState.setInstance(new CampaignState());
            HeadlessEditor editor = allocate(HeadlessEditor.class);
            editor.addChosenBasicLands(new CardPool());
            Assert.assertTrue(editor.inventoryReached);
            editor.inventoryReached = false;
            CampaignState.instance().enterExpedition("test", newPlayer(deckOf(card("Plains", "TMP"), 40)));
            editor.addChosenBasicLands(new CardPool());
            Assert.assertFalse(editor.inventoryReached);
        } finally {
            CampaignState.setInstance(previous);
        }
    }

    private static class HeadlessEditor extends AdventureDeckEditor {
        boolean limited;
        boolean inventoryReached;
        HeadlessMainPage main;

        private HeadlessEditor() { super((Deck) null); }

        @Override public boolean isLimitedEditor() { return limited; }
        @Override protected DeckSectionPage getMainDeckPage() { return main; }
        @Override protected CatalogPage getCatalogPage() {
            inventoryReached = true;
            return null;
        }
        @Override public void addChosenBasicLands(CardPool lands) { super.addChosenBasicLands(lands); }
    }

    private static class HeadlessMainPage extends FDeckEditor.DeckSectionPage {
        CardPool cards;

        private HeadlessMainPage() { super(null, DeckSection.Main); }

        @Override public void addCards(Iterable<Map.Entry<PaperCard, Integer>> added) {
            cards.addAll(added);
        }
    }

    private static <T> T allocate(Class<T> type) throws Exception {
        // Skip GL/skin construction only. Exercise the real Adventure override and
        // superclass dispatch, substituting an in-memory sink for the rendered page.
        Class<?> unsafe = Class.forName("sun.misc.Unsafe");
        Field singleton = unsafe.getDeclaredField("theUnsafe");
        singleton.setAccessible(true);
        return type.cast(unsafe.getMethod("allocateInstance", Class.class).invoke(singleton.get(null), type));
    }
}
