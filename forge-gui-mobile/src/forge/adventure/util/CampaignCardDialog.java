package forge.adventure.util;

import com.badlogic.gdx.scenes.scene2d.ui.Table;
import forge.item.PaperCard;
import java.util.List;

/** Explicit card sections avoid parsing edition codes out of ordinary prose or saved data. */
public final class CampaignCardDialog extends Table {
    public CampaignCardDialog() {
        top().left();
    }

    public CampaignCardDialog text(String text) {
        var label = Controls.newTypingLabel(text);
        label.setWrap(true);
        label.skipToTheEnd();
        add(label).growX().left().padBottom(3).row();
        return this;
    }

    public CampaignCardDialog cards(String heading, List<PaperCard> cards) {
        text(heading);
        if (cards.isEmpty()) return text("nothing");
        for (var card : cards) add(CardPrintingLabel.create(card)).growX().left().padBottom(5).row();
        return this;
    }
}
