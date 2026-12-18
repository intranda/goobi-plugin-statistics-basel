package de.intranda.goobi.plugins;

import de.sub.goobi.config.ConfigPlugins;
import de.sub.goobi.config.SafeXPathExpressionEngine;
import de.sub.goobi.helper.Helper;
import de.sub.goobi.persistence.managers.ProcessManager;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.log4j.Log4j2;
import net.xeoh.plugins.base.annotations.PluginImplementation;
import org.apache.commons.configuration.HierarchicalConfiguration;
import org.apache.commons.configuration.XMLConfiguration;
import org.apache.poi.ss.usermodel.Workbook;
import org.goobi.production.enums.PluginType;
import org.goobi.production.plugin.interfaces.IStatisticPlugin;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;

@Log4j2
@PluginImplementation
public class ScannedPagesStatisticsPlugin implements IStatisticPlugin {

    private static final long serialVersionUID = -4521526253463061214L;
    @Getter
    private String title = "intranda_statistics_scanned_pages";
    @Getter
    private PluginType type = PluginType.Statistics;

    @Getter
    @Setter
    private Date startDateDate;
    @Getter
    @Setter
    private Date endDateDate;

    /** category name -> group name -> projects, in configuration order; null until the configuration is loaded */
    private Map<String, Map<String, List<String>>> categories;

    @Setter
    private String selectedType;

    @Getter
    private Report report;

    @Getter
    private List<TableRow> tableRows;

    @Getter
    private List<String> tableColumns;

    @Getter
    private Map<String, String> columnHeaders;

    private boolean consistencyCheckEnabled;
    private boolean fullCheckDefault;

    @Getter
    @Setter
    private boolean fullCheck;

    @Getter
    private ConsistencyResult consistencyResult;

    private transient MasterImageCounter masterImageCounter = new NightlyJobMasterImageCounter();

    private transient Supplier<OutputLanguage> outputLanguageSource;

    void setOutputLanguageSource(Supplier<OutputLanguage> outputLanguageSource) {
        this.outputLanguageSource = outputLanguageSource;
    }

    private OutputLanguage resolveOutputLanguage() {
        return outputLanguageSource != null ? outputLanguageSource.get() : OutputLanguage.current();
    }

    void setMasterImageCounter(MasterImageCounter masterImageCounter) {
        this.masterImageCounter = masterImageCounter;
    }

    // first visit: load the configuration
    private void ensureConfiguration() {
        if (categories == null) {
            loadConfiguration();
        }
    }

    // required by IStatisticPlugin, the plugin has its own date range and ignores the generic filter
    @Override
    public void setFilter(String filter) {
        // not used
    }

    @Override
    public void setStartDate(Date startDate) {
        // not used
    }

    @Override
    public void setEndDate(Date endDate) {
        // not used
    }

    public Map<String, Map<String, List<String>>> getCategories() {
        ensureConfiguration();
        return categories;
    }

    public List<String> getPossibleTypes() {
        return new ArrayList<>(getCategories().keySet());
    }

    public String getSelectedType() {
        ensureConfiguration();
        return selectedType;
    }

    public boolean isConsistencyCheckEnabled() {
        ensureConfiguration();
        return consistencyCheckEnabled;
    }

    private void loadConfiguration() {
        XMLConfiguration config = ConfigPlugins.getPluginConfig(title);
        config.setExpressionEngine(new SafeXPathExpressionEngine());

        consistencyCheckEnabled = config.getBoolean("consistencyCheck/@enabled", false);
        fullCheckDefault = config.getBoolean("consistencyCheck/@fullCheckDefault", false);
        fullCheck = fullCheckDefault;

        Map<String, Map<String, List<String>>> loaded = new LinkedHashMap<>();
        for (HierarchicalConfiguration category : config.configurationsAt("category")) {
            String categoryName = category.getString("@name");
            if (categoryName == null || categoryName.isBlank()) {
                log.warn("Skipping a category without a name in the configuration of {}", title);
                continue;
            }
            Map<String, List<String>> groups = loaded.computeIfAbsent(categoryName, k -> new LinkedHashMap<>());
            for (HierarchicalConfiguration group : category.configurationsAt("group")) {
                String groupName = group.getString("@name");
                List<String> projects = groups.computeIfAbsent(groupName, k -> new ArrayList<>());
                for (String project : group.getStringArray("project")) {
                    if (!projects.contains(project)) {
                        projects.add(project);
                    }
                }
            }
        }
        categories = loaded;

        if (selectedType == null && !categories.isEmpty()) {
            selectedType = categories.keySet().iterator().next();
        }
    }

    @Override
    public String getGui() {
        return "/uii/plugin_statistics_scanned_pages.xhtml";
    }

    public ScannedPagesStatisticsPlugin() {
    }

    @Override
    public void calculate() {
        report = null;
        consistencyResult = null;
        Map<String, Map<String, List<String>>> allCategories = getCategories();
        if (allCategories.isEmpty()) {
            Helper.setFehlerMeldung("plugin_statistics_scanned_pages_error_noCategory");
            return;
        }
        Map<String, List<String>> groups = allCategories.get(selectedType);
        if (groups == null) {
            Helper.setFehlerMeldung("plugin_statistics_scanned_pages_error_invalidType");
            return;
        }
        Map<String, Map<String, Map<String, Integer>>> pages = new LinkedHashMap<>();
        boolean anyData = false;
        for (Map.Entry<String, List<String>> group : groups.entrySet()) {
            Map<String, Map<String, Integer>> projectPages = new TreeMap<>();
            group.getValue().forEach(project -> projectPages.put(project, new HashMap<>()));
            pages.put(group.getKey(), projectPages);
            if (group.getValue().isEmpty()) {
                continue;
            }
            SqlQuery query = buildPagesQuery(group.getValue());
            @SuppressWarnings("unchecked")
            List<Object> rows = ProcessManager.runSQL(query.sql(), query.paramArray());
            for (Object rowObject : rows) {
                Object[] row = (Object[]) rowObject;
                String name = group.getValue().stream().filter(p -> p.equalsIgnoreCase((String) row[0])).findFirst().orElse((String) row[0]);
                projectPages.computeIfAbsent(name, k -> new HashMap<>()).merge((String) row[2], Integer.parseInt((String) row[1]), Integer::sum);
                anyData = true;
            }
        }
        if (!anyData) {
            Helper.setFehlerMeldung("plugin_statistics_scanned_pages_error_noData");
            return;
        }
        report = Report.of(pages);
        buildTableData();
        if (isConsistencyCheckEnabled()) {
            runConsistencyCheck();
        }
    }

    private void runConsistencyCheck() {
        Map<String, List<String>> groups = getCategories().get(selectedType);
        List<String> projects = groups.values().stream().flatMap(List::stream).distinct().toList();
        if (projects.isEmpty()) {
            return;
        }
        SqlQuery query = buildCandidatesQuery(projects);
        @SuppressWarnings("unchecked")
        List<Object> rows = ProcessManager.runSQL(query.sql(), query.paramArray());
        List<ConsistencyCandidate> candidates = new ArrayList<>();
        for (Object row : rows) {
            candidates.add(ConsistencyCandidate.fromRow((Object[]) row));
        }
        if (masterImageCounter == null) {
            masterImageCounter = new NightlyJobMasterImageCounter();
        }
        consistencyResult = new ConsistencyChecker(masterImageCounter).check(candidates, fullCheck);
    }

    SqlQuery buildPagesQuery(List<String> projects) {
        List<Object> params = new ArrayList<>();
        StringBuilder sql = new StringBuilder();
        sql.append("SELECT projekte.titel AS project_title, CAST(SUM(history.numericvalue) AS SIGNED) AS pages, ");
        sql.append("DATE_FORMAT(history.date, '%Y/%m') AS month_key ");
        sql.append("FROM history JOIN prozesse ON history.processID = prozesse.ProzesseID ");
        sql.append("JOIN projekte ON prozesse.ProjekteID = projekte.ProjekteID ");
        sql.append("WHERE history.type = 3 AND history.date IS NOT NULL ");
        if (startDateDate != null) {
            sql.append("AND history.date >= ? ");
            params.add(toLocalDate(startDateDate, 0));
        }
        if (endDateDate != null) {
            sql.append("AND history.date < ? ");
            params.add(toLocalDate(endDateDate, 1));
        }
        sql.append("AND projekte.titel IN (")
                .append(projects.stream().map(p -> "?").collect(Collectors.joining(", ")))
                .append(") ");
        params.addAll(projects);
        sql.append("GROUP BY projekte.titel, month_key ORDER BY month_key");
        return new SqlQuery(sql.toString(), params);
    }

    /**
     * Candidates for the consistency check: processes of the given projects with at least one page history event in the selected range, together
     * with their all-time history total.
     */
    SqlQuery buildCandidatesQuery(Collection<String> projects) {
        List<String> distinctProjects = new ArrayList<>(new LinkedHashSet<>(projects));
        List<Object> params = new ArrayList<>(distinctProjects);
        StringBuilder sql = new StringBuilder();
        sql.append("SELECT prozesse.ProzesseID, prozesse.Titel, projekte.titel, prozesse.sortHelperImages, ");
        sql.append("CAST(SUM(history.numericvalue) AS SIGNED) ");
        sql.append("FROM prozesse JOIN projekte ON prozesse.ProjekteID = projekte.ProjekteID ");
        sql.append("JOIN history ON history.processID = prozesse.ProzesseID AND history.type = 3 ");
        sql.append("WHERE projekte.titel IN (")
                .append(distinctProjects.stream().map(p -> "?").collect(Collectors.joining(", ")))
                .append(") ");
        sql.append("GROUP BY prozesse.ProzesseID, prozesse.Titel, projekte.titel, prozesse.sortHelperImages ");
        List<String> conditions = new ArrayList<>();
        if (startDateDate != null) {
            conditions.add("history.date >= ?");
            params.add(toLocalDate(startDateDate, 0));
        }
        if (endDateDate != null) {
            conditions.add("history.date < ?");
            params.add(toLocalDate(endDateDate, 1));
        }
        if (conditions.isEmpty()) {
            conditions.add("history.date IS NOT NULL");
        }
        sql.append("HAVING SUM(CASE WHEN ").append(String.join(" AND ", conditions)).append(" THEN 1 ELSE 0 END) > 0 ");
        sql.append("ORDER BY prozesse.ProzesseID");
        return new SqlQuery(sql.toString(), params);
    }

    static LocalDate toLocalDate(Date date, int plusDays) {
        return Instant.ofEpochMilli(date.getTime()).atZone(ZoneId.systemDefault()).toLocalDate().plusDays(plusDays);
    }

    @Override
    public boolean getPermissions() {
        return true;
    }

    @Override
    public String getData() {
        return null;
    }

    private void buildTableData() {
        OutputLanguage language = resolveOutputLanguage();
        tableRows = new ArrayList<>();
        tableColumns = new ArrayList<>();
        columnHeaders = new LinkedHashMap<>();

        for (String month : report.months()) {
            tableColumns.add(month + "_pages");
            columnHeaders.put(month + "_pages", language.monthLabel(month));
            tableColumns.add(month + "_pct");
            columnHeaders.put(month + "_pct", "%");
        }
        tableColumns.add("gesamt_pages");
        columnHeaders.put("gesamt_pages", language.totalLabel());
        tableColumns.add("gesamt_pct");
        columnHeaders.put("gesamt_pct", "%");

        for (Report.GroupLines lines : report.groups()) {
            if (!tableRows.isEmpty()) {
                tableRows.add(separator());
            }
            TableRow groupRow = new TableRow();
            groupRow.setGroupLabel(lines.group().name());
            groupRow.setBold(true);
            fillCells(groupRow, lines.group(), language);
            tableRows.add(groupRow);
            for (Report.Line project : lines.projects()) {
                TableRow projectRow = new TableRow();
                projectRow.setProjectLabel(project.name());
                fillCells(projectRow, project, language);
                tableRows.add(projectRow);
            }
        }

        tableRows.add(separator());
        TableRow totalRow = new TableRow();
        totalRow.setGroupLabel(language.totalLabel());
        totalRow.setBold(true);
        for (String month : report.months()) {
            totalRow.getCells().put(month + "_pages", language.formatNumber(report.monthTotals().get(month)));
            totalRow.getCells().put(month + "_pct", "100%");
        }
        totalRow.getCells().put("gesamt_pages", language.formatNumber(report.grandTotal()));
        totalRow.getCells().put("gesamt_pct", "100%");
        tableRows.add(totalRow);
    }

    private static TableRow separator() {
        TableRow row = new TableRow();
        row.setSeparator(true);
        return row;
    }

    private void fillCells(TableRow row, Report.Line line, OutputLanguage language) {
        for (String month : report.months()) {
            row.getCells().put(month + "_pages", language.formatNumber(line.pages(month)));
            row.getCells().put(month + "_pct", language.formatPercent(report.monthShare(line.pages(month), month)));
        }
        row.getCells().put("gesamt_pages", language.formatNumber(line.total()));
        row.getCells().put("gesamt_pct", language.formatPercent(report.totalShare(line.total())));
    }

    /**
     * public method to reset the calculated statistics again
     */
    public void resetStatistics() {
        ensureConfiguration();
        fullCheck = fullCheckDefault;
        startDateDate = null;
        endDateDate = null;
        selectedType = categories.isEmpty() ? null : categories.keySet().iterator().next();
        report = null;
        consistencyResult = null;
        tableRows = null;
        tableColumns = null;
        columnHeaders = null;
    }

    /**
     * public method to allow the export of the entire dataset as Excel file
     */
    public void generateExcelDownload() {
        ExcelCreator.writeToResponse(buildExcel());
    }

    Workbook buildExcel() {
        ExcelCreator creator = new ExcelCreator(report, selectedType, resolveOutputLanguage());
        creator.setConsistencyResult(consistencyResult);
        return creator.buildWorkbook();
    }
}
