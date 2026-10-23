package forge.adventure.campaign;

import forge.adventure.data.ConfigData;
import forge.adventure.util.CardUtil;
import org.testng.annotations.Test;

import static org.testng.Assert.*;

public class CampaignGenerationPoolTest extends AdventureTestBase {
    @Test public void generationIncludesUnloadedNamesFromTheFrozenUniverse() {
        CampaignConfig previousConfig = CampaignConfig.instance();
        CampaignState previousState = CampaignState.instance();
        try {
            CampaignConfig config = CampaignConfig.load(PLANE_DIR + "campaign.json");
            config.universe.preset = "Custom";
            config.universe.allowedEditions = new String[]{"STH"};
            config.cards.bannedCards = new String[]{"Shock"};
            CampaignConfig.setInstance(config);
            CampaignState state = new CampaignState();
            CampaignState.setInstance(state);
            state.initializeUniverse(config, new ConfigData());
            // Capture the consumer's pool BEFORE resolving this black printing. On a cold lazy
            // database, iterating only loaded unique cards omits it (and may omit every black spell).
            var pool = CardUtil.getFullCardPool(false);
            var blackSpell = card("Bottomless Pit", "STH");
            assertTrue(pool.stream().anyMatch(c -> c.getName().equals(blackSpell.getName())),
                    "Generation must include legal names not previously loaded by the starter or UI");
            assertTrue(pool.stream().allMatch(state.universeFor(config)::allowsPrinting));
            assertFalse(pool.stream().anyMatch(c -> c.getName().equals("Shock")));
            assertEquals(pool.stream().map(c -> c.getName()).distinct().count(), (long) pool.size(),
                    "Unique generation pool must not weight names by number of printings");
        } finally {
            CampaignConfig.setInstance(previousConfig);
            CampaignState.setInstance(previousState);
        }
    }
}
