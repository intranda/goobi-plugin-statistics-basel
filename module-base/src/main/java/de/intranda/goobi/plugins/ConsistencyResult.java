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
}
