package forge.adventure.campaign;

import forge.adventure.data.ConfigData;
import forge.deck.Deck;
import forge.item.PaperCard;
import org.testng.annotations.Test;
import java.util.ArrayDeque;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import static org.testng.Assert.*;

public class OpponentPoolLoadingTest extends AdventureTestBase {
    @Test
    public void realStorySubstitutionDefersOnlyThePoolAndPreservesLegalDeck() {
        CampaignConfig config = CampaignConfig.load(PLANE_DIR + "campaign.json");
        config.universe.allowedEditions = new String[]{"STH"};
        CardUniverse universe = CardUniverse.capture(config, new ConfigData());
        ArrayDeque<Runnable> worker = new ArrayDeque<>();
        ArrayDeque<Runnable> ui = new ArrayDeque<>();
        AtomicReference<List<PaperCard>> pool = new AtomicReference<>();
        AtomicReference<Deck> result = new AtomicReference<>();
        Supplier<List<PaperCard>> available = () -> {
            if (pool.get() == null) throw new OpponentPreparation.PoolRequired(
                    () -> pool.set(CampaignOpponentDecks.pool(universe)));
            return pool.get();
        };
        new OpponentPreparation(worker::add, ui::add).start(Deck::new,
                template -> CampaignStory.deck(config, "guardian-black", universe, available),
                () -> true, () -> { }, () -> { }, result::set, error -> fail("Preparation failed", error));
        assertEquals(worker.size(), 1, "a missing authored printing must request the deferred pool");
        assertNull(pool.get());
        assertNull(result.get());
        worker.remove().run();
        assertNotNull(pool.get());
        assertNull(result.get());
        ui.remove().run();
        Deck prepared = result.get();
        assertEquals(prepared.getMain().countAll(), 60);
        assertTrue(prepared.getMain().toFlatList().stream().allMatch(universe::allowsPrinting));
        assertTrue(prepared.getMain().toFlatList().stream().anyMatch(c -> c.getRules().getType().isCreature()));
        assertEquals(prepared.getMain(), CampaignStory.deck(config, "guardian-black", universe).getMain(),
                "loading must not change deterministic substitutions");
    }
}
