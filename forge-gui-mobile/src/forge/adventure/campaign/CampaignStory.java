package forge.adventure.campaign;

import forge.StaticData;
import forge.adventure.player.AdventurePlayer;
import forge.deck.Deck;
import forge.item.PaperCard;
import java.util.*;

/** Authored encounters use ordinary Magic; deeds gate audiences and once-only rewards. */
public final class CampaignStory {
    private CampaignStory() { }
    public static CampaignConfig.StoryEncounter encounter(CampaignConfig config, String id) {
        CampaignConfig.StoryEncounter found = null; Set<String> ids = new HashSet<>();
        for (var entry : config.story.encounters) {
            if (entry.id == null || entry.id.isBlank() || !ids.add(entry.id)) throw new IllegalArgumentException("Invalid or duplicate story encounter");
            if (entry.id.equals(id)) found = entry;
        }
        if (found == null) throw new IllegalArgumentException("Unknown story encounter " + id);
        return found;
    }
    public static boolean canChallenge(CampaignConfig config, String id, WorldDeeds deeds) {
        for (String prerequisite : encounter(config, id).requires) if (!deeds.has(prerequisite)) return false;
        return true;
    }
    public static String title(WorldDeeds deeds) {
        if (deeds.has("seal.broken")) return "Planeswalker";
        if (deeds.has("shandalar.champion")) return "Champion of Shandalar";
        return "Mage";
    }
    public static String audience(CampaignConfig config, String id, WorldDeeds deeds) {
        var entry = encounter(config, id);
        String text = entry.audience;
        if (id.startsWith("bolas") && deeds.has("legend.urza.conquered")) text += "\nYou defeated Urza? A tolerable warm-up for meeting my magnificence.";
        if (id.startsWith("urza") && deeds.has("legend.bolas.conquered")) text += "\nBolas has fallen to you. Let us see whether that was more than good fortune.";
        if (id.startsWith("bolas") && deeds.has("legend.bolas.conquered")) text += "\nYour supposed victory proves nothing. I was conducting an experiment. You merely followed my plan.";
        if (!canChallenge(config, id, deeds)) text += "\n" + entry.refusal;
        return text;
    }
    public static List<PaperCard> resolve(CampaignConfig config, String id, boolean won, AdventurePlayer player, WorldDeeds deeds, CardUniverse universe) {
        var entry = encounter(config, id);
        if (!won) return List.of();
        if (!canChallenge(config, id, deeds)) throw new IllegalStateException("This challenge is not unlocked");
        for (String flag : entry.grants) if (flag == null || flag.isBlank()) throw new IllegalArgumentException("Invalid encounter deed");
        String completed = "encounter." + id;
        if (deeds.has(completed)) return List.of();
        List<PaperCard> rewards = new ArrayList<>();
        if (entry.reward != null && !entry.reward.isBlank()) {
            PaperCard reward = printing(entry.reward, universe);
            if (reward != null) { player.addCard(reward); rewards.add(reward); }
        }
        deeds.grant(completed);
        for (String flag : entry.grants) deeds.grant(flag);
        boolean champion = true;
        for (String guardian : config.story.guardianFlags) if (!deeds.has(guardian)) champion = false;
        if (champion && config.story.guardianFlags.length > 0) deeds.grant("shandalar.champion");
        CampaignLog.event("story_encounter_completed").with("encounter", id).with("title", title(deeds)).write();
        return List.copyOf(rewards);
    }
    private static PaperCard printing(String name, CardUniverse universe) {
        if (universe == null) throw new IllegalStateException("Missing campaign card universe");
        return StaticData.instance().getCommonCards().getAllCardsNoAlt(name).stream()
                .filter(card -> !card.getRules().isUnsupported() && (universe.allowsBespokePrinting(card)
                        || (card.getRules().getType().isBasicLand() && universe.allowsPrinting(card))))
                .sorted().findFirst().orElse(null);
    }
    public static Deck deck(CampaignConfig config, String id, CardUniverse universe) {
        return deck(config, id, universe, () -> CampaignOpponentDecks.pool(universe));
    }

    static Deck deck(CampaignConfig config, String id, CardUniverse universe,
                     java.util.function.Supplier<List<PaperCard>> pool) {
        var entry = encounter(config, id);
        Deck deck = new Deck(entry.name);
        List<PaperCard> missing = new ArrayList<>();
        List<PaperCard> basics = new ArrayList<>();
        int manaColors = 0;
        for (String name : entry.basicLands) {
            PaperCard basic = printing(name, universe);
            if (basic == null || !basic.getRules().getType().isBasicLand())
                throw new IllegalArgumentException("No legal basic land " + name + " for " + id);
            basics.add(basic);
            manaColors |= basic.getRules().getColorIdentity().getColor();
        }
        if (basics.isEmpty()) throw new IllegalArgumentException("No legal basic lands for " + id);
        for (var recipe : entry.cards) {
            if (recipe.count <= 0 || recipe.count > 60) throw new IllegalArgumentException("Invalid authored deck count");
            PaperCard original = StaticData.instance().getCommonCards().getCard(recipe.name);
            if (original == null) throw new IllegalArgumentException("Unknown authored card " + recipe.name);
            PaperCard card = printing(recipe.name, universe);
            boolean bolasPrivilege = entry.bolasDuplicates && recipe.name.contains("Nicol Bolas");
            if (recipe.count > 4 && !original.getRules().getType().isBasicLand() && !bolasPrivilege)
                throw new IllegalArgumentException("Only Bolas receives an explicit authored duplication privilege");
            for (int i = 0; i < recipe.count; i++) {
                if (card != null && (bolasPrivilege || EnemyDeckPolicy.room(deck, card, universe))) deck.getMain().add(card);
                else missing.add(original);
            }
        }
        if (deck.getMain().countAll() + missing.size() != 60)
            throw new IllegalArgumentException("Authored encounter must specify 60 cards: " + id);
        List<PaperCard> candidates = new ArrayList<>();
        for (String name : entry.fallbackSpells) {
            PaperCard card = printing(name, universe);
            if (card != null && !card.getRules().getType().isLand()) candidates.add(card);
        }
        if (!missing.isEmpty()) candidates.addAll(pool.get());
        final int availableMana = manaColors;
        // Attacking slots have a strictly smaller candidate set than flexible spells.
        // Reserve their capacity first; stable sorting preserves authored preferences
        // within each group and leaves already-retained authored cards untouched.
        missing.sort(Comparator.comparingInt(card -> attackingThreat(card) ? 0 : 1));
        // Missing lands remain mana slots. Missing spells remain castable spells, preferring
        // their authored role; a tiny universe may change the archetype, never its legality.
        for (PaperCard source : missing) {
            if (source.getRules().getType().isLand()) {
                deck.getMain().add(basics.get(deck.getMain().countAll() % basics.size()));
                continue;
            }
            PaperCard substitute = candidates.stream()
                    .filter(card -> !card.getRules().isUnsupported() && !card.getRules().getType().isLand())
                    .filter(card -> card.getRules().canCastWithAvailable((byte) availableMana))
                    .filter(card -> EnemyDeckPolicy.room(deck, card, universe))
                    .filter(card -> !attackingThreat(source) || attackingThreat(card))
                    .min(Comparator.comparingInt((PaperCard card) -> EnemyDeckPolicy.role(source).equals(EnemyDeckPolicy.role(card)) ? 0 : 1)
                            .thenComparingInt(card -> card.getRules().getColor().equals(source.getRules().getColor()) ? 0 : 1)
                            .thenComparingInt(card -> Arrays.asList(entry.fallbackSpells).contains(card.getName()) ? 0 : 1)
                            .thenComparingInt(card -> Math.abs(card.getRules().getManaCost().getCMC() - source.getRules().getManaCost().getCMC()))
                            .thenComparing(PaperCard::toString)).orElseThrow(() -> new IllegalArgumentException(
                                    "No playable legal substitute for " + source.getName() + " in " + id + "; expand this campaign's card universe."));
            deck.getMain().add(substitute);
        }
        if (deck.getMain().toFlatList().stream().noneMatch(CampaignStory::attackingThreat))
            throw new IllegalArgumentException("No playable threat for " + id + " in this campaign's card universe");
        return deck;
    }

    private static boolean attackingThreat(PaperCard card) {
        return card.getRules().getType().isCreature() && card.getRules().getIntPower() > 0
                && !card.getRules().hasKeyword("Defender");
    }
}
