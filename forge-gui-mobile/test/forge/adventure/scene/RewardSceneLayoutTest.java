package forge.adventure.scene;

import org.testng.annotations.Test;

import static org.testng.Assert.*;

public class RewardSceneLayoutTest {
    @Test public void portraitFourRewardsStayInsideTheirContainerAfterAspectAdjustment() {
        // The 260x405 portrait area selects two columns of 178-high cards, then scales height by .9.
        float width = RewardScene.adjustedCardWidth(160.2f, 1.28f, 260, 2);
        assertEquals(width, 130f, 0.001f);
        float left = 5 + (260 - 2 * width) / 2;
        assertTrue(left >= 5, "Aspect adjustment must not push the first column outside the container");
        assertTrue(left + 2 * width <= 265.001f, "Last column must remain inside the container");
    }

    @Test public void fittingLandscapeCardsKeepTheirConfiguredSize() {
        assertEquals(RewardScene.adjustedCardWidth(137.5f, 1, 405, 3), 100f, 0.001f);
        assertEquals(RewardScene.adjustedCardWidth(137.5f, 0.8f, 405, 3), 80f, 0.001f);
    }

    @Test public void customEnlargementCannotOverflowAnyColumnCount() {
        assertEquals(RewardScene.adjustedCardWidth(137.5f, 4, 260, 1), 260f, 0.001f);
        assertEquals(RewardScene.adjustedCardWidth(137.5f, 4, 405, 3), 135f, 0.001f);
    }
}
