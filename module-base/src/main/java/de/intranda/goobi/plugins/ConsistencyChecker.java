package de.intranda.goobi.plugins;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import de.intranda.goobi.plugins.MasterImageCounter.CountResult;
import de.intranda.goobi.plugins.MasterImageCounter.Status;

public class ConsistencyChecker {

    private final MasterImageCounter counter;

    public ConsistencyChecker(MasterImageCounter counter) {
        this.counter = counter;
    }

    /**
     * Compare the history totals with the real master image counts. In the default mode only candidates whose sort helper image count differs from
     * the history total are counted, in full mode every candidate is.
     */
    public ConsistencyResult check(List<ConsistencyCandidate> candidates, boolean fullCheck) {
        List<ConsistencyWarning> warnings = new ArrayList<>();
        List<ConsistencyCandidate> notChecked = new ArrayList<>();
        int checkedCount = 0;
        int swappedOutCount = 0;

        for (ConsistencyCandidate candidate : candidates) {
            if (!fullCheck && candidate.getSortHelperImages() == candidate.getHistoryTotal()) {
                continue;
            }
            CountResult result = counter.count(candidate.getProcessId());
            if (result.status() == Status.COUNTED) {
                checkedCount++;
                if (result.count() != candidate.getHistoryTotal()) {
                    warnings.add(new ConsistencyWarning(candidate.getProcessId(), candidate.getProcessTitle(), candidate.getProjectTitle(),
                            candidate.getHistoryTotal(), result.count()));
                }
            } else if (result.status() == Status.SWAPPED_OUT) {
                swappedOutCount++;
            } else {
                notChecked.add(candidate);
            }
        }

        warnings.sort(Comparator.comparingInt(ConsistencyWarning::getProcessId));
        return new ConsistencyResult(warnings, checkedCount, swappedOutCount, notChecked);
    }
}
