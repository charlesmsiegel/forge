package forge.adventure.campaign;

import forge.deck.Deck;
import org.testng.annotations.Test;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import static org.testng.Assert.*;

public class OpponentPreparationTest {
    private static final class Harness {
        final ArrayDeque<Runnable> worker = new ArrayDeque<>();
        final ArrayDeque<Runnable> ui = new ArrayDeque<>();
        final OpponentPreparation preparation = new OpponentPreparation(worker::add, ui::add);
        final List<String> events = new ArrayList<>();
        final AtomicInteger rolls = new AtomicInteger();
        boolean current = true;
        boolean loaded;
        Deck selected;

        void start(Function<Deck, Deck> build) {
            preparation.start(() -> { rolls.incrementAndGet(); return new Deck("selected"); }, build,
                    () -> current, () -> events.add("show"), () -> events.add("hide"),
                    deck -> { selected = deck; events.add("ready"); }, error -> events.add("failed"));
        }

        Deck needsPool(Deck deck) {
            if (!loaded) throw new OpponentPreparation.PoolRequired(() -> loaded = true);
            return deck;
        }
    }

    @Test
    public void coldPoolRunsOffUiAndResumesSameSelectionExactlyOnce() {
        Harness h = new Harness();
        List<Deck> templates = new ArrayList<>();
        h.start(deck -> { templates.add(deck); return h.needsPool(deck); });
        h.start(h::needsPool); // repeated collision while the first request is outstanding
        assertEquals(h.rolls.get(), 1);
        assertEquals(h.worker.size(), 1);
        assertEquals(h.events, List.of("show"));
        assertFalse(h.loaded);
        h.worker.remove().run();
        assertTrue(h.loaded);
        assertNull(h.selected, "worker must not publish a deck or start a duel");
        assertEquals(templates.size(), 1, "rival/deck mutations stay off the worker");
        h.ui.remove().run();
        assertEquals(h.events, List.of("show", "hide", "ready"));
        assertEquals(h.rolls.get(), 1);
        assertSame(templates.get(0), templates.get(1));
        assertSame(h.selected, templates.get(0));
    }

    @Test
    public void coldSelectionDependencyLoadsBeforeAnyTemplateRoll() {
        Harness h = new Harness();
        h.preparation.start(() -> {
            h.needsPool(null);
            h.rolls.incrementAndGet();
            return new Deck("selected");
        }, Function.identity(), () -> h.current,
                () -> h.events.add("show"), () -> h.events.add("hide"),
                deck -> { h.selected = deck; h.events.add("ready"); },
                error -> h.events.add("failed"));
        assertEquals(h.events, List.of("show"));
        assertEquals(h.rolls.get(), 0);
        h.worker.remove().run();
        assertEquals(h.rolls.get(), 0, "selection must remain on UI");
        h.ui.remove().run();
        assertEquals(h.rolls.get(), 1);
        assertEquals(h.events, List.of("show", "hide", "ready"));
        assertNotNull(h.selected);
    }

    @Test
    public void readyDeckDoesNotStartWorkerOrShowLoading() {
        Harness h = new Harness();
        h.start(Function.identity());
        assertEquals(h.events, List.of("ready"));
        assertTrue(h.worker.isEmpty());
        assertEquals(h.rolls.get(), 1);
    }

    @Test
    public void staleCompletionRestoresControlsWithoutBuildingOrStartingDuel() {
        Harness h = new Harness();
        AtomicInteger builds = new AtomicInteger();
        h.start(deck -> { builds.incrementAndGet(); return h.needsPool(deck); });
        h.current = false;
        h.worker.remove().run();
        h.ui.remove().run();
        assertEquals(h.events, List.of("show", "hide"));
        assertEquals(builds.get(), 1);
        assertNull(h.selected);
        h.current = true;
        h.start(Function.identity());
        assertEquals(h.events, List.of("show", "hide", "ready"));
    }

    @Test
    public void loadFailureCleansUpOnUiAndAllowsRetry() {
        Harness h = new Harness();
        h.start(deck -> { throw new OpponentPreparation.PoolRequired(() -> { throw new IllegalStateException("read failed"); }); });
        h.worker.remove().run();
        assertEquals(h.events, List.of("show"));
        h.ui.remove().run();
        assertEquals(h.events, List.of("show", "hide", "failed"));
        h.start(Function.identity());
        assertEquals(h.events, List.of("show", "hide", "failed", "ready"));
    }

    @Test
    public void resumedBuildFailureCleansUpBeforeReportingUnavailable() {
        Harness h = new Harness();
        h.start(deck -> { h.needsPool(deck); throw new IllegalArgumentException("no legal deck"); });
        h.worker.remove().run();
        h.ui.remove().run();
        assertEquals(h.events, List.of("show", "hide", "failed"));
        assertNull(h.selected);
    }

    @Test
    public void executorRejectionAlsoRestoresControls() {
        List<String> events = new ArrayList<>();
        OpponentPreparation preparation = new OpponentPreparation(task -> {
            throw new java.util.concurrent.RejectedExecutionException();
        }, Runnable::run);
        preparation.start(Deck::new, deck -> { throw new OpponentPreparation.PoolRequired(() -> { }); },
                () -> true, () -> events.add("show"), () -> events.add("hide"),
                deck -> events.add("ready"), error -> events.add("failed"));
        assertEquals(events, List.of("show", "hide", "failed"));
    }
}
