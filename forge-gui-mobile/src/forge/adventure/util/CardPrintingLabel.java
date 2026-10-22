package forge.adventure.util;

import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import forge.item.PaperCard;
import forge.adventure.campaign.CampaignCollection;

/** A printing's symbol is presentation; name, collector number, art and finish remain explicit. */
public final class CardPrintingLabel extends Table {
    public CardPrintingLabel(PaperCard card, EditionBadge badge, Label.LabelStyle style) {
        left().top();
        var name = new Label(card.getName(), style);
        name.setWrap(true);
        add(name).growX().left().row();
        var printing = new Table();
        var details = new Label(CampaignCollection.printingDetails(card), style);
        details.setWrap(true);
        printing.add(badge).padRight(4).top();
        printing.add(details).growX().left();
        add(printing).growX().left();
    }

    public static CardPrintingLabel create(PaperCard card) {
        return new CardPrintingLabel(card, EditionBadge.create(card.getEdition()),
                Controls.getSkin().get(Label.LabelStyle.class));
    }
}
