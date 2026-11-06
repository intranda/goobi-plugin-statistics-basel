package de.intranda.goobi.plugins;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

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

@RunWith(PowerMockRunner.class)
@PrepareForTest({ ConfigurationHelper.class, Helper.class })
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
        EasyMock.expect(configurationHelper.getConfigurationFolder()).andReturn(resourcesFolder).anyTimes();
        EasyMock.replay(configurationHelper);
        PowerMock.replay(ConfigurationHelper.class);

        PowerMock.mockStatic(Helper.class);
        EasyMock.expect(Helper.getTranslation(EasyMock.anyString()))
                .andAnswer(() -> (String) EasyMock.getCurrentArguments()[0])
                .anyTimes();
        PowerMock.replay(Helper.class);
    }

    private ExcelCreator creatorWithPages(int pages) {
        Group group = new Group();
        group.setName("TestGruppe");
        group.getValues().add(new Interval("ProjektA", "2024/01", pages, 5, 1.0f));
        group.getTotalValues().add(new Interval("total", "2024/01", pages, 5, 1.0f));

        Set<String> dates = new LinkedHashSet<>();
        dates.add("2024/01");

        return new ExcelCreator(Collections.singletonList(group), dates, "Sammlungen", OutputLanguage.GERMAN);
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
        creator.setConsistencyResult(new ConsistencyResult(warnings, 3, 2, notChecked));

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
        creator.setConsistencyResult(new ConsistencyResult(new ArrayList<>(), 3, 0, new ArrayList<>()));

        try (Workbook wb = creator.buildWorkbook()) {
            Sheet sheet = wb.getSheet("warnings");
            assertNotNull("sheet 'warnings' must exist", sheet);
            assertEquals(PREFIX + "noWarnings", sheet.getRow(1).getCell(0).getStringCellValue());
        }
    }

    @Test
    public void resultsSheetUnchanged() throws Exception {
        ExcelCreator creator = creatorWithPages(100);
        creator.setConsistencyResult(new ConsistencyResult(new ArrayList<>(), 3, 0, new ArrayList<>()));

        try (Workbook wb = creator.buildWorkbook()) {
            assertEquals("results", wb.getSheetName(0));
            assertEquals("warnings", wb.getSheetName(1));
        }
    }

    @Test
    public void zeroMonth_percentFormulasUseIferror() throws Exception {
        try (Workbook wb = creatorWithPages(0).buildWorkbook()) {
            Sheet sheet = wb.getSheet("results");
            assertNotNull(sheet);

            // Selection rule: formula cells in the results sheet whose formula contains "/SUM(",
            // i.e. exactly the cells produced by createTotalPercentagesPerRow.
            int checked = 0;
            for (Row row : sheet) {
                for (Cell cell : row) {
                    if (cell.getCellType() == CellType.FORMULA && cell.getCellFormula().contains("/SUM(")) {
                        checked++;
                        assertTrue("formula must start with IFERROR( but was " + cell.getCellFormula(),
                                cell.getCellFormula().startsWith("IFERROR("));
                    }
                }
            }
            assertTrue("at least one percent formula must have been checked", checked > 0);
        }
    }
}
