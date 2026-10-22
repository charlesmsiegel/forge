package forge.adventure.campaign;

import forge.adventure.data.AdventureEventData;
import forge.adventure.player.AdventurePlayer;
import forge.adventure.util.AdventureEventController.EventFormat;
import forge.adventure.util.AdventureEventController.EventStatus;
import forge.deck.DeckSection;
import forge.model.CardBlock;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;
import java.io.*;
import static org.testng.Assert.*;

public class CampaignLimitedTest extends AdventureTestBase {
    @BeforeMethod public void resetState() { CampaignState.setInstance(new CampaignState()); }
    @AfterMethod public void clearState() { CampaignState.setInstance(new CampaignState()); }
    private AdventureEventData event(EventFormat format) {
        AdventureEventData event = new AdventureEventData(123L, format, (CardBlock)null);
        event.eventStatus = EventStatus.Completed;
        event.matchesWon = 0; event.matchesLost = 1;
        event.rewardDeck = deckOf(card("Muscle Sliver", "TMP"), 2, card("Island", "TMP"), 1);
        event.rewardDeck.getOrCreate(DeckSection.Sideboard).add(card("Shock", "STH"), 3);
        event.registeredDeck = deckOf(card("Island", "TMP"), 40);
        return event;
    }
    private AdventurePlayer player() { return newPlayer(deckOf(card("Island", "TMP"), 40)); }
    @Test public void eventEditionFormattingIsPresentationOnlyAndPreservesPrizeTiers() throws Exception {
        for (EventFormat format : new EventFormat[]{EventFormat.Draft, EventFormat.Sealed}) {
            AdventureEventData event = event(format);
            event.cardBlock = forge.model.FModel.getBlocks().get("Tempest");
            event.participants = new AdventureEventData.AdventureEventParticipant[8];
            event.eventRules = new AdventureEventData.AdventureEventRules(format,
                    AdventureEventData.PairingStyle.SingleElimination, 1f);
            event.packConfiguration = new String[]{"TMP", "STH", "EXO"};
            forge.deck.Deck[] packs = new forge.deck.Deck[3];
            for (int i = 0; i < packs.length; i++) {
                packs[i] = new forge.deck.Deck();
                packs[i].setComment(event.packConfiguration[i]);
            }
            var field = AdventureEventData.class.getDeclaredField("rewardPacks");
            field.setAccessible(true);
            field.set(event, packs);
            String plain = event.getDescription(null);
            var seen = new java.util.ArrayList<String>();
            String formatted = event.getDescription(null, code -> { seen.add(code); return "<" + code + ">"; });
            assertEquals(seen, java.util.List.of("TMP", "STH", "EXO", "STH", "EXO", "TMP"));
            assertTrue(formatted.contains("<TMP>, <STH>, <EXO>"), formatted);
            assertTrue(formatted.contains("<STH> Booster, <EXO> Booster"), formatted);
            assertTrue(formatted.endsWith("<TMP> Booster"), formatted);
            assertEquals(event.description, plain, "UI tokens must never enter serialized description data");
            assertEquals(event.packConfiguration, new String[]{"TMP", "STH", "EXO"});
            for (int i = 0; i < packs.length; i++) assertEquals(packs[i].getComment(), event.packConfiguration[i]);
            assertEquals(event.getDescription(null), plain);
        }
    }
    @Test public void draftPreviewAssignsEachPrizePackToItsActualWinTier() throws Exception {
        AdventureEventData event = event(EventFormat.Draft);
        event.cardBlock = forge.model.FModel.getBlocks().get("Tempest");
        event.participants = new AdventureEventData.AdventureEventParticipant[8];
        event.eventRules = new AdventureEventData.AdventureEventRules(EventFormat.Draft,
                AdventureEventData.PairingStyle.SingleElimination, 1f);
        forge.deck.Deck[] packs = new forge.deck.Deck[3];
        String[] editions = {"TMP", "STH", "EXO"};
        for (int i = 0; i < packs.length; i++) {
            packs[i] = new forge.deck.Deck();
            packs[i].setComment(editions[i]);
        }
        var rewardPacks = AdventureEventData.class.getDeclaredField("rewardPacks");
        rewardPacks.setAccessible(true);
        rewardPacks.set(event, packs);

        String preview = event.getDescription(null);
        assertTrue(preview.contains("1+ round wins: STH Booster, EXO Booster"), preview);
        assertTrue(preview.contains("0 round wins: TMP Booster"), preview);
    }
    @Test public void repeatedFinalizationRecordsEachRegisteredEventOnlyOnce() {
        AdventurePlayer player = forge.adventure.util.Current.player();
        var oldEvents = new java.util.ArrayList<>(player.getEvents());
        var oldStatistics = player.getStatistic().save();
        oldStatistics.storeObject("completedEvents", new java.util.ArrayList<>(
                (java.util.List<?>) oldStatistics.readObject("completedEvents")));
        oldStatistics.storeObject("winLossRecord", new java.util.HashMap<>(
                (java.util.Map<?, ?>) oldStatistics.readObject("winLossRecord")));
        player.getEvents().clear();
        player.getStatistic().load(null);
        try {
            AdventureEventData first = event(EventFormat.Sealed);
            first.eventStatus = EventStatus.Awarded;
            player.addEvent(first);
            var controller = forge.adventure.util.AdventureEventController.instance();
            controller.finalizeEvent(first);
            controller.finalizeEvent(first);
            controller.finalizeEvent(first);
            assertTrue(player.getEvents().isEmpty());
            assertEquals(player.getStatistic().eventMatchLosses(), 1,
                    "Refresh and Back callbacks must not count the same event again");
            AdventureEventData second = event(EventFormat.Sealed);
            second.eventStatus = EventStatus.Awarded;
            player.addEvent(second);
            controller.finalizeEvent(second);
            assertEquals(player.getStatistic().eventMatchLosses(), 2,
                    "Distinct registered events count even if their seeds match");
        } finally {
            player.getEvents().clear();
            player.getEvents().addAll(oldEvents);
            player.getStatistic().load(oldStatistics);
        }
    }
    @Test public void losingParticipantsKeepTheActualPoolAsPhysicalCards() {
        AdventurePlayer player = player(); AdventureEventData event = event(EventFormat.Sealed);
        assertEquals(CampaignLimited.claimPool(event, player), 6);
        assertEquals(player.getCards().count(card("Muscle Sliver", "TMP")), 2);
        assertEquals(player.getCards().count(card("Shock", "STH")), 3);
        assertEquals(player.getCards().count(card("Island", "TMP")), 41, "Only the opened basic is kept; virtual deck lands are excluded");
        assertEquals(CampaignState.instance().ownedCopies(player).size(), 46);
        assertEquals(CampaignLimited.claimPool(event, player), 0);
    }
    @Test public void claimedGuardSurvivesEventSerialization() throws Exception {
        AdventurePlayer player = player(); AdventureEventData event = event(EventFormat.Draft);
        assertEquals(CampaignLimited.claimPool(event, player), 6);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) { out.writeObject(event); }
        AdventureEventData loaded;
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            loaded = (AdventureEventData)in.readObject();
        }
        assertEquals(CampaignLimited.claimPool(loaded, player), 0);
        assertEquals(player.getCards().countAll(), 46);
    }
    @Test public void eventCardsJoinCarriedAvailabilityDuringExpeditions() {
        AdventurePlayer player = player(); CampaignState state = CampaignState.instance();
        state.enterExpedition("limited-test", player);
        assertEquals(CampaignLimited.claimPool(event(EventFormat.Draft), player), 6);
        assertEquals(state.expedition().getAcquired().countAll(), 6);
        assertEquals(state.availableCards(player).countAll(), 46);
    }
    @Test public void withdrawalRetainsOnlyActualPicksAndPhantomRetainsNothing() {
        AdventurePlayer player = player(); AdventureEventData event = event(EventFormat.Draft);
        event.eventStatus = EventStatus.Abandoned; event.rewardDeck = null;
        event.registeredDeck = deckOf(card("Shock", "STH"), 2, card("Island", "TMP").getNoSellVersion(), 20);
        assertEquals(CampaignLimited.claimPool(event, player), 2);
        AdventureEventData phantom = event(EventFormat.Sealed); phantom.campaignPhantom = true;
        assertEquals(CampaignLimited.claimPool(phantom, player), 0);
        AdventureEventData unpaid = event(EventFormat.Sealed); unpaid.eventStatus = EventStatus.Available;
        assertThrows(IllegalStateException.class, () -> CampaignLimited.claimPool(unpaid, player));
    }
    @Test public void organizerResumesPaidEventsAndValidatesHistoricalSetsBeforeRegistration() {
        AdventurePlayer player = player(); CampaignConfig config = CampaignConfig.instance();
        CampaignConfig.LimitedOrganizer organizer = new CampaignConfig.LimitedOrganizer();
        organizer.id = "rath-limited"; organizer.name = "Rath Organizers"; organizer.block = "Tempest";
        AdventureEventData created = CampaignLimited.createOrResume(player, organizer, "world-1|tempest", 901, EventFormat.Sealed, 20000);
        assertEquals(created.packConfiguration.length, 6);
        assertNotEquals(created.eventSeed, 0L, "The chosen event seed must be saved, including negative seeds");
        assertEquals(player.getEvents().size(), 1);
        created.eventStatus = EventStatus.Entered;
        assertSame(CampaignLimited.createOrResume(player, organizer, "world-1|tempest", 901, EventFormat.Draft, 20001), created);
        assertEquals(player.getEvents().size(), 1);
        CampaignConfig subset = new CampaignConfig(); subset.campaignId = config.campaignId;
        subset.universe.allowedEditions = new String[]{"STH"};
        CampaignState.instance().initializeUniverse(subset, new forge.adventure.data.ConfigData());
        assertThrows(IllegalArgumentException.class, () -> CampaignLimited.createOrResume(player, organizer, "world-2|tempest", 901, EventFormat.Draft, 20000));
        assertEquals(player.getEvents().size(), 1, "Rejected product must not register an event");
    }

}
