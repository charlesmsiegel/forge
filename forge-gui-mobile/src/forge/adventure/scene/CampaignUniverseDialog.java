package forge.adventure.scene;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.Dialog;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.Json;
import com.github.tommyettinger.textra.TextraLabel;
import forge.Forge;
import forge.StaticData;
import forge.adventure.campaign.CampaignConfig;
import forge.adventure.campaign.CampaignSetup;
import forge.adventure.campaign.CardUniverse;
import forge.adventure.util.Config;
import forge.adventure.util.Controls;
import forge.card.CardEdition;
import forge.localinstance.properties.ForgeConstants;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Edits a new campaign only; never mutates the plane or a loaded save. */
public final class CampaignUniverseDialog extends Dialog {
    private final List<CardEdition> editions = new ArrayList<>();
    private final Set<String> selected = new TreeSet<>();
    private final Map<String, String> blocks = new HashMap<>();
    private final LocalDate today = LocalDate.now();
    private final Table rows = new Table();
    private final TextraLabel status = Controls.newTextraLabel("");
    private final TextraLabel summary = Controls.newTextraLabel("");
    private final TextField search = Controls.newTextField("");
    private final CheckBox ante = Controls.newCheckBox("Allow historical ante cards");
    private final CheckBox unreleased = Controls.newCheckBox("Include unreleased editions");
    private final boolean landscape = Forge.isLandscapeMode();
    private final float width = landscape ? 408 : 230;
    private final int columns = landscape ? 4 : 2;
    private String preset;
    private final Consumer<CampaignSetup.UniverseSelection> apply;

    public CampaignUniverseDialog(String initialPreset, CampaignSetup.UniverseSelection initial,
                                  Consumer<CampaignSetup.UniverseSelection> apply, Runnable cancel) {
        super("Customize card pool", Controls.getSkin());
        this.apply = apply;
        for (CardEdition edition : StaticData.instance().getEditions())
            editions.add(edition);
        editions.sort(Comparator.comparing(CardEdition::getDate).thenComparing(CardEdition::getCode));
        loadBlocks();
        CampaignConfig source = CampaignConfig.instance();
        CampaignConfig config = CampaignSetup.withSelection(source, initialPreset, initial);
        preset = config.universe.preset;
        ante.setChecked(config.universe.restoreAnteCards);
        unreleased.setChecked(config.universe.includeUnreleased);
        selected.addAll(CardUniverse.capture(config, Config.instance().getPlaneConfigData()).editionCodes());

        Table content = getContentTable();
        content.defaults().pad(1);
        content.add(summary).width(width).colspan(columns).left().row();
        search.setMessageText("Filter name, code, year, type, block");
        content.add(search).width(width).height(20).colspan(columns).row();
        search.addListener(new ChangeListener() {
            @Override public void changed(ChangeEvent event, Actor actor) { refresh(); }
        });
        addAction(content, "Select matches", () -> changeMatches(true), 1);
        addAction(content, "Clear matches", () -> changeMatches(false), 2);
        addAction(content, "Select all", () -> selectAll(e -> true), 3);
        addAction(content, "Clear all", () -> { selected.clear(); refresh(); }, 4);
        addAction(content, "UB only", () -> selectAll(CampaignUniverseDialog::isDedicatedCrossover), 1);
        addAction(content, "Remove UB sets", () -> {
            editions.stream().filter(CampaignUniverseDialog::isDedicatedCrossover).forEach(e -> selected.remove(e.getCode()));
            refresh();
        }, 2);
        addAction(content, "Magic sets", () -> selectAll(e -> !isDedicatedCrossover(e)), 3);
        addAction(content, "1993–94", () -> selectAll(e -> e.getDate().toInstant().atZone(ZoneId.systemDefault()).getYear() <= 1994), 4);
        ScrollPane scroll = new ScrollPane(rows, Controls.getSkin());
        scroll.setFadeScrollBars(false);
        scroll.setScrollingDisabled(true, false);
        content.add(scroll).width(width).height(landscape ? 90 : 130).colspan(columns).row();
        content.add(ante).colspan(2).left();
        if (!landscape) content.row();
        content.add(unreleased).colspan(2).left().row();
        unreleased.addListener(new ChangeListener() {
            @Override public void changed(ChangeEvent event, Actor actor) {
                if (!unreleased.isChecked())
                    editions.stream().filter(e -> !released(e)).forEach(e -> selected.remove(e.getCode()));
                refresh();
            }
        });
        status.setWrap(true);
        content.add(status).width(width).colspan(columns).left().row();
        // Keep Apply in the content table: invalid selections must not dismiss the dialog.
        addAction(content, "Copy selection", this::exportSelection, 1);
        addAction(content, "Paste selection", this::importSelection, 2);
        addAction(content, "Apply", this::applySelection, 3);
        addAction(content, "Cancel", cancel, 4);
        refresh();
    }

    private void addAction(Table content, String name, Runnable action, int position) {
        content.add(Controls.newTextButton(name, action)).width(width / columns - 2).height(20);
        if (position % columns == 0) content.row();
    }

    private void loadBlocks() {
        // Forge's block file includes special draft templates. Only index known set codes.
        Set<String> known = new TreeSet<>();
        for (CardEdition edition : editions) known.add(edition.getCode());
        var file = Gdx.files.absolute(ForgeConstants.BLOCK_DATA_DIR + "blocks.txt");
        if (!file.exists()) return;
        for (String line : file.readString("UTF-8").split("\\R")) {
            if (line.startsWith("#")) continue;
            String[] fields = line.split(",", 3);
            if (fields.length != 3) continue;
            for (String token : fields[2].trim().split("\\s+")) {
                if (token.startsWith("Meta-")) break;
                if (known.contains(token))
                    blocks.merge(token, fields[0].trim(), (a, b) -> a + " " + b);
            }
        }
    }

    private boolean released(CardEdition edition) {
        return !edition.getDate().toInstant().atZone(ZoneId.systemDefault()).toLocalDate().isAfter(today);
    }

    private boolean available(CardEdition edition) { return unreleased.isChecked() || released(edition); }

    /** Edition-level bulk classification; mixed Secret Lair/promo sets remain individually selectable. */
    static boolean isDedicatedCrossover(CardEdition edition) {
        String name = edition.getName().toLowerCase(Locale.ROOT);
        return List.of("warhammer 40", "lord of the rings", "doctor who", "fallout",
                "assassin's creed", "final fantasy", "marvel", "avatar: the last airbender",
                "avatar the last airbender", "transformers", "jurassic world",
                "teenage mutant ninja turtles", "star trek", "the hobbit", "magic x duel masters")
                .stream().anyMatch(name::contains);
    }

    private boolean matches(CardEdition edition) {
        String terms = (edition.getName() + " " + edition.getCode() + " " + edition.getType()
                + " " + edition.getDate().toInstant().atZone(ZoneId.systemDefault()).getYear()
                + " " + blocks.getOrDefault(edition.getCode(), "")
                + (isDedicatedCrossover(edition) ? " universes beyond UB" : "")).toLowerCase(Locale.ROOT);
        for (String token : search.getText().trim().toLowerCase(Locale.ROOT).split("\\s+"))
            if (!terms.contains(token)) return false;
        return available(edition);
    }

    private void changeMatches(boolean include) {
        for (CardEdition edition : editions) if (matches(edition)) {
            if (include) selected.add(edition.getCode()); else selected.remove(edition.getCode());
        }
        refresh();
    }

    private void selectAll(Predicate<CardEdition> filter) {
        selected.clear();
        for (CardEdition edition : editions)
            if (available(edition) && filter.test(edition)) selected.add(edition.getCode());
        refresh();
    }

    private void refresh() {
        rows.clearChildren();
        for (CardEdition edition : editions) {
            if (!matches(edition)) continue;
            String code = edition.getCode();
            CheckBox box = Controls.newCheckBox(code + "  " + edition.getName());
            box.setChecked(selected.contains(code));
            box.getLabel().setWrap(true);
            box.addListener(new ChangeListener() {
                @Override public void changed(ChangeEvent event, Actor actor) {
                    if (box.isChecked()) selected.add(code); else selected.remove(code);
                    updateSummary();
                }
            });
            rows.add(box).width(width - 12).left().pad(1).row();
        }
        rows.top().left();
        updateSummary();
    }

    private void updateSummary() {
        summary.setText(selected.size() + " sets selected; base: " + preset);
        List<String> unavailable = new ArrayList<>();
        Set<String> generationExcluded = new TreeSet<>();
        String[] restrictions = Config.instance().getPlaneConfigData().restrictedEditions;
        if (restrictions != null) java.util.Collections.addAll(generationExcluded, restrictions);
        for (var realm : CampaignConfig.instance().realms) {
            boolean enabled = true;
            for (var chapter : realm.chapters)
                for (String code : chapter.editions)
                    if (!selected.contains(code) || generationExcluded.contains(code)) enabled = false;
            if (!enabled) unavailable.add(realm.name);
        }
        status.setText(unavailable.isEmpty() ? "All historical realms included."
                : unavailable.size() + " historical realms unavailable.");
        // Mixed promo editions (especially Secret Lair) cannot be split by an edition toggle.
    }

    private CampaignSetup.UniverseSelection selection() {
        if (selected.isEmpty()) throw new IllegalArgumentException("Select at least one edition.");
        var result = new CampaignSetup.UniverseSelection();
        result.preset = preset;
        result.editions = selected.toArray(new String[0]);
        result.restoreAnteCards = ante.isChecked();
        result.includeUnreleased = unreleased.isChecked();
        return result;
    }

    private void validate(CampaignSetup.UniverseSelection choice) {
        if (choice.preset == null || choice.preset.isBlank())
            throw new IllegalArgumentException("Missing base format.");
        if (choice.editions == null || choice.editions.length == 0)
            throw new IllegalArgumentException("Select at least one edition.");
        CampaignConfig config = CampaignSetup.withSelection(CampaignConfig.instance(), null, choice);
        CardUniverse.capture(config, Config.instance().getPlaneConfigData());
    }

    private void applySelection() {
        try {
            var choice = selection();
            validate(choice);
            apply.accept(choice);
        } catch (RuntimeException failure) { status.setText("Cannot apply: " + failure.getMessage()); }
    }

    private void exportSelection() {
        try {
            var choice = selection();
            Gdx.app.getClipboard().setContents(new Json().toJson(choice));
            status.setText("Selection copied to clipboard.");
        } catch (RuntimeException failure) { status.setText("Cannot copy: " + failure.getMessage()); }
    }

    private void importSelection() {
        try {
            String contents = Gdx.app.getClipboard().getContents();
            var choice = new Json().fromJson(CampaignSetup.UniverseSelection.class, contents);
            if (choice == null) throw new IllegalArgumentException("Clipboard contains no selection.");
            validate(choice);
            preset = choice.preset;
            unreleased.setChecked(choice.includeUnreleased);
            ante.setChecked(choice.restoreAnteCards);
            selected.clear();
            java.util.Collections.addAll(selected, choice.editions);
            refresh();
        } catch (RuntimeException failure) { status.setText("Cannot paste: " + failure.getMessage()); }
    }
}
