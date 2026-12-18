package de.intranda.goobi.plugins;

import java.io.Serializable;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.Locale;

import de.sub.goobi.helper.Helper;

/**
 * Language of the generated output: month names, number formats and the fixed labels. Only the language part of a locale is used, so "de-CH"
 * formats like "de".
 *
 * @param locale locale used for month names and number formats
 * @param totalLabel label of the total row or column
 * @param projectsLabel label of the projects column
 */
public record OutputLanguage(Locale locale, String totalLabel, String projectsLabel) implements Serializable {

    public OutputLanguage {
        locale = Locale.of(locale.getLanguage());
    }

    /**
     * Creates the output language of the current user interface, English if no locale is known.
     *
     * @return the output language
     */
    static OutputLanguage current() {
        Locale ui = Helper.getSessionLocale();
        return new OutputLanguage(ui != null ? ui : Locale.ENGLISH, Helper.getTranslation("plugin_statistics_scanned_pages_total"),
                Helper.getTranslation("projekte"));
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
