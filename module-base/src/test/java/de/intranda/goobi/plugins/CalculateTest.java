package de.intranda.goobi.plugins;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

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

    private static TableRow findProjectRow(BaselStatisticsPlugin plugin, String project) {
        return plugin.getTableRows().stream().filter(r -> project.equals(r.getProjectLabel())).findFirst().orElse(null);
    }

    @Test
    public void calculate_buildsTableFromHistoryRows() {
        kartauseRows.add(row("Kartause", "120", "3", "2024/01"));
        kartauseRows.add(row("Kartause", "-5", "1", "2024/02"));
        mockStatics(-1);

        BaselStatisticsPlugin plugin = new BaselStatisticsPlugin();
        plugin.calculate();

        assertNotNull(plugin.getResultList());
        TableRow kartause = findProjectRow(plugin, "Kartause");
        assertNotNull(kartause);
        assertEquals("120", kartause.getCells().get("2024/01_pages"));
        assertEquals("-5", kartause.getCells().get("2024/02_pages"));
        assertEquals("115", kartause.getCells().get("gesamt_pages"));
    }

    @Test
    public void calculate_zeroMonth_showsZeroPercent() {
        kartauseRows.add(row("Kartause", "0", "2", "2024/01"));
        mockStatics(-1);

        BaselStatisticsPlugin plugin = new BaselStatisticsPlugin();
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

        BaselStatisticsPlugin plugin = new BaselStatisticsPlugin();
        plugin.calculate();

        PowerMock.verify(ProcessManager.class);
    }
}
