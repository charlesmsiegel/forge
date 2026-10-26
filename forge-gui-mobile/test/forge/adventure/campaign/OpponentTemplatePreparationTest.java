package forge.adventure.campaign;

import forge.adventure.data.ConfigData;
import forge.adventure.data.RewardData;
import forge.adventure.util.CardUtil;
import forge.deck.Deck;
import org.testng.annotations.Test;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import static org.testng.Assert.*;

public class OpponentTemplatePreparationTest extends AdventureTestBase {
    @Test
    public void coldJsonTemplateIsGeneratedOnceOnlyAfterPoolLoading() {
        CampaignConfig oldConfig = CampaignConfig.instance();
        CampaignState oldState = CampaignState.instance();
        CampaignConfig config = CampaignConfig.load(PLANE_DIR + "campaign.json");
        config.universe.allowedEditions = new String[]{"M10"};
        CampaignConfig.setInstance(config);
        CampaignState state = new CampaignState();
        CampaignState.setInstance(state);
        state.initializeUniverse(config, new ConfigData());
        RewardData.invalidateCardPool();
        try {
            CardUniverse universe = state.universeFor(config);
            var worker = new ArrayDeque<Runnable>();
            var ui = new ArrayDeque<Runnable>();
            var events = new ArrayList<String>();
            var selections = new AtomicInteger();
            var decks = new ArrayList<Deck>();
            var failures = new ArrayList<Throwable>();
            Thread uiThread = Thread.currentThread();
            new OpponentPreparation(worker::add, ui::add).start(
                    () -> CampaignOpponentDecks.prepareTemplate(universe, () -> {
                        assertSame(Thread.currentThread(), uiThread);
                        selections.incrementAndGet();
                        return CardUtil.getDeck("decks/standard/blackwizard_easy.json", true, false, "B", false, false);
                    }), Function.identity(), () -> true,
                    () -> events.add("show"), () -> events.add("hide"), decks::add, failures::add);
            assertTrue(failures.isEmpty(), failures.toString());
            assertEquals(events, List.of("show"));
            assertEquals(selections.get(), 0, "cold JSON must not resolve card scripts before feedback");
            worker.remove().run();
            assertEquals(selections.get(), 0, "worker loads cards, not templates or random choices");
            ui.remove().run();
            assertTrue(failures.isEmpty(), failures.toString());
            assertEquals(events, List.of("show", "hide"));
            assertEquals(selections.get(), 1);
            assertEquals(decks.size(), 1);
            assertTrue(decks.get(0).getMain().countAll() > 0, "actual JSON deck generation must complete");
        } finally {
            CampaignConfig.setInstance(oldConfig);
            CampaignState.setInstance(oldState);
            RewardData.invalidateCardPool();
        }
    }
}
