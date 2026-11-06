package de.intranda.goobi.plugins;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.sql.Date;
import java.time.LocalDate;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.List;

import org.junit.Before;
import org.junit.Test;

public class PagesQueryTest {

    private ScannedPagesStatisticsPlugin plugin;

    @Before
    public void setUp() {
        plugin = new ScannedPagesStatisticsPlugin();
    }

    @Test
    public void pagesQuery_usesHistoryTypeThree() {
        SqlQuery q = plugin.buildPagesQuery(List.of("ProjektA"));
        assertTrue(q.sql().contains("FROM history"));
        assertTrue(q.sql().contains("history.type = 3"));
        assertTrue(q.sql().contains("history.date IS NOT NULL"));
        assertFalse(q.sql().contains("schritte"));
        assertTrue(q.sql().contains("CAST(SUM(history.numericvalue) AS SIGNED)"));
        assertTrue(q.sql().contains("COUNT(DISTINCT history.processID)"));
        assertTrue(q.sql().contains("DATE_FORMAT(history.date, '%Y/%m')"));
        assertTrue(q.sql().contains("GROUP BY projekte.titel, month_key"));
    }

    @Test
    public void pagesQuery_projectNamesAreParameters() {
        SqlQuery q = plugin.buildPagesQuery(List.of("O'Brien", "Sutter & Sutter"));
        assertFalse(q.sql().contains("O'Brien"));
        assertTrue(q.sql().contains("projekte.titel IN (?, ?)"));
        assertEquals(List.of("O'Brien", "Sutter & Sutter"), q.params());
    }

    @Test
    public void pagesQuery_bothDates_endIsExclusivePlusOneDay() {
        plugin.setStartDateDate(Date.valueOf("2024-01-01"));
        plugin.setEndDateDate(Date.valueOf("2024-06-30"));
        SqlQuery q = plugin.buildPagesQuery(List.of("ProjektA"));
        assertTrue(q.sql().contains("history.date >= ?"));
        assertTrue(q.sql().contains("history.date < ?"));
        assertEquals(List.of(LocalDate.of(2024, 1, 1), LocalDate.of(2024, 7, 1), "ProjektA"), q.params());
    }

    @Test
    public void pagesQuery_onlyStart() {
        plugin.setStartDateDate(Date.valueOf("2024-01-01"));
        SqlQuery q = plugin.buildPagesQuery(List.of("ProjektA"));
        assertTrue(q.sql().contains("history.date >= ?"));
        assertFalse(q.sql().contains("history.date < ?"));
        assertEquals(List.of(LocalDate.of(2024, 1, 1), "ProjektA"), q.params());
    }

    @Test
    public void pagesQuery_onlyEnd() {
        plugin.setEndDateDate(Date.valueOf("2024-06-30"));
        SqlQuery q = plugin.buildPagesQuery(List.of("ProjektA"));
        assertTrue(q.sql().contains("history.date < ?"));
        assertFalse(q.sql().contains("history.date >= ?"));
        assertEquals(List.of(LocalDate.of(2024, 7, 1), "ProjektA"), q.params());
    }

    @Test
    public void pagesQuery_noDates() {
        SqlQuery q = plugin.buildPagesQuery(List.of("ProjektA"));
        assertFalse(q.sql().contains("history.date >"));
        assertFalse(q.sql().contains("history.date <"));
        assertEquals(List.of("ProjektA"), q.params());
    }

    @Test
    public void toLocalDate_acceptsPlainUtilDate() {
        java.util.Date d = new GregorianCalendar(2024, Calendar.JUNE, 30, 15, 0).getTime();
        assertEquals(LocalDate.of(2024, 7, 1), ScannedPagesStatisticsPlugin.toLocalDate(d, 1));
    }

    @Test
    public void toLocalDate_acceptsSqlDate() {
        assertEquals(LocalDate.of(2024, 1, 1), ScannedPagesStatisticsPlugin.toLocalDate(Date.valueOf("2024-01-01"), 0));
    }

    @Test
    public void candidatesQuery_totalIsAllTimeRangeInHaving() {
        plugin.setStartDateDate(Date.valueOf("2024-01-01"));
        plugin.setEndDateDate(Date.valueOf("2024-06-30"));
        SqlQuery q = plugin.buildCandidatesQuery(List.of("ProjektA"));
        assertTrue(q.sql().contains("JOIN history ON history.processID = prozesse.ProzesseID AND history.type = 3"));
        assertTrue(q.sql().contains("HAVING SUM(CASE WHEN history.date >= ? AND history.date < ? THEN 1 ELSE 0 END) > 0"));
        assertEquals(List.of("ProjektA", LocalDate.of(2024, 1, 1), LocalDate.of(2024, 7, 1)), q.params());
    }

    @Test
    public void candidatesQuery_noDates_havingOnNotNullDate() {
        SqlQuery q = plugin.buildCandidatesQuery(List.of("ProjektA"));
        assertTrue(q.sql().contains("HAVING SUM(CASE WHEN history.date IS NOT NULL THEN 1 ELSE 0 END) > 0"));
        assertEquals(List.of("ProjektA"), q.params());
    }

    @Test
    public void candidatesQuery_deduplicatesProjects() {
        SqlQuery q = plugin.buildCandidatesQuery(List.of("A", "B", "A"));
        assertTrue(q.sql().contains("projekte.titel IN (?, ?)"));
        assertEquals(List.of("A", "B"), q.params());
    }
}
