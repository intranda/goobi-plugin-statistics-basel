package de.intranda.goobi.plugins;

public interface MasterImageCounter {

    CountResult count(int processId);

    record CountResult(Status status, int count) {
    }

    enum Status {
        COUNTED,
        SWAPPED_OUT,
        FAILED
    }
}
