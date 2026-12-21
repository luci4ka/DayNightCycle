package ru.terracraft.daynightcycle.config;

import java.util.ArrayList;
import java.util.logging.Logger;

/**
 * Миграция конфига между версиями.
 * <p>
 * ConfigLib сам добавляет новые ключи со значениями по умолчанию, поэтому
 * миграции нужны только там, где старые значения надо переименовать,
 * пересчитать или где изменился смысл полей.
 */
public final class ConfigMigrator {

    /** Актуальная версия конфига. */
    public static final int CURRENT_VERSION = 103;

    /** Версия, в которой появились per-world цикл, события, AFK-зона и т.д. */
    private static final int MULTI_WORLD_AND_ZONE_VERSION = 103;

    private ConfigMigrator() {
    }

    /**
     * Приводит конфиг к актуальной версии.
     *
     * @return true, если конфиг был изменён и его нужно сохранить
     */
    public static boolean migrate(MainConfig config, Logger logger) {
        int from = config.configVersion;
        if (from == CURRENT_VERSION) {
            return false;
        }

        boolean changed = false;
        if (from < MULTI_WORLD_AND_ZONE_VERSION) {
            // 101/102 → 103: значения по умолчанию для новых секций уже подставлены ConfigLib,
            // нужно только поправить явные «пустые» значения, если они были заданы вручную.
            if (config.sleep.minPlayers < 1) {
                config.sleep.minPlayers = 1;
            }
            if (config.sleep.blockedWorlds == null) {
                config.sleep.blockedWorlds = new ArrayList<>();
            }
            if (config.sleep.skipCooldownSeconds < 0) {
                config.sleep.skipCooldownSeconds = 0;
            }
            if (config.cycle.freezeAtTime < -1 || config.cycle.freezeAtTime >= 24000) {
                config.cycle.freezeAtTime = -1;
            }
            logger.info("Конфигурация обновлена: версия " + from + " → " + CURRENT_VERSION);
            changed = true;
        }

        config.configVersion = CURRENT_VERSION;
        return changed;
    }
}
