package forge.adventure.stage;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.Stage;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class GameStagePauseTest {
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
