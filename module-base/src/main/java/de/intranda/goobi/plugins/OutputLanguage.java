package de.intranda.goobi.plugins;

import java.io.Serializable;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.function.Function;

import de.sub.goobi.helper.FacesContextHelper;
import de.sub.goobi.helper.Helper;
import jakarta.faces.component.UIViewRoot;
import jakarta.faces.context.FacesContext;

/**
 * Language of the generated output: month names, number formats and the fixed labels. Only the language part of a locale is used, so "de-CH"
 * formats like "de".
 *
 * @param locale locale used for month names and number formats
 * @param totalLabel label of the total row or column
 * @param projectsLabel label of the projects column
 */
public record OutputLanguage(Locale locale, String totalLabel, String projectsLabel) implements Serializable {

    private static final String TOTAL_KEY = "plugin_statistics_scanned_pages_total";
    private static final String PROJECTS_KEY = "projekte";

    /** German output, used whenever no user interface language is known. */
    public static final OutputLanguage GERMAN = new OutputLanguage(Locale.GERMAN, "Gesamt", "Projekte");

    /**
     * Creates the output language for a user interface locale.
     *
     * @param uiLocale locale of the user interface, only its language is used
     * @param translate resolves a message key; null, blank or the key itself leads to a fallback label, German for German and English otherwise
     * @return the output language
     */
    public static OutputLanguage forLanguage(Locale uiLocale, Function<String, String> translate) {
        boolean german = Locale.GERMAN.getLanguage().equals(uiLocale.getLanguage());
        return new OutputLanguage(Locale.of(uiLocale.getLanguage()),
                label(translate, TOTAL_KEY, german ? GERMAN.totalLabel() : "Total"),
                label(translate, PROJECTS_KEY, german ? GERMAN.projectsLabel() : "Projects"));
    }

    /**
     * Creates the output language of the current user interface, or {@link #GERMAN} without a faces context or view locale.
     *
     * @return the output language
     */
    public static OutputLanguage current() {
        FacesContext context = FacesContextHelper.getCurrentFacesContext();
        if (context == null) {
            return GERMAN;
        }
        UIViewRoot viewRoot = context.getViewRoot();
        if (viewRoot == null || viewRoot.getLocale() == null) {
            return GERMAN;
        }
        return forLanguage(viewRoot.getLocale(), Helper::getTranslation);
    }

    private static String label(Function<String, String> translate, String key, String fallback) {
        String value = translate.apply(key);
        if (value == null || value.isBlank() || value.equals(key)) {
            return fallback;
        }
        return value;
    }

    /**
     * Formats a month key such as "2026/03" as month name and year, e.g. "März 2026".
     *
     * @param monthKey month in the form "yyyy/MM"
     * @return the label
     */
    public String monthLabel(String monthKey) {
        String[] parts = monthKey.split("/");
        String name = Month.of(Integer.parseInt(parts[1])).getDisplayName(TextStyle.FULL_STANDALONE, locale);
        return name.substring(0, 1).toUpperCase(locale) + name.substring(1) + " " + parts[0];
    }

    /**
     * Formats an integer with grouping separators of the language.
     *
     * @param value the number
     * @return the formatted number
     */
    public String formatNumber(int value) {
        return String.format(locale, "%,d", value);
    }

    /**
     * Formats a fraction as percent with one decimal, e.g. 0.243 as "24,3%".
     *
     * @param fraction the fraction, 1.0 is 100 percent
     * @return the formatted percentage
     */
    public String formatPercent(float fraction) {
        return String.format(locale, "%.1f%%", fraction * 100);
    }
}
