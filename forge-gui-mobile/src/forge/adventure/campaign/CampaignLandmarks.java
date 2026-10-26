package forge.adventure.campaign;

import forge.adventure.data.PointOfInterestData;
import forge.deck.Deck;
import forge.item.PaperCard;
import java.util.Map;

/** Resolve world templates without mutating the shared POI definitions. */
public final class CampaignLandmarks {
    private CampaignLandmarks() { }
    public static PointOfInterestData pointData(PointOfInterestData template) {
        if (!CampaignConfig.instance().isActive() || template.seedSlot == null || template.seedSlot.isBlank()) return template;
        PointOfInterestData result = new PointOfInterestData(template);
        SeededLegends.Entry selected = CampaignState.instance().seededLegends().entry(template.seedSlot);
        result.active = selected != null;
        if (selected == null) result.count = 0;
        else result.displayName = selected.card().getName();
        return result;
    }
    /** The named encounter actually plays its selected card; shared templates stay untouched. */
    public static Deck encounterDeck(Deck source, SeededLegends.Entry entry, CardUniverse universe) {
        return encounterDeck(source, entry, universe, () -> CampaignOpponentDecks.pool(universe));
    }

    static Deck encounterDeck(Deck source, SeededLegends.Entry entry, CardUniverse universe,
                              java.util.function.Supplier<java.util.List<PaperCard>> available) {
        if (source == null || entry == null || universe == null) throw new IllegalArgumentException("Missing legendary encounter deck or universe");
        if (!universe.allowsBespokePrinting(entry.card()) || entry.card().getRules().isUnsupported())
            throw new IllegalArgumentException("Selected landmark card is unavailable in this campaign");
        java.util.List<PaperCard> pool = available.get();
        Deck deck = EnemyDeckPolicy.adapt(source, universe, pool, entry.candidateId().hashCode(), 0);
        if (deck.getMain().count(entry.card()) > 0) {
            supplyMana(deck, pool);
            return deck;
        }
        PaperCard remove = null;
        boolean land = entry.card().getRules().getType().isLand();
        for (Map.Entry<PaperCard, Integer> printing : deck.getMain()) {
            if (printing.getKey().getName().equals(entry.card().getName())) { remove = printing.getKey(); break; }
            if (remove == null) remove = printing.getKey();
            if (printing.getKey().getRules().getType().isLand() == land) remove = printing.getKey();
        }
        if (remove != null) deck.getMain().remove(remove, 1);
        deck.getMain().add(entry.card());
        supplyMana(deck, pool);
        return deck;
    }

    /** Keep the existing mana base unless a spell color lacks basic sources; never mint extra slots. */
    private static void supplyMana(Deck deck, java.util.List<PaperCard> pool) {
        String[] names = {"Plains", "Island", "Swamp", "Mountain", "Forest"};
        int colors = 0;
        for (PaperCard card : deck.getMain().toFlatList()) colors |= card.getRules().getManaCost().getColorProfile();
        for (int i = 0; i < names.length; i++) {
            if ((colors & (1 << i)) == 0 || deck.getMain().countByName(names[i]) >= 6) continue;
            final String name = names[i];
            PaperCard basic = pool.stream().filter(card -> card.getName().equals(name))
                    .sorted().findFirst().orElseThrow(() -> new IllegalArgumentException("Landmark needs legal " + name + " mana sources"));
            while (deck.getMain().countByName(name) < 6) {
                PaperCard donor = null;
                int excess = 0;
                for (int j = 0; j < names.length; j++) {
                    int spare = deck.getMain().countByName(names[j]) - ((colors & (1 << j)) == 0 ? 0 : 6);
                    if (j == i || spare <= excess) continue;
                    for (PaperCard card : deck.getMain().toFlatList()) if (card.getName().equals(names[j])) {
                        donor = card; excess = spare; break;
                    }
                }
                if (donor == null) throw new IllegalArgumentException("Landmark template lacks enough basic lands for its spell colors");
                deck.getMain().remove(donor, 1);
                deck.getMain().add(basic);
            }
        }
    }

}
