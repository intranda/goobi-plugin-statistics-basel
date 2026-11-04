package de.intranda.goobi.plugins;

import java.io.IOException;
import java.nio.file.Paths;

import org.goobi.beans.Process;

import de.sub.goobi.config.ConfigurationHelper;
import de.sub.goobi.helper.StorageProvider;
import de.sub.goobi.helper.exceptions.DAOException;
import de.sub.goobi.helper.exceptions.SwapException;
import de.sub.goobi.persistence.managers.ProcessManager;
import lombok.extern.log4j.Log4j2;

/**
 * Counts the master images of a process the same way the nightly history job does. It mirrors {@code HistoryAnalyserJob#updateHistory} and
 * {@code HistoryAnalyserJob#updateHistoryForAllProcesses}.
 * <p>
 * Like the nightly job, resolving the master folder may create the process's images folder and its master folder (or the media folder without
 * useMasterDirectory), possibly through scriptCreateDirMeta. It never writes history or saves the process.
 */
@Log4j2
public class NightlyJobMasterImageCounter implements MasterImageCounter {

    @Override
    public CountResult count(int processId) {
        Process process = ProcessManager.getProcessById(processId);
        if (process == null) {
            log.warn("Process {} not found, skipping consistency check", processId);
            return new CountResult(Status.FAILED, 0);
        }
        if (process.isSwappedOutGui()) {
            return new CountResult(Status.SWAPPED_OUT, 0);
        }
        try {
            int count = StorageProvider.getInstance()
                    .getNumberOfFiles(Paths.get(process.getImagesOrigDirectory(true)), ConfigurationHelper.getInstance().getHistoryImageSuffix());
            return new CountResult(Status.COUNTED, count);
        } catch (IOException | SwapException | DAOException | RuntimeException e) {
            log.warn("Could not count master images of process {}", processId, e);
            return new CountResult(Status.FAILED, 0);
        }
    }
}
