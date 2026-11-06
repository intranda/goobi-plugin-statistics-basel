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
    private String filter;
    @Getter
    @Setter
    private Date startDate;
    @Getter
    @Setter
    private Date endDate;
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
    private List<Group> resultList;

    @Getter
    private List<TableRow> tableRows;

    @Getter
    private List<String> tableColumns;

    @Getter
    private Map<String, String> columnHeaders;

    @Getter
    private Set<String> dates;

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

    public Map<String, Map<String, List<String>>> getCategories() {
        if (categories == null) {
            // first visit, load configuration
            loadConfiguration();
        }
        return categories;
    }

    public List<String> getPossibleTypes() {
        return new ArrayList<>(getCategories().keySet());
    }

    public String getSelectedType() {
        if (categories == null) {
            // first visit, load configuration
            loadConfiguration();
        }
        return selectedType;
    }

    public boolean isConsistencyCheckEnabled() {
        if (categories == null) {
            // first visit, load configuration
            loadConfiguration();
        }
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

    /**
     * Generate a list of headers for easier request of specific columns
     */
    public ScannedPagesStatisticsPlugin() {
    }

    @Override
    public void calculate() {
        OutputLanguage language = resolveOutputLanguage();
        consistencyResult = null;
        dates = new HashSet<>();
        resultList = new ArrayList<>();
        Map<String, Map<String, List<String>>> allCategories = getCategories();
        if (allCategories.isEmpty()) {
            Helper.setFehlerMeldung("plugin_statistics_scanned_pages_error_noCategory");
            resultList = null;
            return;
        }
        Map<String, List<String>> groups = allCategories.get(selectedType);
        if (groups == null) {
            Helper.setFehlerMeldung("plugin_statistics_scanned_pages_error_invalidType");
            resultList = null;
            return;
        }
        for (Map.Entry<String, List<String>> entry : groups.entrySet()) {
            Group group = getValuesFromDatabase(entry.getValue());
            group.setName(entry.getKey());
            resultList.add(group);
        }
        // check if data is found
        if (resultList.stream().mapToLong(group -> group.getValues().size()).sum() == 0) {
            Helper.setFehlerMeldung("plugin_statistics_scanned_pages_error_noData");
            resultList = null;
            return;
        }
        calculateStatistics();
        buildTableData(language);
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

    private void calculateStatistics() {
        // LinkedHashMap preserves the configured group order so that total intervals are
        // built in a deterministic sequence, independent of HashMap key hashing.
        Map<Group, ListIterator<Interval>> listIteratorMap = new LinkedHashMap<>();
        boolean finished = false;

        for (Group group : resultList) {
            ListIterator<Interval> intervalListIterator = group.getValues().listIterator();
            listIteratorMap.putIfAbsent(group, intervalListIterator);
        }

        int finishedCounter = 0;
        while (!finished) {
            Interval currentSmallest = getNextSmallestDate(listIteratorMap);
            List<Interval> intervals = new LinkedList<>();
            int totalPages = 0;
            List<Interval> totalIntervals = new LinkedList<>();
            int pagesForTotalInterval = 0;
            for (Group key : listIteratorMap.keySet()) {
                Interval totalInterval = new Interval("total");
                totalInterval.setDate(currentSmallest.getDate());
                ListIterator<Interval> intervalListIterator = listIteratorMap.get(key);
                boolean foundAll = false;
                Interval interval;

                List<Interval> tempIntervals = new LinkedList<>();
                while (!foundAll) {
                    if (intervalListIterator.hasNext()) {
                        // erstelle 0 Objekte, wenn nötig
                        interval = intervalListIterator.next();
                        if (interval.getDate().compareTo(currentSmallest.getDate()) > 0) {
                            intervalListIterator.previous();
                            foundAll = true;
                        } else {
                            // addiere Objekte auf
                            tempIntervals.add(interval);
                            totalPages += interval.getPages();
                            totalInterval.setPages(totalInterval.getPages() + interval.getPages());
                            totalInterval.setProcesses(totalInterval.getProcesses() + interval.getProcesses());
                        }
                    } else {
                        finishedCounter++;
                        if (finishedCounter == listIteratorMap.size()) {
                            finished = true;
                        }
                        foundAll = true;
                    }
                }
                addEmptyObjectToMissingProjects(key, tempIntervals, intervalListIterator, currentSmallest);
                totalIntervals.add(totalInterval);
                pagesForTotalInterval += totalInterval.getPages();
                key.getTotalValues().add(totalInterval);
                intervals.addAll(tempIntervals);
                if (finished) {
                    break;
                }
            }

            for (Interval totalInterval : totalIntervals) {
                totalInterval.setPercent(pagesForTotalInterval == 0 ? 0f : totalInterval.getPages() / (float) pagesForTotalInterval);
            }
            for (Interval interval : intervals) {
                interval.setPercent(totalPages == 0 ? 0f : interval.getPages() / (float) totalPages);
            }
            // store dates for a more efficient excel export
            dates.add(currentSmallest.getDate());
            finishedCounter = 0;
        }
    }

    private void addEmptyObjectToMissingProjects(Group key, List<Interval> tempIntervals, ListIterator<Interval> intervalListIterator,
            Interval currentSmallest) {
        List<String> projectNames = getCategories().get(selectedType).get(key.getName());
        boolean foundName = false;
        for (String projectName : projectNames) {
            foundName = false;
            for (Interval tempInterval : tempIntervals) {
                if (tempInterval.getProjektTitle().equalsIgnoreCase(projectName)) {
                    foundName = true;
                    tempInterval.setProjektTitle(projectName);
                    break;
                }
            }
            if (!foundName) {
                intervalListIterator.add(new Interval(projectName, currentSmallest.getDate(), 0, 0, 0));
            }
        }
    }

    private Interval getNextSmallestDate(Map<Group, ListIterator<Interval>> listIteratorMap) {
        Interval currentInterval = null;
        Interval tempInterval = null;
        for (Group key : listIteratorMap.keySet()) {
            ListIterator<Interval> intervalListIterator = listIteratorMap.get(key);
            if (intervalListIterator.hasNext()) {
                tempInterval = intervalListIterator.next();
                intervalListIterator.previous();
            } else {
                continue;
            }
            if (currentInterval == null || currentInterval.getDate().compareTo(tempInterval.getDate()) > 0) {
                currentInterval = tempInterval;
            }
        }
        return currentInterval;
    }

    private Group getValuesFromDatabase(List<String> projects) {
        Group group = new Group();
        if (projects == null || projects.isEmpty()) {
            return group;
        }

        SqlQuery query = buildPagesQuery(projects);

        @SuppressWarnings("unchecked")
        List<Object> results = ProcessManager.runSQL(query.sql(), query.paramArray());

        for (Object rowObj : results) {
            Object[] row = (Object[]) rowObj;
            String projectTitle = (String) row[0];
            String pages = (String) row[1];
            String processes = (String) row[2];
            String date = (String) row[3];

            Interval interval = new Interval(projectTitle, date, Integer.parseInt(pages), Integer.parseInt(processes), 0);
            group.getValues().add(interval);
        }

        return group;
    }

    SqlQuery buildPagesQuery(List<String> projects) {
        List<Object> params = new ArrayList<>();
        StringBuilder sql = new StringBuilder();
        sql.append("SELECT projekte.titel AS project_title, CAST(SUM(history.numericvalue) AS SIGNED) AS pages, ");
        sql.append("COUNT(DISTINCT history.processID) AS processes, DATE_FORMAT(history.date, '%Y/%m') AS month_key ");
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

    private void buildTableData(OutputLanguage language) {
        tableRows = new ArrayList<>();
        tableColumns = new ArrayList<>();
        columnHeaders = new LinkedHashMap<>();

        List<String> sortedDatesList = dates.stream().sorted().toList();

        // Build column keys and headers for each month
        for (String date : sortedDatesList) {
            String monthLabel = language.monthLabel(date);
            tableColumns.add(date + "_pages");
            columnHeaders.put(date + "_pages", monthLabel);
            tableColumns.add(date + "_pct");
            columnHeaders.put(date + "_pct", "%");
        }
        tableColumns.add("gesamt_pages");
        columnHeaders.put("gesamt_pages", language.totalLabel());
        tableColumns.add("gesamt_pct");
        columnHeaders.put("gesamt_pct", "%");



        int grandTotal = resultList.stream()
                .flatMap(g -> g.getTotalValues().stream())
                .mapToInt(Interval::getPages)
                .sum();

        // Track column totals for bottom Gesamt row
        Map<String, Integer> dateColumnTotals = new LinkedHashMap<>();
        for (String date : sortedDatesList) {
            dateColumnTotals.put(date, 0);
        }

        boolean firstGroup = true;
        for (Group group : resultList) {
            if (!firstGroup) {
                TableRow separatorRow = new TableRow();
                separatorRow.setSeparator(true);
                tableRows.add(separatorRow);
            }
            firstGroup = false;

            // Group total row (bold)
            TableRow groupRow = new TableRow();
            groupRow.setGroupLabel(group.getName());
            groupRow.setBold(true);
            int groupTotal = 0;
            for (Interval totalInterval : group.getTotalValues()) {
                groupRow.getCells().put(totalInterval.getDate() + "_pages", language.formatNumber(totalInterval.getPages()));
                groupRow.getCells().put(totalInterval.getDate() + "_pct", language.formatPercent(totalInterval.getPercent()));
                groupTotal += totalInterval.getPages();
                dateColumnTotals.merge(totalInterval.getDate(), totalInterval.getPages(), Integer::sum);
            }
            groupRow.getCells().put("gesamt_pages", language.formatNumber(groupTotal));
            groupRow.getCells().put("gesamt_pct", language.formatPercent(grandTotal > 0 ? (float) groupTotal / grandTotal : 0));
            tableRows.add(groupRow);

            // Project sub-rows
            Map<String, List<Interval>> byProject = group.getValues().stream()
                    .collect(Collectors.groupingBy(Interval::getProjektTitle, TreeMap::new, Collectors.toList()));
            for (Map.Entry<String, List<Interval>> entry : byProject.entrySet()) {
                TableRow projectRow = new TableRow();
                projectRow.setProjectLabel(entry.getKey());
                int projectTotal = 0;
                for (Interval interval : entry.getValue()) {
                    projectRow.getCells().put(interval.getDate() + "_pages", language.formatNumber(interval.getPages()));
                    projectRow.getCells().put(interval.getDate() + "_pct", language.formatPercent(interval.getPercent()));
                    projectTotal += interval.getPages();
                }
                projectRow.getCells().put("gesamt_pages", language.formatNumber(projectTotal));
                projectRow.getCells().put("gesamt_pct", language.formatPercent(grandTotal > 0 ? (float) projectTotal / grandTotal : 0));
                tableRows.add(projectRow);
            }
        }

        // Bottom Gesamt row
        TableRow bottomSeparator = new TableRow();
        bottomSeparator.setSeparator(true);
        tableRows.add(bottomSeparator);
        TableRow gesamtRow = new TableRow();
        gesamtRow.setGroupLabel(language.totalLabel());
        gesamtRow.setBold(true);
        for (String date : sortedDatesList) {
            int colTotal = dateColumnTotals.getOrDefault(date, 0);
            gesamtRow.getCells().put(date + "_pages", language.formatNumber(colTotal));
            gesamtRow.getCells().put(date + "_pct", "100%");
        }
        gesamtRow.getCells().put("gesamt_pages", language.formatNumber(grandTotal));
        gesamtRow.getCells().put("gesamt_pct", "100%");
        tableRows.add(gesamtRow);
    }

    /**
     * public method to reset the calculated statistics again
     */
    public void resetStatistics() {
        if (categories == null) {
            loadConfiguration();
        }
        fullCheck = fullCheckDefault;
        startDateDate = null;
        endDateDate = null;
        selectedType = categories.isEmpty() ? null : categories.keySet().iterator().next();
        resultList = null;
        consistencyResult = null;
        dates = null;
        tableRows = null;
        tableColumns = null;
        columnHeaders = null;
    }

    /**
     * public method to allow the export of the entire dataset as Excel file
     */
    public void generateExcelDownload() {
        ExcelCreator creator = new ExcelCreator(resultList, dates, selectedType, resolveOutputLanguage());
        creator.setConsistencyResult(consistencyResult);
        creator.execute();
    }
}
