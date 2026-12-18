package de.intranda.goobi.plugins;

import de.sub.goobi.helper.FacesContextHelper;
import de.sub.goobi.helper.Helper;
import jakarta.faces.context.FacesContext;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.extern.log4j.Log4j2;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.RegionUtil;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.IOException;
import java.io.OutputStream;
import java.util.*;
import java.util.stream.Collectors;

/** Writes a {@link Report} as Excel workbook with the computed numbers. */
@Log4j2
@RequiredArgsConstructor
public class ExcelCreator {

    private final Report report;
    private final String selectedType;
    private final OutputLanguage language;

    @Setter
    private ConsistencyResult consistencyResult;

    private final Workbook wb = new XSSFWorkbook();

    private final java.awt.Color colorBackgroundLight = java.awt.Color.decode("#f2f2f2");

    private Font boldFont;

    private short percentFormat;

    private final Map<String, CellStyle> cellStyleMap = new HashMap<>();

    private boolean backgroundColorToggle = true;

    Workbook buildWorkbook() {
        boldFont = wb.createFont();
        boldFont.setBold(true);
        percentFormat = wb.createDataFormat().getFormat("0.00%");

        Sheet sheet = wb.createSheet("results");
        int gapColumn = 2 + 2 * report.months().size();
        createHeader(sheet);

        int rowIndex = createEmptyRow(sheet, 1);
        for (Report.GroupLines lines : report.groups()) {
            Row groupRow = sheet.createRow(rowIndex++);
            Cell name = groupRow.createCell(0, CellType.STRING);
            name.setCellValue(lines.group().name());
            name.setCellStyle(buildCellStyle(null, true, false, false));
            fillValues(groupRow, lines.group(), true);
            for (Report.Line project : lines.projects()) {
                Row projectRow = sheet.createRow(rowIndex++);
                projectRow.createCell(1, CellType.STRING).setCellValue(project.name());
                fillValues(projectRow, project, false);
            }
            rowIndex = createEmptyRow(sheet, rowIndex);
        }

        Row totalRow = sheet.createRow(rowIndex);
        createBottomRow(totalRow, gapColumn);
        applyTopBorderToRow(sheet, rowIndex, 0, gapColumn + 2);

        autoSizeWithBoldCorrection(sheet, 0);
        autoSizeWithBoldCorrection(sheet, 1);

        if (consistencyResult != null) {
            createWarningsSheet();
        }
        return wb;
    }

    private void createHeader(Sheet sheet) {
        List<String> headers = new ArrayList<>(List.of(selectedType, language.projectsLabel()));
        for (String month : report.months()) {
            headers.add(language.monthLabel(month));
            headers.add("%");
        }
        headers.addAll(List.of("", language.totalLabel(), "%"));

        backgroundColorToggle = true;
        Row headerRow = sheet.createRow(0);
        for (int column = 0; column < headers.size(); column++) {
            String header = headers.get(column);
            Cell cell = headerRow.createCell(column);
            cell.setCellValue(header);
            if (header.isEmpty()) {
                continue;
            }
            if (column < 2) {
                cell.setCellStyle(buildCellStyle(null, true, false, false));
            } else {
                cell.setCellStyle(buildCellStyle(getBackgroundColor(), true, false, true));
                if (header.contains("%")) {
                    toggleColor();
                }
            }
            if (header.length() > 8) {
                autoSizeWithBoldCorrection(sheet, column);
            }
        }
    }

    /** Pages and shares of every month, then the total with its share. */
    private void fillValues(Row row, Report.Line line, boolean bold) {
        backgroundColorToggle = true;
        int column = 2;
        for (String month : report.months()) {
            numeric(row, column++, line.pages(month), buildCellStyle(getBackgroundColor(), bold, false, false));
            numeric(row, column++, report.monthShare(line.pages(month), month), buildCellStyle(getBackgroundColor(), bold, true, false));
            toggleColor();
        }
        numeric(row, ++column, line.total(), buildCellStyle(getBackgroundColor(), bold, false, false));
        numeric(row, ++column, report.totalShare(line.total()), buildCellStyle(getBackgroundColor(), bold, true, false));
    }

    private void createBottomRow(Row row, int gapColumn) {
        backgroundColorToggle = true;
        Cell label = row.createCell(0, CellType.STRING);
        label.setCellValue(language.totalLabel());
        label.setCellStyle(buildCellStyle(null, true, false, false));
        row.createCell(1, CellType.BLANK).setCellStyle(buildCellStyle(null, false, false, false));
        int column = 2;
        for (String month : report.months()) {
            numeric(row, column++, report.monthTotals().get(month), buildCellStyle(getBackgroundColor(), true, false, false));
            row.createCell(column++, CellType.BLANK).setCellStyle(buildCellStyle(getBackgroundColor(), false, true, false));
            toggleColor();
        }
        numeric(row, gapColumn + 1, report.grandTotal(), buildCellStyle(getBackgroundColor(), true, false, false));
        row.createCell(gapColumn + 2, CellType.BLANK).setCellStyle(buildCellStyle(getBackgroundColor(), false, true, false));
    }

    private int createEmptyRow(Sheet sheet, int rowIndex) {
        backgroundColorToggle = true;
        Row row = sheet.createRow(rowIndex);
        int column = 2;
        for (int i = 0; i < report.months().size(); i++) {
            row.createCell(column++, CellType.BLANK).setCellStyle(buildCellStyle(getBackgroundColor(), false, false, false));
            row.createCell(column++, CellType.BLANK).setCellStyle(buildCellStyle(getBackgroundColor(), false, false, false));
            toggleColor();
        }
        column++;
        row.createCell(column++, CellType.BLANK).setCellStyle(buildCellStyle(getBackgroundColor(), false, false, false));
        row.createCell(column, CellType.BLANK).setCellStyle(buildCellStyle(getBackgroundColor(), false, false, false));
        return rowIndex + 1;
    }

    private static void numeric(Row row, int column, double value, CellStyle style) {
        Cell cell = row.createCell(column, CellType.NUMERIC);
        cell.setCellValue(value);
        cell.setCellStyle(style);
    }

    private void createWarningsSheet() {
        String prefix = "plugin_statistics_scanned_pages_";
        Sheet warningsSheet = wb.createSheet("warnings");
        String[] keys = { "processId", "processTitle", "project", "historyTotal", "realCount", "difference" };
        Row header = warningsSheet.createRow(0);
        for (int i = 0; i < keys.length; i++) {
            Cell cell = header.createCell(i, CellType.STRING);
            cell.setCellValue(Helper.getTranslation(prefix + keys[i]));
            cell.setCellStyle(buildCellStyle(null, true, false, false));
        }

        int rowIndex = 1;
        for (ConsistencyWarning warning : consistencyResult.getWarnings()) {
            Row row = warningsSheet.createRow(rowIndex++);
            row.createCell(0, CellType.NUMERIC).setCellValue(warning.getProcessId());
            row.createCell(1, CellType.STRING).setCellValue(warning.getProcessTitle());
            row.createCell(2, CellType.STRING).setCellValue(warning.getProjectTitle());
            row.createCell(3, CellType.NUMERIC).setCellValue(warning.getHistoryTotal());
            row.createCell(4, CellType.NUMERIC).setCellValue(warning.getRealCount());
            row.createCell(5, CellType.NUMERIC).setCellValue(warning.getDifference());
        }
        if (consistencyResult.getWarnings().isEmpty()) {
            warningsSheet.createRow(rowIndex++).createCell(0, CellType.STRING).setCellValue(Helper.getTranslation(prefix + "noWarnings"));
        }

        // empty separator row
        rowIndex++;
        if (consistencyResult.getSwappedOutCount() > 0) {
            Row row = warningsSheet.createRow(rowIndex++);
            row.createCell(0, CellType.STRING).setCellValue(Helper.getTranslation(prefix + "swappedOut"));
            row.createCell(1, CellType.NUMERIC).setCellValue(consistencyResult.getSwappedOutCount());
        }
        if (!consistencyResult.getNotChecked().isEmpty()) {
            Row row = warningsSheet.createRow(rowIndex);
            row.createCell(0, CellType.STRING).setCellValue(Helper.getTranslation(prefix + "notChecked"));
            row.createCell(1, CellType.STRING).setCellValue(consistencyResult.getNotChecked().stream()
                    .map(c -> String.valueOf(c.getProcessId()))
                    .collect(Collectors.joining(", ")));
        }

        for (int i = 0; i < keys.length; i++) {
            autoSizeWithBoldCorrection(warningsSheet, i);
        }
    }

    private void applyTopBorderToRow(Sheet sheet, int rowIndex, int firstColumn, int lastColumn) {
        CellRangeAddress range = new CellRangeAddress(rowIndex, rowIndex, firstColumn, lastColumn);
        RegionUtil.setBorderTop(BorderStyle.THIN, range, sheet);
        // buildCellStyle() leaves the cached styles with GREY_25_PERCENT borders — overwrite
        // the top edge so the separator above the 'Gesamt' row reads as a consistent black line.
        RegionUtil.setTopBorderColor(IndexedColors.BLACK.getIndex(), range, sheet);
    }

    // POI's AWT-based width measurement consistently under-sizes bold fonts;
    // pad by ~10% so bold headers and totals are not truncated when Excel renders them.
    private void autoSizeWithBoldCorrection(Sheet sheet, int columnIndex) {
        sheet.autoSizeColumn(columnIndex);
        sheet.setColumnWidth(columnIndex, sheet.getColumnWidth(columnIndex) * 11 / 10);
    }

    static void writeToResponse(Workbook workbook) {
        FacesContext facesContext = FacesContextHelper.getCurrentFacesContext();
        HttpServletResponse response = (HttpServletResponse) facesContext.getExternalContext().getResponse();
        OutputStream out;
        try {
            out = response.getOutputStream();
            response.setContentType("application/vnd.ms-excel");
            response.setHeader("Content-Disposition", "attachment;filename=\"report.xlsx\"");
            workbook.write(out);
            out.flush();
            facesContext.responseComplete();
        } catch (IOException e) {
            log.error(e);
        }
        try {
            workbook.close();
        } catch (IOException e) {
            log.error(e);
        }
    }

    private java.awt.Color getBackgroundColor() {
        return backgroundColorToggle ? colorBackgroundLight : null;
    }

    private void toggleColor() {
        backgroundColorToggle = !backgroundColorToggle;
    }

    private CellStyle buildCellStyle(java.awt.Color color, boolean bold, boolean percent, boolean rightAlign) {
        String key = (color != null ? color.toString() : "NoColor") + (bold ? "bold" : "noBold") + (percent ? "percent" : "noPercent") + (rightAlign ? "rightAlign" : "leftAlign");
        if (!cellStyleMap.containsKey(key)) {
            CellStyle style = wb.createCellStyle();
            if (color != null) {
                style.setFillForegroundColor(new XSSFColor(color, null));
                style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            }
            if (bold) {
                style.setFont(boldFont);
            }
            if (percent) {
                style.setDataFormat(percentFormat);
            }
            if (rightAlign) {
                style.setAlignment(HorizontalAlignment.RIGHT);
            }
            style.setBorderBottom(BorderStyle.THIN);
            style.setBorderTop(BorderStyle.THIN);
            style.setBorderLeft(BorderStyle.THIN);
            style.setBorderRight(BorderStyle.THIN);
            style.setBottomBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());
            style.setLeftBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());
            style.setRightBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());
            style.setTopBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());
            cellStyleMap.put(key, style);
        }

        return cellStyleMap.get(key);
    }
}
