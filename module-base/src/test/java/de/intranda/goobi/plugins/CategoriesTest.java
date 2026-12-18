package de.intranda.goobi.plugins;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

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
public class CategoriesTest {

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

    /** Lenient mocks for Helper.setFehlerMeldung and ProcessManager.runSQL. */
    private void mockStatics() {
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
        EasyMock.expect(ProcessManager.runSQL(EasyMock.anyString(), EasyMock.anyObject(Object[].class))).andAnswer(answer).anyTimes();
        PowerMock.replay(Helper.class, ProcessManager.class);
    }

    /** Strict mock: Helper.setFehlerMeldung must be called exactly once with the given key. */
    private void mockStrictError(String key) {
        PowerMock.mockStatic(Helper.class);
        Helper.setFehlerMeldung(key);
        EasyMock.expectLastCall().once();
        PowerMock.mockStatic(ProcessManager.class);
        PowerMock.replay(Helper.class, ProcessManager.class);
    }

    @Test
    public void twoCategories_defaultIsFirstCategory() {
        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();

        assertEquals(List.of("Sammlungen", "Säulen"), plugin.getPossibleTypes());
        assertEquals("Sammlungen", plugin.getSelectedType());
    }

    @Test
    public void threeCategories_allOffered_inConfigOrder() {
        configFolder = resourcesFolder + "threecategories/";
        kartauseRows.add(new Object[] { "Kartause", "10", "2024/01" });
        mockStatics();

        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();

        assertEquals(List.of("A", "Säulen", "X & Y"), plugin.getPossibleTypes());

        plugin.setSelectedType("X & Y");
        plugin.setOutputLanguageSource(() -> new OutputLanguage(Locale.GERMAN, "Gesamt", "Projekte"));
        plugin.calculate();

        assertNotNull(plugin.getTableRows());
        assertEquals(List.of("XY1", "Gesamt"),
                plugin.getTableRows().stream().map(TableRow::getGroupLabel).filter(l -> !l.isEmpty()).toList());
    }

    @Test
    public void duplicateGroups_areMerged() {
        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();

        assertEquals(3, plugin.getCategories().get("Sammlungen").size());
        assertEquals(List.of("Firmenarchive Sutter & Sutter", "SWA Archivalien", "Autographensammlung", "Bernoulli-Briefe"),
                plugin.getCategories().get("Sammlungen").get("SWA"));
    }

    @Test
    public void duplicateCategories_areMerged() {
        configFolder = resourcesFolder + "threecategories/";
        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();

        assertEquals(1, plugin.getPossibleTypes().stream().filter("A"::equals).count());
        assertEquals(List.of("G1", "G2"), new ArrayList<>(plugin.getCategories().get("A").keySet()));
        assertEquals(List.of("Kartause"), plugin.getCategories().get("A").get("G2"));
    }

    @Test
    public void namelessCategory_isSkipped() {
        configFolder = resourcesFolder + "threecategories/";
        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();

        assertEquals(List.of("A", "Säulen", "X & Y"), plugin.getPossibleTypes());
        assertEquals(3, plugin.getCategories().size());
    }

    @Test
    public void noCategory_showsErrorAndNoResult() {
        configFolder = resourcesFolder + "nocategory/";
        mockStrictError("plugin_statistics_scanned_pages_error_noCategory");

        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();
        assertTrue(plugin.getPossibleTypes().isEmpty());
        assertNull(plugin.getSelectedType());
        plugin.calculate();

        assertNull(plugin.getTableRows());
        PowerMock.verify(Helper.class);
    }

    @Test
    public void unknownType_showsInvalidType() {
        mockStrictError("plugin_statistics_scanned_pages_error_invalidType");

        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();
        plugin.setSelectedType("gone");
        plugin.calculate();

        assertNull(plugin.getTableRows());
        PowerMock.verify(Helper.class);
    }

    @Test
    public void reset_selectsFirstCategory() {
        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();
        plugin.setSelectedType("Säulen");

        plugin.resetStatistics();

        assertEquals("Sammlungen", plugin.getSelectedType());
    }
}
