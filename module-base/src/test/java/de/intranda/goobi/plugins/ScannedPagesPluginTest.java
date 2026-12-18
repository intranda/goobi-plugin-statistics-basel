package de.intranda.goobi.plugins;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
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
public class ScannedPagesPluginTest {

    private static String resourcesFolder;

    private String configFolder;

    private static final java.util.function.Supplier<OutputLanguage> LANGUAGE = () -> new OutputLanguage(Locale.GERMAN, "Gesamt", "Projekte");

    @BeforeClass
    public static void setUpClass() throws Exception {
        resourcesFolder = "src/test/resources/"; // for junit tests in eclipse

        if (!Files.exists(Paths.get(resourcesFolder))) {
            resourcesFolder = "target/test-classes/"; // to run mvn test from cli or in jenkins
        }

        String log4jFile = resourcesFolder + "log4j2.xml"; // for junit tests in eclipse

        System.setProperty("log4j.configurationFile", log4jFile);
    }

    @Before
    public void setUp() throws Exception {
        configFolder = resourcesFolder;

        PowerMock.mockStatic(ConfigurationHelper.class);
        ConfigurationHelper configurationHelper = EasyMock.createMock(ConfigurationHelper.class);
        EasyMock.expect(ConfigurationHelper.getInstance()).andReturn(configurationHelper).anyTimes();
        EasyMock.expect(configurationHelper.getConfigurationFolder()).andAnswer(() -> configFolder).anyTimes();
        EasyMock.replay(configurationHelper);
        PowerMock.replay(ConfigurationHelper.class);
    }

    /** Calculates the "onegroup" configuration (one project) with the given history rows and builds the Excel workbook. */
    private Workbook buildWorkbook(String type, Object[]... rows) {
        configFolder = resourcesFolder + "onegroup/";
        PowerMock.mockStatic(ProcessManager.class);
        EasyMock.expect(ProcessManager.runSQL(EasyMock.anyString(), EasyMock.anyObject(Object[].class))).andReturn(List.of((Object[]) rows)).anyTimes();
        PowerMock.replay(ProcessManager.class);

        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();
        plugin.setSelectedType(type);
        plugin.setOutputLanguageSource(() -> LANGUAGE.get());
        plugin.calculate();
        return plugin.buildExcel();
    }

    private static Object[] row(String month, String pages) {
        return new Object[] { "ProjektA", pages, month };
    }

    @Test
    public void testVersion() throws IOException {
        String s = "xyz";
        assertNotNull(s);
    }

    @Test
    public void testReadCollections() {
        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();

        Map<String, List<String>> fixture = plugin.getCategories().get("Sammlungen");
        assertNotNull(fixture);
        assertEquals(3, fixture.size());
        assertNull(fixture.get("not existing"));

        assertNotNull(fixture.get("Handschriften"));
        assertEquals(3, fixture.get("Handschriften").size());
        assertEquals("Kartause", fixture.get("Handschriften").get(0));
        assertEquals("Handschriften allgemein", fixture.get("Handschriften").get(1));
        assertEquals("E-Codices", fixture.get("Handschriften").get(2));
    }

    @Test
    public void testReadColumns() {
        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();

        Map<String, List<String>> fixture = plugin.getCategories().get("Säulen");
        assertNotNull(fixture);
        assertEquals(4, fixture.size());
        assertNull(fixture.get("not existing"));

        assertNotNull(fixture.get("Systematische Digitalisierung"));
        assertEquals(9, fixture.get("Systematische Digitalisierung").size());
        assertEquals("Handschriften allgemein", fixture.get("Systematische Digitalisierung").get(2));

    }
    @Test
    public void testExcelHeaderAlignsWithGesamtColumn() throws IOException {
        PowerMock.mockStatic(Helper.class);
        EasyMock.expect(Helper.getTranslation(EasyMock.anyString()))
                .andAnswer(() -> (String) EasyMock.getCurrentArguments()[0])
                .anyTimes();
        PowerMock.replay(Helper.class);

        Workbook wb = buildWorkbook("Sammlungen", row("2024/01", "100"), row("2024/02", "200"));
        try {
            Sheet sheet = wb.getSheet("results");
            assertNotNull("sheet 'results' must exist", sheet);

            Row header = sheet.getRow(0);
            int gesamtHeaderCol = -1;
            for (int i = 0; i < header.getLastCellNum(); i++) {
                Cell c = header.getCell(i);
                if (c != null && c.getCellType() == CellType.STRING && "Gesamt".equals(c.getStringCellValue())) {
                    gesamtHeaderCol = i;
                    break;
                }
            }
            assertTrue("'Gesamt' header must be present", gesamtHeaderCol >= 0);

            // The bottom total row is the last row of the sheet; its 'Gesamt' sum cell
            // must sit directly below the 'Gesamt' header column.
            Row bottom = sheet.getRow(sheet.getLastRowNum());
            Cell gesamtDataCell = bottom.getCell(gesamtHeaderCol);
            assertNotNull("data cell below 'Gesamt' header (column " + gesamtHeaderCol + ") must exist", gesamtDataCell);
            assertEquals("cell below 'Gesamt' header must be a number", CellType.NUMERIC, gesamtDataCell.getCellType());
            assertEquals("cell below 'Gesamt' header must hold the grand total", 300, gesamtDataCell.getNumericCellValue(), 0.0001);
        } finally {
            wb.close();
        }
    }

    @Test
    public void excel_english_headers() throws IOException {
        PowerMock.mockStatic(Helper.class);
        PowerMock.replay(Helper.class);
        configFolder = resourcesFolder + "onegroup/";
        PowerMock.mockStatic(ProcessManager.class);
        EasyMock.expect(ProcessManager.runSQL(EasyMock.anyString(), EasyMock.anyObject(Object[].class)))
                .andReturn(List.<Object>of((Object) row("2024/03", "100"))).anyTimes();
        PowerMock.replay(ProcessManager.class);
        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();
        plugin.setSelectedType("S\u00e4ulen");
        plugin.setOutputLanguageSource(() -> new OutputLanguage(Locale.ENGLISH, "Total", "Projects"));
        plugin.calculate();
        Workbook wb = plugin.buildExcel();
        try {
            Sheet sheet = wb.getSheet("results");
            Row header = sheet.getRow(0);
            assertEquals("S\u00e4ulen", header.getCell(0).getStringCellValue());
            assertEquals("Projects", header.getCell(1).getStringCellValue());
            assertEquals("March 2024", header.getCell(2).getStringCellValue());
            boolean totalFound = false;
            for (Cell c : header) {
                totalFound |= c.getCellType() == CellType.STRING && "Total".equals(c.getStringCellValue());
            }
            assertTrue("'Total' header must be present", totalFound);
            assertEquals("Total", sheet.getRow(sheet.getLastRowNum()).getCell(0).getStringCellValue());
        } finally {
            wb.close();
        }
    }

    @Test
    public void testGroupNameCellIsStringType() throws IOException {
        PowerMock.mockStatic(Helper.class);
        EasyMock.expect(Helper.getTranslation(EasyMock.anyString()))
                .andAnswer(() -> (String) EasyMock.getCurrentArguments()[0])
                .anyTimes();
        PowerMock.replay(Helper.class);

        Workbook wb = buildWorkbook("Sammlungen", row("2024/01", "100"));
        try {
            Sheet sheet = wb.getSheet("results");
            // search for a cell in column 0 holding the group name
            Cell groupNameCell = null;
            for (int r = 0; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null) {
                    continue;
                }
                Cell c = row.getCell(0);
                if (c != null && c.getCellType() == CellType.STRING && "GruppeMitName".equals(c.getStringCellValue())) {
                    groupNameCell = c;
                    break;
                }
            }
            assertNotNull("group name cell must exist as STRING with value 'GruppeMitName'", groupNameCell);
            assertEquals("group name cell must be of STRING type", CellType.STRING, groupNameCell.getCellType());
        } finally {
            wb.close();
        }
    }

    @Test
    public void testResetStatisticsKeepsSelectedTypeValid() {
        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();
        plugin.setSelectedType("Säulen");

        plugin.resetStatistics();

        assertEquals("resetStatistics must reset to the default type, not null",
                "Sammlungen", plugin.getSelectedType());
        assertNull(plugin.getStartDateDate());
        assertNull(plugin.getEndDateDate());
    }

    @Test
    public void testBottomGesamtRowDoesNotUseDarkGrayBackground() throws IOException {
        PowerMock.mockStatic(Helper.class);
        EasyMock.expect(Helper.getTranslation(EasyMock.anyString()))
                .andAnswer(() -> (String) EasyMock.getCurrentArguments()[0])
                .anyTimes();
        PowerMock.replay(Helper.class);

        Workbook wb = buildWorkbook("Sammlungen", row("2024/01", "100"));
        try {
            Sheet sheet = wb.getSheet("results");
            Row bottom = sheet.getRow(sheet.getLastRowNum());

            // Every cell of the bottom 'Gesamt' row must avoid the dark-gray (#a6a6a6) fill
            // that the group-total rows and sub-rows do not use either.
            for (int c = 0; c < bottom.getLastCellNum(); c++) {
                Cell cell = bottom.getCell(c);
                if (cell == null) {
                    continue;
                }
                XSSFCellStyle style = (XSSFCellStyle) cell.getCellStyle();
                XSSFColor fg = style.getFillForegroundXSSFColor();
                String argb = fg != null ? fg.getARGBHex() : null;
                assertFalse("bottom 'Gesamt' cell at column " + c + " must not use dark gray (a6a6a6); was: " + argb,
                        argb != null && argb.toUpperCase().endsWith("A6A6A6"));
            }
        } finally {
            wb.close();
        }
    }

    @Test
    public void testBottomGesamtRowHasThinTopBorderOnly() throws IOException {
        PowerMock.mockStatic(Helper.class);
        EasyMock.expect(Helper.getTranslation(EasyMock.anyString()))
                .andAnswer(() -> (String) EasyMock.getCurrentArguments()[0])
                .anyTimes();
        PowerMock.replay(Helper.class);

        Workbook wb = buildWorkbook("Sammlungen", row("2024/01", "100"), row("2024/02", "200"));
        try {
            Sheet sheet = wb.getSheet("results");
            Row bottom = sheet.getRow(sheet.getLastRowNum());

            // Every bottom-row cell must have a THIN top border; no MEDIUM frame on the
            // other three sides (we want only a slim separator above the 'Gesamt' row).
            for (int c = 0; c < bottom.getLastCellNum(); c++) {
                Cell cell = bottom.getCell(c);
                if (cell == null) {
                    continue;
                }
                assertEquals("top border at col " + c + " must be THIN",
                        BorderStyle.THIN, cell.getCellStyle().getBorderTop());
                assertFalse("left border at col " + c + " must not be MEDIUM",
                        cell.getCellStyle().getBorderLeft() == BorderStyle.MEDIUM);
                assertFalse("right border at col " + c + " must not be MEDIUM",
                        cell.getCellStyle().getBorderRight() == BorderStyle.MEDIUM);
                assertFalse("bottom border at col " + c + " must not be MEDIUM",
                        cell.getCellStyle().getBorderBottom() == BorderStyle.MEDIUM);
            }
        } finally {
            wb.close();
        }
    }

    @Test
    public void testBottomGesamtRowTopBorderIsBlack() throws IOException {
        PowerMock.mockStatic(Helper.class);
        EasyMock.expect(Helper.getTranslation(EasyMock.anyString()))
                .andAnswer(() -> (String) EasyMock.getCurrentArguments()[0])
                .anyTimes();
        PowerMock.replay(Helper.class);

        Workbook wb = buildWorkbook("Sammlungen", row("2024/01", "100"), row("2024/02", "200"));
        try {
            Sheet sheet = wb.getSheet("results");
            Row bottom = sheet.getRow(sheet.getLastRowNum());
            short black = IndexedColors.BLACK.getIndex();
            // The thin top-border must be black across the whole row so the separator above
            // the 'Gesamt' row is drawn consistently — including the separator column that
            // RegionUtil creates on the fly.
            for (int c = 0; c < bottom.getLastCellNum(); c++) {
                Cell cell = bottom.getCell(c);
                if (cell == null) {
                    continue;
                }
                assertEquals("top border colour must be black at col " + c,
                        black, cell.getCellStyle().getTopBorderColor());
            }
        } finally {
            wb.close();
        }
    }
}
