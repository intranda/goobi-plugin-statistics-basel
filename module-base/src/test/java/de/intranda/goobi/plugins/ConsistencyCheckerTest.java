package de.intranda.goobi.plugins;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

import de.intranda.goobi.plugins.MasterImageCounter.CountResult;
import de.intranda.goobi.plugins.MasterImageCounter.Status;

public class ConsistencyCheckerTest {

    private Map<Integer, CountResult> results;
    private List<Integer> asked;
    private ConsistencyChecker checker;

    @Before
    public void setUp() {
        results = new HashMap<>();
        asked = new ArrayList<>();
        checker = new ConsistencyChecker(processId -> {
            asked.add(processId);
            return results.get(processId);
        });
    }

    private static ConsistencyCandidate candidate(int id, int sortHelperImages, int historyTotal) {
        return new ConsistencyCandidate(id, "T" + id, "P", sortHelperImages, historyTotal);
    }

    private static CountResult counted(int count) {
        return new CountResult(Status.COUNTED, count);
    }

    @Test
    public void defaultMode_countsOnlyWhereSortHelperDiffers() {
        ConsistencyCandidate c1 = candidate(1, 10, 10);
        ConsistencyCandidate c2 = candidate(2, 9, 10);
        results.put(1, counted(10));
        results.put(2, counted(10));

        ConsistencyResult result = checker.check(List.of(c1, c2), false);

        assertEquals(List.of(2), asked);
        assertEquals(1, result.getCheckedCount());
    }

    @Test
    public void fullMode_countsEveryCandidate() {
        ConsistencyCandidate c1 = candidate(1, 10, 10);
        ConsistencyCandidate c2 = candidate(2, 9, 10);
        results.put(1, counted(10));
        results.put(2, counted(10));

        ConsistencyResult result = checker.check(List.of(c1, c2), true);

        assertEquals(List.of(1, 2), asked);
        assertEquals(2, result.getCheckedCount());
    }

    @Test
    public void warningOnlyWhenRealDiffersFromHistory() {
        ConsistencyCandidate c2 = candidate(2, 9, 10);

        results.put(2, counted(10));
        ConsistencyResult same = checker.check(List.of(c2), false);
        assertTrue(same.getWarnings().isEmpty());

        results.put(2, counted(12));
        ConsistencyResult differs = checker.check(List.of(c2), false);
        assertEquals(1, differs.getWarnings().size());
        ConsistencyWarning warning = differs.getWarnings().get(0);
        assertEquals(2, warning.getProcessId());
        assertEquals("T2", warning.getProcessTitle());
        assertEquals("P", warning.getProjectTitle());
        assertEquals(10, warning.getHistoryTotal());
        assertEquals(12, warning.getRealCount());
        assertEquals(2, warning.getDifference());
    }

    @Test
    public void swappedOut_isCountedNotWarned() {
        ConsistencyCandidate c2 = candidate(2, 9, 10);
        results.put(2, new CountResult(Status.SWAPPED_OUT, 0));

        ConsistencyResult result = checker.check(List.of(c2), false);

        assertEquals(1, result.getSwappedOutCount());
        assertTrue(result.getWarnings().isEmpty());
        assertEquals(0, result.getCheckedCount());
    }

    @Test
    public void failed_isListedAsNotChecked() {
        ConsistencyCandidate c2 = candidate(2, 9, 10);
        results.put(2, new CountResult(Status.FAILED, 0));

        ConsistencyResult result = checker.check(List.of(c2), false);

        assertEquals(List.of(c2), result.getNotChecked());
        assertTrue(result.getWarnings().isEmpty());
        assertEquals(0, result.getCheckedCount());
        assertEquals(0, result.getSwappedOutCount());
    }

    @Test
    public void warningsSortedByProcessId() {
        results.put(30, counted(1));
        results.put(10, counted(2));
        results.put(20, counted(3));

        ConsistencyResult result = checker.check(List.of(candidate(30, 0, 5), candidate(10, 0, 5), candidate(20, 0, 5)), false);

        List<Integer> ids = new ArrayList<>();
        for (ConsistencyWarning w : result.getWarnings()) {
            ids.add(w.getProcessId());
        }
        assertEquals(List.of(10, 20, 30), ids);
    }

    @Test
    public void fromRow_nullNumbersAreZero() {
        ConsistencyCandidate candidate = ConsistencyCandidate.fromRow(new Object[] { "5", "T", "P", null, null });

        assertEquals(5, candidate.getProcessId());
        assertEquals("T", candidate.getProcessTitle());
        assertEquals("P", candidate.getProjectTitle());
        assertEquals(0, candidate.getSortHelperImages());
        assertEquals(0, candidate.getHistoryTotal());
    }
}
