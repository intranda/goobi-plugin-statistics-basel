package de.intranda.goobi.plugins;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Paths;

import org.easymock.EasyMock;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.powermock.api.easymock.PowerMock;
import org.powermock.core.classloader.annotations.PowerMockIgnore;
import org.powermock.core.classloader.annotations.PrepareForTest;
import org.powermock.modules.junit4.PowerMockRunner;

import de.sub.goobi.config.ConfigurationHelper;

@RunWith(PowerMockRunner.class)
@PrepareForTest({ ConfigurationHelper.class })
@PowerMockIgnore({ "javax.management.*", "javax.net.ssl.*", "jdk.internal.reflect.*", "java.text.*" })
public class ConsistencyConfigTest {

    private static String resourcesFolder;

    private String configFolder;

    @BeforeClass
    public static void setUpClass() throws Exception {
        resourcesFolder = "src/test/resources/"; // for junit tests in eclipse

        if (!Files.exists(Paths.get(resourcesFolder))) {
            resourcesFolder = "target/test-classes/"; // to run mvn test from cli or in jenkins
        }

        System.setProperty("log4j.configurationFile", resourcesFolder + "log4j2.xml");
    }

    @Before
    public void setUp() throws Exception {
        configFolder = resourcesFolder;

        PowerMock.mockStatic(ConfigurationHelper.class);
        ConfigurationHelper configurationHelper = EasyMock.createMock(ConfigurationHelper.class);
        EasyMock.expect(ConfigurationHelper.getInstance()).andReturn(configurationHelper).anyTimes();
        EasyMock.expect(configurationHelper.getConfigurationFolder()).andAnswer(() -> configFolder).anyTimes();
        EasyMock.replay(configurationHelper);
        PowerMock.replay(ConfigurationHelper.class);
    }

    @Test
    public void config_readsEnabledAndFullCheckDefault() {
        configFolder = resourcesFolder + "check/";
        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();

        assertTrue(plugin.isConsistencyCheckEnabled());
        assertTrue(plugin.isFullCheck());
    }

    @Test
    public void config_missingElement_bothFalse() {
        configFolder = resourcesFolder + "nocheck/";
        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();

        assertFalse(plugin.isConsistencyCheckEnabled());
        assertFalse(plugin.isFullCheck());
    }

    @Test
    public void reset_restoresFullCheckDefault() {
        configFolder = resourcesFolder + "check/";
        ScannedPagesStatisticsPlugin plugin = new ScannedPagesStatisticsPlugin();

        plugin.isConsistencyCheckEnabled();
        plugin.setFullCheck(false);
        plugin.resetStatistics();

        assertTrue(plugin.isFullCheck());
    }
}
