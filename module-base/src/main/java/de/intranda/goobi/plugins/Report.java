package de.intranda.goobi.plugins;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * The calculated pages per month for one category.
 *
 * @param months all months with data as "yyyy/MM", ascending
 * @param groups the groups in configuration order
 * @param monthTotals the sum of all group totals per month
 * @param grandTotal the sum over all months
 */
public record Report(List<String> months, List<GroupLines> groups, Map<String, Integer> monthTotals, int grandTotal) implements Serializable {

    /** A group row or a project row: name, pages per month and total. */
    public record Line(String name, Map<String, Integer> pages, int total) implements Serializable {
        public int pages(String month) {
            return pages.getOrDefault(month, 0);
        }
    }

    /** A group with its project rows in natural order of the project names. */
    public record GroupLines(Line group, List<Line> projects) implements Serializable {
    }

    /**
     * Builds the report from the pages per group, project and month.
     *
     * @param pages group name -> project name -> month -> pages, in configuration order
     */
    static Report of(Map<String, Map<String, Map<String, Integer>>> pages) {
        TreeSet<String> months = new TreeSet<>();
        Map<String, Integer> monthTotals = new TreeMap<>();
        List<GroupLines> groups = new ArrayList<>();
        int grandTotal = 0;
        for (Map.Entry<String, Map<String, Map<String, Integer>>> group : pages.entrySet()) {
            Map<String, Integer> groupPages = new LinkedHashMap<>();
            List<Line> projects = new ArrayList<>();
            for (Map.Entry<String, Map<String, Integer>> project : new TreeMap<>(group.getValue()).entrySet()) {
                projects.add(line(project.getKey(), project.getValue()));
                project.getValue().forEach((month, count) -> groupPages.merge(month, count, Integer::sum));
            }
            groupPages.forEach((month, count) -> monthTotals.merge(month, count, Integer::sum));
            months.addAll(groupPages.keySet());
            Line groupLine = line(group.getKey(), groupPages);
            grandTotal += groupLine.total();
            groups.add(new GroupLines(groupLine, projects));
        }
        return new Report(new ArrayList<>(months), groups, monthTotals, grandTotal);
    }

    private static Line line(String name, Map<String, Integer> pages) {
        return new Line(name, new LinkedHashMap<>(pages), pages.values().stream().mapToInt(Integer::intValue).sum());
    }

    public float monthShare(int pages, String month) {
        return share(pages, monthTotals.getOrDefault(month, 0));
    }

    public float totalShare(int total) {
        return share(total, grandTotal);
    }

    private static float share(int pages, int base) {
        return pages == 0 || base == 0 ? 0f : pages / (float) base;
    }
}
