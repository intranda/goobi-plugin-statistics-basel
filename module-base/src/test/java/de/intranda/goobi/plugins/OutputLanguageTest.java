package de.intranda.goobi.plugins;

import static org.junit.Assert.assertEquals;

import java.util.Locale;

import org.junit.Test;

public class OutputLanguageTest {

    @Test
    public void german_formatsLikeToday() {
        OutputLanguage language = new OutputLanguage(Locale.GERMAN, "Gesamt", "Projekte");
        assertEquals("1.234", language.formatNumber(1234));
        assertEquals("24,3%", language.formatPercent(0.243f));
        assertEquals("M\u00e4rz 2026", language.monthLabel("2026/03"));
    }

    @Test
    public void swissGerman_formatsLikeGerman() {
        OutputLanguage language = new OutputLanguage(Locale.forLanguageTag("de-CH"), "Gesamt", "Projekte");
        assertEquals(Locale.GERMAN, language.locale());
        assertEquals("1.234", language.formatNumber(1234));
        assertEquals("24,3%", language.formatPercent(0.243f));
    }

    @Test
    public void english() {
        OutputLanguage language = new OutputLanguage(Locale.ENGLISH, "Total", "Projects");
        assertEquals("1,234", language.formatNumber(1234));
        assertEquals("24.3%", language.formatPercent(0.243f));
        assertEquals("March 2026", language.monthLabel("2026/03"));
    }

    @Test
    public void monthNamesAreCapitalised() {
        OutputLanguage language = new OutputLanguage(Locale.FRENCH, "Total", "Projets");
        assertEquals("Mars 2026", language.monthLabel("2026/03"));
    }
}
