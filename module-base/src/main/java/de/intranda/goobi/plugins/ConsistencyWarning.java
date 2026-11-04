package de.intranda.goobi.plugins;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class ConsistencyWarning {

    private int processId;
    private String processTitle;
    private String projectTitle;
    private int historyTotal;
    private int realCount;

    public int getDifference() {
        return realCount - historyTotal;
    }
}
