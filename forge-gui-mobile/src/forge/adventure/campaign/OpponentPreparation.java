package forge.adventure.campaign;

import forge.deck.Deck;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * One UI-thread encounter transaction may wait for a read-only card pool.
 * Only that load runs on the worker; selection and campaign mutations stay on UI.
 * A future cancel action can invalidate current without interrupting shared card reads.
 */
final class OpponentPreparation {
    static final class PoolRequired extends RuntimeException {
        private final Runnable load;
        PoolRequired(Runnable load) {
            super(null, null, false, false);
            this.load = load;
        }
    }

    private final Consumer<Runnable> worker;
    private final Consumer<Runnable> ui;
    private boolean pending;

    OpponentPreparation(Consumer<Runnable> worker, Consumer<Runnable> ui) {
        this.worker = worker;
        this.ui = ui;
    }

    void start(Supplier<Deck> select, Function<Deck, Deck> build, BooleanSupplier current,
               Runnable show, Runnable hide, Consumer<Deck> ready, Consumer<Throwable> failed) {
        if (pending) return;
        Deck template;
        try {
            template = select.get();
        } catch (PoolRequired pool) {
            waitForPool(pool, current, show, hide,
                    () -> start(select, build, current, show, hide, ready, failed), failed);
            return;
        } catch (Throwable error) {
            failed.accept(error);
            return;
        }
        Deck prepared;
        try {
            prepared = build.apply(template);
        } catch (PoolRequired pool) {
            waitForPool(pool, current, show, hide, () -> {
                Deck resumed;
                try { resumed = build.apply(template); }
                catch (Throwable error) { failed.accept(error); return; }
                ready.accept(resumed);
            }, failed);
            return;
        } catch (Throwable error) {
            failed.accept(error);
            return;
        }
        ready.accept(prepared);
    }

    private void waitForPool(PoolRequired pool, BooleanSupplier current, Runnable show,
                             Runnable hide, Runnable resume, Consumer<Throwable> failed) {
        pending = true;
        try {
            show.run();
            worker.accept(() -> {
                Throwable failure = null;
                try { pool.load.run(); } catch (Throwable error) { failure = error; }
                final Throwable result = failure;
                ui.accept(() -> {
                    pending = false;
                    hide.run(); // restore input before resuming selection or its duel transition
                    if (!current.getAsBoolean()) return;
                    if (result != null) { failed.accept(result); return; }
                    resume.run();
                });
            });
        } catch (Throwable error) {
            pending = false;
            hide.run();
            failed.accept(error);
        }
    }
}
