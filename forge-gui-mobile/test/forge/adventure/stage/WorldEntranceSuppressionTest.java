package forge.adventure.stage;

import com.badlogic.gdx.math.Rectangle;
import forge.adventure.character.CharacterSprite;
import forge.adventure.character.MapActor;
import forge.adventure.character.PlayerSprite;
import forge.adventure.pointofintrest.PointOfInterest;
import org.testng.annotations.Test;

import java.lang.reflect.Field;

import static org.testng.Assert.*;

public class WorldEntranceSuppressionTest {
    @Test public void immunityCannotForgetAnOverlappingReturnEntrance() throws Exception {
        // Bypass asset/GL constructors only; use the real movement bounds and collision handler.
        PlayerSprite player = allocate(PlayerSprite.class);
        set(MapActor.class, player, "boundingRect", new Rectangle());
        set(CharacterSprite.class, player, "footprintBounds", new Rectangle());
        player.resetCollisionHeight();
        player.setBounds(20, 30, 16, 16);
        PointOfInterest poi = allocate(PointOfInterest.class);
        set(PointOfInterest.class, poi, "questFlagsToActivate", new java.util.ArrayList<>());
        PointOfInterestMapSprite point = allocate(PointOfInterestMapSprite.class);
        set(PointOfInterestMapSprite.class, point, "pointOfInterest", poi);
        set(PointOfInterestMapSprite.class, point, "boundingRect", new Rectangle(20, 20, 32, 32));
        WorldStage stage = allocate(WorldStage.class);
        stage.player = player;
        stage.foregroundSprites = new SpriteGroup();
        stage.foregroundSprites.addActor(point);
        set(WorldStage.class, stage, "collidingPoint", point);

        player.clearCollisionHeight();
        player.setPosition(21, 31);
        assertFalse(stage.handlePointsOfInterestCollision());
        assertSame(get(WorldStage.class, stage, "collidingPoint"), point,
                "Temporary immunity must not release the return entrance");
        player.resetCollisionHeight();
        assertFalse(stage.handlePointsOfInterestCollision(), "Restoring collision must not re-enter");
        player.setPosition(60, 60);
        assertFalse(stage.handlePointsOfInterestCollision());
        assertNull(get(WorldStage.class, stage, "collidingPoint"), "Walking clear releases suppression");
    }

    private static <T> T allocate(Class<T> type) throws Exception {
        Class<?> unsafe = Class.forName("sun.misc.Unsafe");
        Field field = unsafe.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        return type.cast(unsafe.getMethod("allocateInstance", Class.class).invoke(field.get(null), type));
    }
    private static Object get(Class<?> owner, Object target, String name) throws Exception {
        Field field = owner.getDeclaredField(name); field.setAccessible(true); return field.get(target);
    }
    private static void set(Class<?> owner, Object target, String name, Object value) throws Exception {
        Field field = owner.getDeclaredField(name); field.setAccessible(true); field.set(target, value);
    }
}
