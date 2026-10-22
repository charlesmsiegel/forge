package forge.adventure.campaign;

import forge.card.CardEdition;
import java.util.Calendar;
import java.util.Locale;
import java.util.Map;

/**
 * Edition identity stays in Forge; symbols are an optional presentation of that identity.
 * Metadata comes from the installed edition, not the symbol catalog, so future/custom sets
 * remain readable without a font update. Nothing here changes a printing or saved code.
 */
public final class EditionPresentation {
    private EditionPresentation() { }

    public record Display(String code, String symbol, String tooltip) {
        public String text() { return symbol.isEmpty() ? code : symbol; }
    }

    public static Display describe(String requestedCode, CardEdition edition, Map<String, String> symbols) {
        String code = requestedCode == null ? "" : requestedCode.trim().toUpperCase(Locale.ROOT);
        if (code.isEmpty()) code = "???";
        if (edition == null || edition == CardEdition.UNKNOWN) {
            return new Display(code, "", code + " (unknown set)");
        }
        code = edition.getCode();
        String symbol = symbols.getOrDefault(code.toUpperCase(Locale.ROOT),
                symbols.getOrDefault(edition.getScryfallCode().toUpperCase(Locale.ROOT), ""));
        Calendar date = Calendar.getInstance();
        date.setTime(edition.getDate());
        return new Display(code, symbol, edition.getName() + " (" + date.get(Calendar.YEAR) + ")");
    }
}
