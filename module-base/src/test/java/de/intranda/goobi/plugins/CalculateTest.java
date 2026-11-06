package de.intranda.goobi.plugins;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.easymock.EasyMock;
import org.easymock.IAnswer;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.powermock.api.easymock.PowerMock;
import org.powermock.core.classloader.annotations.PowerMockIgnore;
import org.powermock.core.classloader.annotations.PrepareForTest;
import org.powermock.modules.junit4.PowerMockRunner;

import de.sub.goobi.config.ConfigurationHelper;
import de.sub.goobi.helper.Helper;
import de.sub.goobi.persistence.managers.ProcessManager;

@RunWith(PowerMockRunner.class)
@PrepareForTest({ ConfigurationHelper.class, Helper.class, ProcessManager.class })
@PowerMockIgnore({ "javax.management.*", "javax.net.ssl.*", "jdk.internal.reflect.*", "java.text.*" })
public class CalculateTest {

    private static String resourcesFolder;

    private String configFolder;
    private List<Object[]> kartauseRows;
    private List<Object[]> candidateRows;
    private List<String> candidateQueries;

    @BeforeClass
    public static void setUpClass() throws Exception {
        resourcesFolder = "src/test/resources/"; // for junit tests in eclipse

        if (!Files.exists(Paths.get(resourcesFolder))) {
            resourcesFolder = "target/test-classes/"; // to run mvn test from cli or in jenkins
        }

        System.setProperty("log4j.configurationFile", resourcesFolder + "log4j2.xml");
    }

    @Before
    public void setUp() throws Exception {
        configFolder = resourcesFolder;
        kartauseRows = new ArrayList<>();
        candidateRows = new ArrayList<>();
        candidateQueries = new ArrayList<>();

        PowerMock.mockStatic(ConfigurationHelper.class);
        ConfigurationHelper configurationHelper = EasyMock.createMock(ConfigurationHelper.class);
        EasyMock.expect(ConfigurationHelper.getInstance()).andReturn(configurationHelper).anyTimes();
        EasyMock.expect(configurationHelper.getConfigurationFolder()).andAnswer(() -> configFolder).anyTimes();
        EasyMock.replay(configurationHelper);
        PowerMock.replay(ConfigurationHelper.class);
    }

    /** Mocks Helper.setFehlerMeldung and ProcessManager.runSQL; runSQL is expected the given number of times (-1 = any). */
    private void mockStatics(int runSqlCalls) {
        PowerMock.mockStatic(Helper.class);
        Helper.setFehlerMeldung(EasyMock.anyString());
        EasyMock.expectLastCall().anyTimes();

        PowerMock.mockStatic(ProcessManager.class);
        IAnswer<List> answer = () -> {
            Object[] args = EasyMock.getCurrentArguments();
            String sql = (String) args[0];
            Object[] params = (Object[]) args[1];
            List<Object> rows = new ArrayList<>();
            if (sql.startsWith("SELECT projekte.titel") && List.of(params).contains("Kartause")) {
                rows.addAll(kartauseRows);
            } else if (sql.startsWith("SELECT prozesse.ProzesseID")) {
                candidateQueries.add(sql);
                rows.addAll(candidateRows);
            }
            return rows;
        };
        var expectation = EasyMock.expect(ProcessManager.runSQL(EasyMock.anyString(), EasyMock.anyObject(Object[].class))).andAnswer(answer);
        if (runSqlCalls < 0) {
            expectation.anyTimes();
        } else {
            expectation.times(runSqlCalls);
        }
        PowerMock.replay(Helper.class, ProcessManager.class);
    }

    private static Object[] row(String project, String pages, String processes, String month) {
        return new Object[] { project, pages, processes, month };
    }

    private static TableRow findProjectRow(ScannedPagesStatisticsPlugin plugin, String project) {
        return plugin.getTableRows().stream().filter(r -> project.equals(r.getProjectLabel())).findFirst().orElse(null);
    }

    @Test
    public void calculate_buildsTableFromHistoryRows() {
        kartauseRows.add(row("Kartause", "120", "3", "2024/01"));
        kartauseRows.add(row("Kartause", "-5", "1", "2024/02"));
        mockStatics(-1);

        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();
        plugin.calculate();

        assertNotNull(plugin.getResultList());
        TableRow kartause = findProjectRow(plugin, "Kartause");
        assertNotNull(kartause);
        assertEquals("120", kartause.getCells().get("2024/01_pages"));
        assertEquals("-5", kartause.getCells().get("2024/02_pages"));
        assertEquals("115", kartause.getCells().get("gesamt_pages"));
    }

    private static OutputLanguage english() {
        return OutputLanguage.forLanguage(Locale.ENGLISH,
                Map.of("plugin_statistics_scanned_pages_total", "Total", "projekte", "Projects")::get);
    }

    @Test
    public void calculate_english() {
        kartauseRows.add(row("Kartause", "1234", "3", "2024/03"));
        mockStatics(-1);

        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();
        plugin.setOutputLanguageSource(CalculateTest::english);
        plugin.calculate();

        assertEquals("March 2024", plugin.getColumnHeaders().get("2024/03_pages"));
        assertEquals("Total", plugin.getColumnHeaders().get("gesamt_pages"));
        assertEquals("1,234", findProjectRow(plugin, "Kartause").getCells().get("2024/03_pages"));
        List<TableRow> rows = plugin.getTableRows();
        assertEquals("Total", rows.get(rows.size() - 1).getGroupLabel());
    }

    @Test
    public void calculate_germanDefault_unchanged() {
        kartauseRows.add(row("Kartause", "1234", "3", "2024/03"));
        mockStatics(-1);

        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();
        plugin.calculate();

        assertEquals("M\u00e4rz 2024", plugin.getColumnHeaders().get("2024/03_pages"));
        assertEquals("Gesamt", plugin.getColumnHeaders().get("gesamt_pages"));
        TableRow kartause = findProjectRow(plugin, "Kartause");
        assertEquals("1.234", kartause.getCells().get("2024/03_pages"));
        assertEquals("100,0%", kartause.getCells().get("2024/03_pct"));
        List<TableRow> rows = plugin.getTableRows();
        assertEquals("Gesamt", rows.get(rows.size() - 1).getGroupLabel());
    }

    @Test
    public void calculate_zeroMonth_showsZeroPercent() {
        kartauseRows.add(row("Kartause", "0", "2", "2024/01"));
        mockStatics(-1);

        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();
        plugin.calculate();

        assertNotNull(plugin.getTableRows());
        int checked = 0;
        // the bottom Gesamt row (last row) is not asserted
        List<TableRow> rows = plugin.getTableRows().subList(0, plugin.getTableRows().size() - 1);
        for (TableRow row : rows) {
            if (row.getSeparator()) {
                continue;
            }
            for (var cell : row.getCells().entrySet()) {
                if (cell.getKey().endsWith("_pct")) {
                    assertEquals("cell " + cell.getKey(), "0,0%", cell.getValue());
                    checked++;
                }
            }
        }
        assertTrue("expected percent cells to be checked", checked > 0);
    }

    @Test
    public void calculate_emptyGroup_sendsNoQuery() {
        configFolder = resourcesFolder + "emptygroup/";
        kartauseRows.add(row("Kartause", "10", "1", "2024/01"));
        mockStatics(1);

        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();
        plugin.calculate();

        PowerMock.verify(ProcessManager.class);
    }

    private static MasterImageCounter fakeCounter(int realCount) {
        return id -> new MasterImageCounter.CountResult(MasterImageCounter.Status.COUNTED, realCount);
    }

    @Test
    public void calculate_checkEnabled_storesResult() {
        configFolder = resourcesFolder + "check/";
        kartauseRows.add(row("Kartause", "10", "1", "2024/01"));
        candidateRows.add(new Object[] { "7", "T", "Kartause", "10", "10" });
        mockStatics(-1);

        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();
        plugin.setMasterImageCounter(fakeCounter(12));
        plugin.calculate();

        assertFalse(candidateQueries.isEmpty());
        ConsistencyResult result = plugin.getConsistencyResult();
        assertNotNull(result);
        assertEquals(1, result.getWarnings().size());
        ConsistencyWarning warning = result.getWarnings().get(0);
        assertEquals(7, warning.getProcessId());
        assertEquals(10, warning.getHistoryTotal());
        assertEquals(12, warning.getRealCount());
        assertEquals(1, result.getCheckedCount());
    }

    @Test
    public void calculate_checkDisabled_noCandidateQuery() {
        configFolder = resourcesFolder + "nocheck/";
        kartauseRows.add(row("Kartause", "10", "1", "2024/01"));
        candidateRows.add(new Object[] { "7", "T", "Kartause", "10", "10" });
        mockStatics(-1);

        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();
        plugin.setMasterImageCounter(fakeCounter(12));
        plugin.calculate();

        assertTrue(candidateQueries.isEmpty());
        assertNull(plugin.getConsistencyResult());
    }

    @Test
    public void calculate_noData_skipsCheck() {
        configFolder = resourcesFolder + "check/";
        candidateRows.add(new Object[] { "7", "T", "Kartause", "10", "10" });
        mockStatics(-1);
        PowerMock.reset(Helper.class);
        PowerMock.mockStatic(Helper.class);
        Helper.setFehlerMeldung("plugin_statistics_scanned_pages_error_noData");
        EasyMock.expectLastCall().once();
        PowerMock.replay(Helper.class);

        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();
        plugin.setMasterImageCounter(fakeCounter(12));
        plugin.calculate();

        assertNull(plugin.getConsistencyResult());
        assertTrue(candidateQueries.isEmpty());
        PowerMock.verify(Helper.class);
    }

    @Test
    public void reset_clearsConsistencyResult() {
        configFolder = resourcesFolder + "check/";
        kartauseRows.add(row("Kartause", "10", "1", "2024/01"));
        candidateRows.add(new Object[] { "7", "T", "Kartause", "10", "10" });
        mockStatics(-1);

        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();
        plugin.setMasterImageCounter(fakeCounter(12));
        plugin.calculate();
        assertNotNull(plugin.getConsistencyResult());

        plugin.resetStatistics();

        assertNull(plugin.getConsistencyResult());
    }
}
