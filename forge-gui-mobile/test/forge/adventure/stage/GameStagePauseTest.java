package forge.adventure.stage;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.math.Vector2;
import forge.adventure.character.PlayerSprite;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class GameStagePauseTest {
    @Test
    public void hudNavigationCannotInterruptPendingMapOrWorldResult() throws Exception {
        withStage(stage -> {
            MapStage previousMap = MapStage.instance;
            boolean previousFreeze = forge.Forge.advFreezePlayerControls;
            try {
                forge.Forge.advFreezePlayerControls = false;
                MapStage map = allocate(MapStage.class);
                GameHUD hud = allocate(GameHUD.class);
                MapStage.instance = map;
                set(GameHUD.class, hud, "gameStage", stage);
                for (boolean inMap : new boolean[]{true, false}) {
                    set(MapStage.class, map, "isInMap", inMap);
                    GameStage active = inMap ? map : stage;
                    set(GameStage.class, active, "animationTimeout", -1f);
                    Runnable reward = () -> { };
                    active.onEndAction = reward;
                    for (String action : new String[]{"menu", "openDeck", "openInventory", "openMap",
                            "logbook", "exitToWorldMap", "bookmark"}) {
                        var method = GameHUD.class.getDeclaredMethod(action);
                        method.setAccessible(true);
                        try {
                            method.invoke(hud);
                        } catch (java.lang.reflect.InvocationTargetException error) {
                            Assert.fail(action + " must be rejected before accessing HUD/navigation state", error.getCause());
                        }
                        Assert.assertSame(active.onEndAction, reward);
                    }
                }
            } finally {
                MapStage.instance = previousMap;
                forge.Forge.advFreezePlayerControls = previousFreeze;
            }
        });
    }

    private static <T> T allocate(Class<T> type) throws Exception {
        Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        Field singleton = unsafeClass.getDeclaredField("theUnsafe");
        singleton.setAccessible(true);
        return type.cast(unsafeClass.getMethod("allocateInstance", Class.class).invoke(singleton.get(null), type));
    }
    @Test
    public void idlePauseCannotDiscardPendingReward() throws Exception {
        withStage(stage -> {
            AtomicInteger rewards = new AtomicInteger();
            stage.startPause(0.3f, rewards::incrementAndGet);
            stage.startPause(1f); // HUD playerIdle during the result animation.
            Assert.assertNotNull(stage.onEndAction, "An idle pause must retain the pending reward callback");
            stage.act(1.1f);
            stage.act(0.016f);
            Assert.assertEquals(rewards.get(), 1, "The earned result must settle exactly once");
            Assert.assertNull(stage.onEndAction);
        });
    }

    @Test
    public void expiredTimerStillBlocksInputUntilCallbackRuns() throws Exception {
        withStage(stage -> {
            stage.startPause(0.1f, () -> { });
            stage.act(0.2f);
            Assert.assertTrue(stage.isPaused(), "A ready result callback still owns the stage");
            stage.act(0.016f);
            Assert.assertFalse(stage.isPaused());
        });
    }
    @Test
    public void completedPauseDoesNotProcessOutgoingStageInput() throws Exception {
        withStage(stage -> {
            stage.onEndAction = () -> stage.completed = true;
            stage.act(0.016f);
            Assert.assertTrue(stage.completed);
            Assert.assertNull(stage.onEndAction);
        });
    }

    @Test
    public void callbackCanScheduleAnotherCallbackWithoutLosingIt() throws Exception {
        withStage(stage -> {
            AtomicInteger calls = new AtomicInteger();
            Runnable next = calls::incrementAndGet;
            stage.onEndAction = () -> {
                Assert.assertNull(stage.onEndAction, "Consume the old action before invoking it");
                calls.incrementAndGet();
                stage.onEndAction = next;
                stage.completed = true;
            };
            stage.act(0.016f);
            Assert.assertEquals(calls.get(), 1);
            Assert.assertSame(stage.onEndAction, next);
            stage.act(0.016f);
            Assert.assertEquals(calls.get(), 2);
            Assert.assertNull(stage.onEndAction);
        });
    }

    private static class OutgoingStage extends GameStage {
        boolean completed;

        @Override
        public boolean isPaused() {
            Assert.assertFalse(completed, "Outgoing stage must not process input after its pause action");
            return super.isPaused();
        }

        @Override
        protected void onActing(float delta) {
            Assert.fail("Outgoing stage must not run collision handling after its pause action");
        }
    }

    private interface StageCheck {
        void run(OutgoingStage stage) throws Exception;
    }

    private static void withStage(StageCheck check) throws Exception {
        Application previous = Gdx.app;
        try {
            Gdx.app = (Application) Proxy.newProxyInstance(Application.class.getClassLoader(),
                    new Class<?>[]{Application.class}, (proxy, method, args) -> {
                        if (method.getName().equals("getType")) {
                            return Application.ApplicationType.HeadlessDesktop;
                        }
                        throw new UnsupportedOperationException(method.getName());
                    });
            // Bypass the GL/skin/world-loading constructor, not act(): exercise the
            // real callback boundary with an empty Scene2D root and no map assets.
            Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
            Field singleton = unsafeClass.getDeclaredField("theUnsafe");
            singleton.setAccessible(true);
            OutgoingStage stage = (OutgoingStage) unsafeClass.getMethod("allocateInstance", Class.class)
                    .invoke(singleton.get(null), OutgoingStage.class);
            stage.player = (PlayerSprite) unsafeClass.getMethod("allocateInstance", Class.class)
                    .invoke(singleton.get(null), PlayerSprite.class);
            set(PlayerSprite.class, stage.player, "direction", new Vector2());
            set(Stage.class, stage, "pointerOverActors", new Actor[0]);
            set(Stage.class, stage, "root", new Group());
            set(GameStage.class, stage, "animationTimeout", -1f);
            stage.currentModifications = new HashMap<>();
            check.run(stage);
        } finally {
            Gdx.app = previous;
        }
    }

    private static void set(Class<?> owner, Object target, String name, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
