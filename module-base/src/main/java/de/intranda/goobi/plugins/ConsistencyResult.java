package de.intranda.goobi.plugins;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class ConsistencyResult {

    private List<ConsistencyWarning> warnings;
    private int checkedCount;
    private int swappedOutCount;
    private List<ConsistencyCandidate> notChecked;

    /**
     * @return true if the check found differences, or could not check some processes (swapped out or failed)
     */
    public boolean isProblemFound() {
        return !warnings.isEmpty() || swappedOutCount > 0 || !notChecked.isEmpty();
    }
}
