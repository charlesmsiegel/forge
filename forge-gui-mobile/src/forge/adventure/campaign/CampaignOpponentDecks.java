package forge.adventure.campaign;

import forge.StaticData;
import forge.Forge;
import forge.adventure.character.EnemySprite;
import forge.adventure.stage.GameStage;
import forge.adventure.stage.MapStage;
import forge.adventure.util.Current;
import forge.deck.Deck;
import forge.gui.FThreads;
import forge.item.PaperCard;
import java.util.*;
import java.util.function.Function;
import java.util.function.Supplier;

/** Shared selection path for the actual duel and targeted-ante preview. */
public final class CampaignOpponentDecks {
    private CampaignOpponentDecks() { }
    private static final Map<CardUniverse, List<PaperCard>> pools = new WeakHashMap<>();
    private static final OpponentPreparation preparation = new OpponentPreparation(
            FThreads::invokeInBackgroundThread, FThreads::invokeInEdtLater);

    public static void prepare(GameStage stage, EnemySprite enemy, Runnable ready, Runnable unavailable) {
        CampaignConfig config = CampaignConfig.instance();
        if (!config.isActive() || enemy.campaignEncounter().deck(() -> null) != null) {
            ready.run();
            return;
        }
        CampaignState state = CampaignState.instance();
        CardUniverse universe = state.universeFor(config);
        var scene = Forge.getCurrentScene();
        String rivalId = enemy.campaignRivalId;
        boolean frozen = Forge.advFreezePlayerControls;
        preparation.start(() -> prepareTemplate(universe, () -> {
                config.validateBalance();
                boolean genetic = forge.adventure.util.Config.instance().getConfigData().enableGeneticAI
                        && (Current.player().isUsingCustomDeck() || Current.player().isHardorInsaneDifficulty());
                return enemy.getData().copyPlayerDeck ? Current.player().getSelectedDeck()
                        : enemy.getData().generateDeck(Current.player().isFantasyMode(), genetic);
            }), template -> generate(enemy, () -> template, CampaignOpponentDecks::readyPool),
            () -> Forge.getCurrentScene() == scene && CampaignState.instance() == state
                    && CampaignConfig.instance() == config && state.universeFor(config) == universe
                    && enemy.getStage() == stage && Objects.equals(enemy.campaignRivalId, rivalId),
            () -> {
                Forge.advFreezePlayerControls = true;
                stage.stop();
                // Adventure renders its scene/HUD, not Forge's FOverlay stack.
                stage.showOptionsDialog("Preparing opponent...", List.of(), List.of());
            },
            () -> { stage.hideDialog(); Forge.advFreezePlayerControls = frozen; },
            deck -> { enemy.campaignEncounter().deck(() -> deck); ready.run(); }, error -> {
            enemy.campaignEncounter().clear();
            enemy.freezeMovement();
            if (stage instanceof MapStage map) map.resetPosition();
            if (!(error instanceof IllegalArgumentException)) error.printStackTrace();
            unavailable.run();
            stage.showOptionsDialog("[RED]Opponent unavailable.[WHITE]\n" + error.getMessage(),
                    List.of("Back"), List.of(() -> { }));
        });
    }

    static Deck prepareTemplate(CardUniverse universe, Supplier<Deck> select) {
        // JSON templates use RewardData, which otherwise resolves the entire universe
        // synchronously. Warm the same read-only pool before any random selection or
        // campaign mutation; retrying this boundary cannot reroll a chosen template.
        if (universe != null) readyPool(universe);
        return select.get();
    }

    public static Deck generate(EnemySprite enemy, Supplier<Deck> selectTemplate) {
        return generate(enemy, selectTemplate, CampaignOpponentDecks::pool);
    }

    static Deck generate(EnemySprite enemy, Supplier<Deck> selectTemplate,
                         Function<CardUniverse, List<PaperCard>> available) {
        Deck template = selectTemplate.get();
        CampaignConfig config = CampaignConfig.instance();
        CardUniverse universe = CampaignState.instance().universeFor(config);
        if (template == null && config.isActive())
            throw new IllegalArgumentException("Missing opponent deck for " + enemy.getData().getName() + ". Repair its configured deck path before fighting.");
        if (universe == null) return template;
        if (enemy.campaignStoryEncounter != null && CampaignStory.encounter(config, enemy.campaignStoryEncounter).cards.length > 0)
            return CampaignStory.deck(config, enemy.campaignStoryEncounter, universe, () -> available.apply(universe));
        if (enemy.campaignLandmarkSlot != null)
            return CampaignLandmarks.encounterDeck(template, CampaignState.instance().seededLegends().entry(enemy.campaignLandmarkSlot), universe, () -> available.apply(universe));
        if (enemy.getData().copyPlayerDeck || enemy.campaignStoryEncounter != null
                || Arrays.asList(enemy.getData().questTags).contains("Historical")) return template;
        Rival rival = CampaignState.instance().rivals().byId(enemy.campaignRivalId);
        WorldDeeds deeds = CampaignState.instance().deeds();
        if (rival != null) rival.advanceForWorld(deeds);
        int tier = rival == null ? (deeds.has("seal.broken") ? config.rivals.sealTier : deeds.has("shandalar.champion") ? config.rivals.championTier : 0) : rival.upgradeTier();
        tier = Math.max(tier, config.difficulty.ordinaryTierFloor);
        long seed = rival == null ? enemy.getData().name.hashCode() : rival.deckSeed();
        Collection<PaperCard> pool = tier == 0 && template.getMain().toFlatList().stream().allMatch(c -> universe.allowsPrinting(c) && !c.getRules().isUnsupported())
                ? template.getMain().toFlatList() : available.apply(universe);
        return rival == null ? EnemyDeckPolicy.adapt(template, universe, pool, seed, tier, config.rivals.rarityUpgradeSlotsPerTier)
                : rival.opponentDeck(template, universe, pool);
    }

    private static List<PaperCard> readyPool(CardUniverse universe) {
        synchronized (pools) {
            List<PaperCard> ready = pools.get(universe);
            if (ready != null) return ready;
        }
        throw new OpponentPreparation.PoolRequired(() -> pool(universe));
    }

    static List<PaperCard> pool(CardUniverse universe) {
        synchronized (pools) {
            List<PaperCard> ready = pools.get(universe);
            if (ready != null) return ready;
        }
        // Card I/O must not hold the cache monitor: UI lookups must never wait on it.
        List<PaperCard> cards = new ArrayList<>();
        for (String name : universe.legalNames())
            for (PaperCard printing : StaticData.instance().getCommonCards().getAllCardsNoAlt(name))
                if (universe.allowsPrinting(printing)) { cards.add(printing); break; }
        // Expansions without basics still use the saved universe's infrastructure exception.
        for (String name : List.of("Plains", "Island", "Swamp", "Mountain", "Forest", "Wastes"))
            for (PaperCard printing : StaticData.instance().getCommonCards().getAllCardsNoAlt(name))
                if (universe.allowsPrinting(printing)) { cards.add(printing); break; }
        synchronized (pools) {
            return pools.computeIfAbsent(universe, ignored -> List.copyOf(cards));
        }
    }
}
