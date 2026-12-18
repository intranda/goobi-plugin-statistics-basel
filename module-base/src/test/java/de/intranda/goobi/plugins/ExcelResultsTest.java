package de.intranda.goobi.plugins;

import static org.junit.Assert.assertEquals;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.easymock.EasyMock;
import org.easymock.IAnswer;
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
public class ExcelResultsTest {

    private static final int ALPHA = 3;
    private static final int GROUP_G1 = 2;
    private static final int BETA = 4;
    private static final int BOTTOM = 10;
    private static final int JAN_PAGES = 2;
    private static final int JAN_SHARE = 3;
    private static final int FEB_PAGES = 4;
    private static final int FEB_SHARE = 5;
    private static final int TOTAL_PAGES = 7;
    private static final int TOTAL_SHARE = 8;

    @BeforeClass
    public static void setUpClass() {
        String resources = Files.exists(Paths.get("src/test/resources/")) ? "src/test/resources/" : "target/test-classes/";
        System.setProperty("log4j.configurationFile", resources + "log4j2.xml");
    }

    private static Object[] row(String project, String pages, String month) {
        return new Object[] { project, pages, month };
    }

    private Sheet buildResultsSheet() {
        String resources = Files.exists(Paths.get("src/test/resources/")) ? "src/test/resources/" : "target/test-classes/";
        String configFolder = resources + "twogroups/";
        List<Object[]> alphaRows = List.of(row("Alpha", "60", "2024/01"), row("BETA", "40", "2024/02"));
        List<Object[]> gammaRows = List.of(row("Gamma", "40", "2024/01"), row("Gamma", "160", "2024/02"));

        PowerMock.mockStatic(ConfigurationHelper.class);
        ConfigurationHelper configurationHelper = EasyMock.createMock(ConfigurationHelper.class);
        EasyMock.expect(ConfigurationHelper.getInstance()).andReturn(configurationHelper).anyTimes();
        EasyMock.expect(configurationHelper.getConfigurationFolder()).andReturn(configFolder).anyTimes();
        EasyMock.replay(configurationHelper);
        PowerMock.replay(ConfigurationHelper.class);

        PowerMock.mockStatic(Helper.class);
        Helper.setFehlerMeldung(EasyMock.anyString());
        EasyMock.expectLastCall().anyTimes();
        PowerMock.mockStatic(ProcessManager.class);
        IAnswer<List> answer = () -> {
            Object[] args = EasyMock.getCurrentArguments();
            String sql = (String) args[0];
            List<Object> params = List.of((Object[]) args[1]);
            List<Object> rows = new ArrayList<>();
            if (sql.startsWith("SELECT projekte.titel") && params.contains("Alpha")) {
                rows.addAll(alphaRows);
            } else if (sql.startsWith("SELECT projekte.titel") && params.contains("Gamma")) {
                rows.addAll(gammaRows);
            }
            return rows;
        };
        EasyMock.expect(ProcessManager.runSQL(EasyMock.anyString(), EasyMock.anyObject(Object[].class))).andAnswer(answer).anyTimes();
        PowerMock.replay(Helper.class, ProcessManager.class);

        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();
        plugin.setOutputLanguageSource(() -> new OutputLanguage(Locale.ENGLISH, "Total", "Projects"));
        plugin.calculate();
        Workbook workbook = plugin.buildExcel();
        return workbook.getSheet("results");
    }

    private static void assertNumeric(Sheet sheet, int row, int column, double expected, double delta) {
        Cell cell = sheet.getRow(row).getCell(column);
        assertEquals(CellType.NUMERIC, cell.getCellType());
        assertEquals(expected, cell.getNumericCellValue(), delta);
    }

    @Test
    public void theExcelTotalsContainTheComputedNumbers() {
        Sheet sheet = buildResultsSheet();

        assertNumeric(sheet, ALPHA, TOTAL_PAGES, 60, 0.0001);
        assertNumeric(sheet, GROUP_G1, TOTAL_PAGES, 100, 0.0001);
        assertNumeric(sheet, BOTTOM, TOTAL_PAGES, 300, 0.0001);
    }

    @Test
    public void theExcelTotalSharesContainTheComputedFractions() {
        Sheet sheet = buildResultsSheet();

        assertNumeric(sheet, ALPHA, TOTAL_SHARE, 0.2, 0.001);
        assertNumeric(sheet, GROUP_G1, TOTAL_SHARE, 0.3333, 0.001);
    }

    @Test
    public void theExcelMonthCellsContainThePageNumbersAndShares() {
        Sheet sheet = buildResultsSheet();

        assertNumeric(sheet, ALPHA, JAN_PAGES, 60, 0.001);
        assertNumeric(sheet, ALPHA, JAN_SHARE, 0.6, 0.001);
        assertNumeric(sheet, BETA, FEB_PAGES, 40, 0.001);
        assertNumeric(sheet, BETA, FEB_SHARE, 0.2, 0.001);
    }
}
