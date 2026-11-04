package de.intranda.goobi.plugins;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class ConsistencyCandidate {

    private int processId;
    private String processTitle;
    private String projectTitle;
    private int sortHelperImages;
    private int historyTotal;

    /**
     * Create a candidate from a database row with the columns id, title, project, sortHelperImages, historyTotal (all as strings).
     */
    public static ConsistencyCandidate fromRow(Object[] row) {
        return new ConsistencyCandidate(toInt(row[0]), (String) row[1], (String) row[2], toInt(row[3]), toInt(row[4]));
    }

    private static int toInt(Object value) {
        if (value == null) {
            return 0;
        }
        return Integer.parseInt(value.toString().trim());
    }
}
