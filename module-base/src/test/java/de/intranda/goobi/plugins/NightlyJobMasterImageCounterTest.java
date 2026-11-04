package de.intranda.goobi.plugins;

import static org.junit.Assert.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;

import org.easymock.EasyMock;
import org.goobi.beans.Process;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.powermock.api.easymock.PowerMock;
import org.powermock.core.classloader.annotations.PowerMockIgnore;
import org.powermock.core.classloader.annotations.PrepareForTest;
import org.powermock.modules.junit4.PowerMockRunner;

import de.intranda.goobi.plugins.MasterImageCounter.CountResult;
import de.intranda.goobi.plugins.MasterImageCounter.Status;
import de.sub.goobi.config.ConfigurationHelper;
import de.sub.goobi.helper.StorageProvider;
import de.sub.goobi.helper.StorageProviderInterface;
import de.sub.goobi.persistence.managers.ProcessManager;

@RunWith(PowerMockRunner.class)
@PrepareForTest({ ProcessManager.class, StorageProvider.class, ConfigurationHelper.class })
@PowerMockIgnore({ "javax.management.*", "javax.net.ssl.*", "jdk.internal.reflect.*", "java.text.*" })
public class NightlyJobMasterImageCounterTest {

    private static final int PROCESS_ID = 42;

    private Process process;
    private StorageProviderInterface storage;
    private ConfigurationHelper configurationHelper;

    @BeforeClass
    public static void setUpClass() throws Exception {
        String resourcesFolder = "src/test/resources/"; // for junit tests in eclipse
        if (!Files.exists(Paths.get(resourcesFolder))) {
            resourcesFolder = "target/test-classes/"; // to run mvn test from cli or in jenkins
        }
        System.setProperty("log4j.configurationFile", resourcesFolder + "log4j2.xml");
    }

    @Before
    public void setUp() {
        // strict mock: any unexpected call fails the test
        process = EasyMock.createStrictMock(Process.class);
        storage = EasyMock.createMock(StorageProviderInterface.class);
        configurationHelper = EasyMock.createMock(ConfigurationHelper.class);

        PowerMock.mockStatic(ProcessManager.class);
        PowerMock.mockStatic(StorageProvider.class);
        PowerMock.mockStatic(ConfigurationHelper.class);
        EasyMock.expect(StorageProvider.getInstance()).andReturn(storage).anyTimes();
        EasyMock.expect(ConfigurationHelper.getInstance()).andReturn(configurationHelper).anyTimes();
    }

    private void replayAll() {
        PowerMock.replay(ProcessManager.class, StorageProvider.class, ConfigurationHelper.class);
        EasyMock.replay(process, storage, configurationHelper);
    }

    @Test
    public void counter_swappedOut_neverResolvesFolder() {
        EasyMock.expect(ProcessManager.getProcessById(PROCESS_ID)).andReturn(process);
        EasyMock.expect(process.isSwappedOutGui()).andReturn(true);
        replayAll();

        CountResult result = new NightlyJobMasterImageCounter().count(PROCESS_ID);

        assertEquals(Status.SWAPPED_OUT, result.status());
        EasyMock.verify(process);
    }

    @Test
    public void counter_processNull_failed() {
        EasyMock.expect(ProcessManager.getProcessById(PROCESS_ID)).andReturn(null);
        replayAll();

        assertEquals(Status.FAILED, new NightlyJobMasterImageCounter().count(PROCESS_ID).status());
    }

    @Test
    public void counter_ioException_failed() throws Exception {
        EasyMock.expect(ProcessManager.getProcessById(PROCESS_ID)).andReturn(process);
        EasyMock.expect(process.isSwappedOutGui()).andReturn(false);
        EasyMock.expect(process.getImagesOrigDirectory(true)).andThrow(new IOException("boom"));
        replayAll();

        assertEquals(Status.FAILED, new NightlyJobMasterImageCounter().count(PROCESS_ID).status());
        EasyMock.verify(process);
    }

    @Test
    public void counter_runtimeException_failed() throws Exception {
        EasyMock.expect(ProcessManager.getProcessById(PROCESS_ID)).andReturn(process);
        EasyMock.expect(process.isSwappedOutGui()).andReturn(false);
        EasyMock.expect(process.getImagesOrigDirectory(true)).andThrow(new IllegalStateException("boom"));
        replayAll();

        assertEquals(Status.FAILED, new NightlyJobMasterImageCounter().count(PROCESS_ID).status());
        EasyMock.verify(process);
    }

    @Test
    public void counter_countsWithHistorySuffixes() throws Exception {
        String[] suffixes = { ".tif" };
        EasyMock.expect(ProcessManager.getProcessById(PROCESS_ID)).andReturn(process);
        EasyMock.expect(process.isSwappedOutGui()).andReturn(false);
        EasyMock.expect(process.getImagesOrigDirectory(true)).andReturn("/x/orig/");
        EasyMock.expect(configurationHelper.getHistoryImageSuffix()).andReturn(suffixes).anyTimes();
        EasyMock.expect(storage.getNumberOfFiles(Paths.get("/x/orig/"), ".tif")).andReturn(42);
        replayAll();

        CountResult result = new NightlyJobMasterImageCounter().count(PROCESS_ID);

        assertEquals(Status.COUNTED, result.status());
        assertEquals(42, result.count());
        EasyMock.verify(process, storage);
    }
}
