package ru.terracraft.daynightcycle.config;

import org.junit.jupiter.api.Test;

import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigMigratorTest {

    private static final Logger LOGGER = Logger.getLogger("ConfigMigratorTest");

    @Test
    void currentVersionIsNotTouched() {
        MainConfig config = new MainConfig();
        int versionBefore = config.configVersion;

        assertFalse(ConfigMigrator.migrate(config, LOGGER));
        assertEquals(versionBefore, config.configVersion);
        assertEquals(ConfigMigrator.CURRENT_VERSION, config.configVersion);
    }

    @Test
    void oldVersionIsUpgradedAndSaved() {
        MainConfig config = new MainConfig();
        config.configVersion = 102;
        config.sleep.minPlayers = 0;
        config.sleep.skipCooldownSeconds = -5;
        config.cycle.freezeAtTime = 30_000;

        assertTrue(ConfigMigrator.migrate(config, LOGGER));
        assertEquals(ConfigMigrator.CURRENT_VERSION, config.configVersion);
        assertEquals(1, config.sleep.minPlayers);
        assertEquals(0, config.sleep.skipCooldownSeconds);
        assertEquals(-1, config.cycle.freezeAtTime);
    }

    @Test
    void validFreezeTimeIsKept() {
        MainConfig config = new MainConfig();
        config.configVersion = 101;
        config.cycle.freezeAtTime = 6_000;

        assertTrue(ConfigMigrator.migrate(config, LOGGER));
        assertEquals(6_000, config.cycle.freezeAtTime);
    }
}
