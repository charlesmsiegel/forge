package forge.adventure.character;

import com.badlogic.gdx.math.Rectangle;
import org.testng.annotations.Test;

import static org.testng.Assert.*;

public class CharacterFootprintTest {
    @Test public void entranceOverlapSurvivesTemporaryCollisionImmunityAndPositionRefresh() {
        CharacterSprite player = new CharacterSprite(null);
        player.setBounds(20, 30, 16, 16);
        Rectangle entrance = new Rectangle(20, 20, 32, 32);
        assertTrue(player.overlapsFootprint(entrance));
        player.clearCollisionHeight();
        assertFalse(player.collideWith(entrance), "Encounter immunity remains active");
        assertTrue(player.overlapsFootprint(entrance), "Return suppression must not depend on immunity");
        player.setPosition(21, 31);
        assertTrue(player.overlapsFootprint(entrance), "Refreshing position during immunity retains the physical footprint");
        assertFalse(player.collideWith(entrance));
        player.resetCollisionHeight();
        assertTrue(player.overlapsFootprint(entrance));
        player.setPosition(60, 60);
        assertFalse(player.overlapsFootprint(entrance), "Walking clear permits later deliberate re-entry");
    }

    @Test public void footprintUsesFeetNotTheFullArtwork() {
        CharacterSprite player = new CharacterSprite(null);
        player.setBounds(20, 30, 16, 16);
        assertFalse(player.overlapsFootprint(new Rectangle(20, 40, 32, 10)));
        assertFalse(player.overlapsFootprint(new Rectangle(20, 30, 3, 4)));
        assertTrue(player.overlapsFootprint(new Rectangle(25, 31, 1, 1)));
    }
}
