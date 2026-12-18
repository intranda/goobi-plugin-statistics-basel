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

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.easymock.EasyMock;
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
public class ExcelWarningsSheetTest {

    private static final String PREFIX = "plugin_statistics_scanned_pages_";

    private static String resourcesFolder;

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
        PowerMock.mockStatic(ConfigurationHelper.class);
        ConfigurationHelper configurationHelper = EasyMock.createMock(ConfigurationHelper.class);
        EasyMock.expect(ConfigurationHelper.getInstance()).andReturn(configurationHelper).anyTimes();
        EasyMock.expect(configurationHelper.getConfigurationFolder()).andReturn(resourcesFolder + "onegroup/").anyTimes();
        EasyMock.replay(configurationHelper);
        PowerMock.replay(ConfigurationHelper.class);

        PowerMock.mockStatic(Helper.class);
        EasyMock.expect(Helper.getTranslation(EasyMock.anyString()))
                .andAnswer(() -> (String) EasyMock.getCurrentArguments()[0])
                .anyTimes();
        PowerMock.replay(Helper.class);
        PowerMock.mockStatic(ProcessManager.class);
    }

    private ExcelCreator creatorWithPages(int pages) {
        List<Object> rows = List.of((Object) new Object[] { "ProjektA", String.valueOf(pages), "2024/01" });
        EasyMock.expect(ProcessManager.runSQL(EasyMock.anyString(), EasyMock.anyObject(Object[].class))).andReturn(rows).anyTimes();
        PowerMock.replay(ProcessManager.class);

        OutputLanguage language = new OutputLanguage(Locale.GERMAN, "Gesamt", "Projekte");
        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();
        plugin.setOutputLanguageSource(() -> language);
        plugin.calculate();
        return new ExcelCreator(plugin.getReport(), "Sammlungen", language);
    }

    @Test
    public void noResult_noWarningsSheet() throws Exception {
        try (Workbook wb = creatorWithPages(100).buildWorkbook()) {
            assertNull(wb.getSheet("warnings"));
        }
    }

    @Test
    public void warnings_rowsWithNumbers() throws Exception {
        List<ConsistencyWarning> warnings = new ArrayList<>();
        warnings.add(new ConsistencyWarning(7, "T", "P", 10, 12));
        List<ConsistencyCandidate> notChecked = new ArrayList<>();
        notChecked.add(new ConsistencyCandidate(9, "N", "Q", 5, 5));

        ExcelCreator creator = creatorWithPages(100);
        creator.setConsistencyResult(new ConsistencyResult(warnings, 2, notChecked));

        try (Workbook wb = creator.buildWorkbook()) {
            Sheet sheet = wb.getSheet("warnings");
            assertNotNull("sheet 'warnings' must exist", sheet);

            // header row
            Row header = sheet.getRow(0);
            String[] keys = { "processId", "processTitle", "project", "historyTotal", "realCount", "difference" };
            for (int i = 0; i < keys.length; i++) {
                assertEquals(PREFIX + keys[i], header.getCell(i).getStringCellValue());
            }

            // warning row, numbers are real numeric cells
            Row row = sheet.getRow(1);
            assertEquals(CellType.NUMERIC, row.getCell(0).getCellType());
            assertEquals(7, row.getCell(0).getNumericCellValue(), 0.0001);
            assertEquals("T", row.getCell(1).getStringCellValue());
            assertEquals("P", row.getCell(2).getStringCellValue());
            assertEquals(CellType.NUMERIC, row.getCell(3).getCellType());
            assertEquals(10, row.getCell(3).getNumericCellValue(), 0.0001);
            assertEquals(CellType.NUMERIC, row.getCell(4).getCellType());
            assertEquals(12, row.getCell(4).getNumericCellValue(), 0.0001);
            assertEquals(CellType.NUMERIC, row.getCell(5).getCellType());
            assertEquals(2, row.getCell(5).getNumericCellValue(), 0.0001);

            // row 2 is empty, then the summary lines
            Row empty = sheet.getRow(2);
            if (empty != null) {
                for (Cell cell : empty) {
                    assertTrue(cell.getCellType() == CellType.BLANK);
                }
            }
            Row swapped = sheet.getRow(3);
            assertEquals(PREFIX + "swappedOut", swapped.getCell(0).getStringCellValue());
            assertEquals(2, swapped.getCell(1).getNumericCellValue(), 0.0001);
            Row notCheckedRow = sheet.getRow(4);
            assertEquals(PREFIX + "notChecked", notCheckedRow.getCell(0).getStringCellValue());
            assertEquals("9", notCheckedRow.getCell(1).getStringCellValue());
        }
    }

    @Test
    public void emptyWarnings_showsNoWarningsLine() throws Exception {
        ExcelCreator creator = creatorWithPages(100);
        creator.setConsistencyResult(new ConsistencyResult(new ArrayList<>(), 0, new ArrayList<>()));

        try (Workbook wb = creator.buildWorkbook()) {
            Sheet sheet = wb.getSheet("warnings");
            assertNotNull("sheet 'warnings' must exist", sheet);
            assertEquals(PREFIX + "noWarnings", sheet.getRow(1).getCell(0).getStringCellValue());
        }
    }

    @Test
    public void resultsSheetUnchanged() throws Exception {
        ExcelCreator creator = creatorWithPages(100);
        creator.setConsistencyResult(new ConsistencyResult(new ArrayList<>(), 0, new ArrayList<>()));

        try (Workbook wb = creator.buildWorkbook()) {
            assertEquals("results", wb.getSheetName(0));
            assertEquals("warnings", wb.getSheetName(1));
        }
    }

    @Test
    public void aMonthWithoutPagesHasShareZeroInTheExcelFile() throws Exception {
        try (Workbook wb = creatorWithPages(0).buildWorkbook()) {
            Sheet sheet = wb.getSheet("results");
            assertNotNull(sheet);

            // row 2 is the group row, row 3 the project row; column 3 is the month share, column 6 the total share
            for (int rowIndex : new int[] { 2, 3 }) {
                for (int column : new int[] { 3, 6 }) {
                    Cell cell = sheet.getRow(rowIndex).getCell(column);
                    assertEquals(CellType.NUMERIC, cell.getCellType());
                    assertEquals(0, cell.getNumericCellValue(), 0.0001);
                }
            }
        }
    }
}
