package de.intranda.goobi.plugins;

import static org.junit.Assert.assertEquals;

import java.util.Locale;
import java.util.Map;

import org.junit.Test;

public class OutputLanguageTest {

    @Test
    public void german_formatsLikeToday() {
        assertEquals("1.234", OutputLanguage.GERMAN.formatNumber(1234));
        assertEquals("24,3%", OutputLanguage.GERMAN.formatPercent(0.243f));
        assertEquals("März 2026", OutputLanguage.GERMAN.monthLabel("2026/03"));
    }

    @Test
    public void swissGerman_formatsLikeGerman() {
        OutputLanguage language = OutputLanguage.forLanguage(Locale.forLanguageTag("de-CH"), k -> k);
        assertEquals(Locale.GERMAN, language.locale());
        assertEquals("1.234", language.formatNumber(1234));
        assertEquals("24,3%", language.formatPercent(0.243f));
    }

    @Test
    public void english() {
        OutputLanguage language = OutputLanguage.forLanguage(Locale.ENGLISH, k -> k);
        assertEquals("1,234", language.formatNumber(1234));
        assertEquals("24.3%", language.formatPercent(0.243f));
        assertEquals("March 2026", language.monthLabel("2026/03"));
    }

    @Test
    public void labelsComeFromKeys() {
        OutputLanguage language = OutputLanguage.forLanguage(Locale.ENGLISH,
                Map.of("plugin_statistics_scanned_pages_total", "Total", "projekte", "Projects")::get);
        assertEquals("Total", language.totalLabel());
        assertEquals("Projects", language.projectsLabel());
    }

    @Test
    public void current_withoutFacesContext_isGerman() {
        assertEquals(OutputLanguage.GERMAN, OutputLanguage.current());
    }

    @Test
    public void french_monthCapitalised_totalFallsBack() {
        OutputLanguage language = OutputLanguage.forLanguage(Locale.FRENCH, k -> k);
        assertEquals("Mars 2026", language.monthLabel("2026/03"));
        assertEquals("Total", language.totalLabel());
        assertEquals("Projects", language.projectsLabel());
    }

    @Test
    public void swissGermanWithoutKeys_usesGermanLabels() {
        OutputLanguage language = OutputLanguage.forLanguage(Locale.forLanguageTag("de-CH"), k -> k);
        assertEquals("Gesamt", language.totalLabel());
        assertEquals("Projekte", language.projectsLabel());
    }
}
