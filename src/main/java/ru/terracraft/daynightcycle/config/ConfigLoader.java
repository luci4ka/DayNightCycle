package ru.terracraft.daynightcycle.config;

import de.exlll.configlib.ConfigLib;
import de.exlll.configlib.YamlConfigurationProperties;
import de.exlll.configlib.YamlConfigurations;
import org.bukkit.GameMode;
import org.jspecify.annotations.Nullable;
import ru.terracraft.daynightcycle.DayNightCyclePlugin;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Загрузка и сохранение YAML-конфигов через ConfigLib.
 */
public final class ConfigLoader {

    private static final String HEADER = """
            ═══════════════════════════════════════
             DayNightCycle — Configuration
            ═══════════════════════════════════════
            """;

    private static final String SLEEPLIST_HEADER = """
            ═══════════════════════════════════════
             DayNightCycle — Sleep Override
            ═══════════════════════════════════════
            """;

    private static final String PLAYERS_HEADER = """
            ═══════════════════════════════════════
             DayNightCycle — Player Data
            ═══════════════════════════════════════
            """;

    private static final YamlConfigurationProperties CONFIG_PROPERTIES =
            ConfigLib.BUKKIT_DEFAULT_PROPERTIES.toBuilder().header(HEADER).build();

    private static final YamlConfigurationProperties SLEEPLIST_PROPERTIES =
            ConfigLib.BUKKIT_DEFAULT_PROPERTIES.toBuilder().header(SLEEPLIST_HEADER).build();

    private static final YamlConfigurationProperties PLAYERS_PROPERTIES =
            ConfigLib.BUKKIT_DEFAULT_PROPERTIES.toBuilder().header(PLAYERS_HEADER).build();

    private final DayNightCyclePlugin plugin;
    private final Path configPath;
    private final Path sleepListPath;
    private final Path playersPath;

    private volatile @Nullable MainConfig config;
    private volatile @Nullable SleepListConfig sleepList;
    private volatile @Nullable PlayerDataConfig playerData;

    public ConfigLoader(DayNightCyclePlugin plugin) {
        this.plugin = plugin;
        Path dataFolder = plugin.getDataFolder().toPath();
        this.configPath = dataFolder.resolve("config.yml");
        this.sleepListPath = dataFolder.resolve("sleeplist.yml");
        this.playersPath = dataFolder.resolve("players.yml");
    }

    /**
     * Читает (или создаёт) все конфиги. Загрузка атомарная: если валидация
     * упадёт, старые значения останутся нетронутыми.
     */
    public void load() {
        MainConfig newConfig = YamlConfigurations.update(configPath, MainConfig.class, CONFIG_PROPERTIES);
        SleepListConfig newSleepList = YamlConfigurations.update(sleepListPath, SleepListConfig.class, SLEEPLIST_PROPERTIES);
        PlayerDataConfig newPlayerData = YamlConfigurations.update(playersPath, PlayerDataConfig.class, PLAYERS_PROPERTIES);

        boolean migrated = ConfigMigrator.migrate(newConfig, plugin.getLogger());
        validate(newConfig);
        if (migrated) {
            YamlConfigurations.save(configPath, MainConfig.class, newConfig, CONFIG_PROPERTIES);
        }

        this.config = newConfig;
        this.sleepList = newSleepList;
        this.playerData = newPlayerData;
    }

    /**
     * Сохраняет config.yml. Вызывается только когда плагин сам меняет конфиг
     * (например, через /dnc set), чтобы не затереть ручные правки админа.
     */
    public void saveConfig() {
        MainConfig current = config;
        if (current != null) {
            YamlConfigurations.save(configPath, MainConfig.class, current, CONFIG_PROPERTIES);
        }
    }

    /** Сохраняет sleeplist.yml (вызывается при /dnc sleeplist add|remove). */
    public void saveSleepList() {
        SleepListConfig current = sleepList;
        if (current != null) {
            YamlConfigurations.save(sleepListPath, SleepListConfig.class, current, SLEEPLIST_PROPERTIES);
        }
    }

    /** Сохраняет players.yml (личные языки игроков). */
    public void savePlayerData() {
        PlayerDataConfig current = playerData;
        if (current != null) {
            YamlConfigurations.save(playersPath, PlayerDataConfig.class, current, PLAYERS_PROPERTIES);
        }
    }

    public MainConfig getConfig() {
        MainConfig current = config;
        if (current == null) {
            throw new IllegalStateException("Config not loaded");
        }
        return current;
    }

    public SleepListConfig getSleepList() {
        SleepListConfig current = sleepList;
        if (current == null) {
            throw new IllegalStateException("SleepList not loaded");
        }
        return current;
    }

    public PlayerDataConfig getPlayerData() {
        PlayerDataConfig current = playerData;
        if (current == null) {
            throw new IllegalStateException("PlayerData not loaded");
        }
        return current;
    }

    // ═══════════════ ВАЛИДАЦИЯ ═══════════════

    private void validate(MainConfig cfg) {
        MainConfig.CycleSection cycle = cfg.cycle;
        MainConfig.SleepSection sleep = cfg.sleep;
        MainConfig.AfkSection afk = cfg.afk;

        cycle.dayMinutes = atLeast("cycle.dayMinutes", cycle.dayMinutes, 1);
        cycle.nightMinutes = atLeast("cycle.nightMinutes", cycle.nightMinutes, 1);
        afk.timeoutMinutes = atLeast("afk.timeoutMinutes", afk.timeoutMinutes, 1);
        sleep.animation.durationSeconds = Math.max(0, sleep.animation.durationSeconds);
        sleep.minPlayers = atLeast("sleep.minPlayers", sleep.minPlayers, 1);
        sleep.skipCooldownSeconds = Math.max(0, sleep.skipCooldownSeconds);

        if (Double.isNaN(sleep.percent)) {
            warn("sleep.percent", "NaN", "0.5");
            sleep.percent = 0.5;
        }
        if (sleep.percent < 0.0 || sleep.percent > 1.0) {
            double clamped = Math.clamp(sleep.percent, 0.0, 1.0);
            warn("sleep.percent", String.valueOf(sleep.percent), String.valueOf(clamped));
            sleep.percent = clamped;
        }

        if (cfg.language == null || cfg.language.isBlank()) {
            warn("language", "пусто", "ru_ru");
            cfg.language = "ru_ru";
        }

        validateWorlds(cycle);
        validateTimeEvents(cycle);
        validateAfk(afk);
        validateZone(afk.zone);
    }

    private void validateWorlds(MainConfig.CycleSection cycle) {
        if (cycle.worlds == null) {
            cycle.worlds = new ArrayList<>();
        } else {
            cycle.worlds.removeIf(name -> name == null || name.isBlank());
        }

        if (cycle.perWorld == null) {
            cycle.perWorld = new LinkedHashMap<>();
            return;
        }
        Iterator<Map.Entry<String, MainConfig.CycleSection.WorldCycle>> iterator = cycle.perWorld.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, MainConfig.CycleSection.WorldCycle> entry = iterator.next();
            if (entry.getKey() == null || entry.getKey().isBlank() || entry.getValue() == null) {
                iterator.remove();
                continue;
            }
            MainConfig.CycleSection.WorldCycle worldCycle = entry.getValue();
            worldCycle.dayMinutes = normalizeOptionalMinutes(worldCycle.dayMinutes);
            worldCycle.nightMinutes = normalizeOptionalMinutes(worldCycle.nightMinutes);
        }

        if (cycle.freezeAtTime < -1 || cycle.freezeAtTime >= 24_000) {
            warn("cycle.freezeAtTime", String.valueOf(cycle.freezeAtTime), "-1");
            cycle.freezeAtTime = -1;
        }
    }

    private int normalizeOptionalMinutes(int minutes) {
        if (minutes < 0) {
            return -1;
        }
        return Math.max(1, minutes);
    }

    private void validateTimeEvents(MainConfig.CycleSection cycle) {
        if (cycle.events == null) {
            cycle.events = new ArrayList<>();
            return;
        }
        Iterator<MainConfig.CycleSection.TimeEvent> iterator = cycle.events.iterator();
        while (iterator.hasNext()) {
            MainConfig.CycleSection.TimeEvent event = iterator.next();
            if (event == null) {
                iterator.remove();
                continue;
            }
            event.time = Math.floorMod(event.time, 24_000);
            if (event.commands == null) {
                event.commands = new ArrayList<>();
            } else {
                event.commands.removeIf(command -> command == null || command.isBlank());
            }
            if (event.commands.isEmpty()) {
                iterator.remove();
            }
        }
    }

    private void validateAfk(MainConfig.AfkSection afk) {
        if (afk.ignoredWorlds == null) {
            afk.ignoredWorlds = new ArrayList<>();
        } else {
            afk.ignoredWorlds.removeIf(name -> name == null || name.isBlank());
        }

        if (afk.ignoredGameModes == null) {
            afk.ignoredGameModes = new ArrayList<>();
        } else {
            afk.ignoredGameModes.removeIf(mode -> mode == null || parseGameMode(mode) == null);
            afk.ignoredGameModes.replaceAll(mode -> parseGameMode(mode).name());
        }

        if (afk.ignoredZones == null) {
            afk.ignoredZones = new ArrayList<>();
        } else {
            afk.ignoredZones.removeIf(box -> box == null || box.world == null || box.world.isBlank());
        }

        if (afk.external == null) {
            afk.external = new MainConfig.AfkSection.ExternalSection();
        }
        if (afk.external.placeholder == null) {
            afk.external.placeholder = "";
        }
        if (afk.display == null) {
            afk.display = new MainConfig.AfkSection.DisplaySection();
        }
        if (afk.zone == null) {
            afk.zone = new MainConfig.AfkSection.ZoneSection();
        }
    }

    private static @Nullable GameMode parseGameMode(String raw) {
        try {
            return GameMode.valueOf(raw.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private void validateZone(MainConfig.AfkSection.ZoneSection zone) {
        if (zone.world == null) {
            zone.world = "";
        }
        zone.radius = Math.max(1.0, zone.radius);
        zone.permission = zone.permission == null ? "" : zone.permission.trim();

        if (zone.reward == null) {
            zone.reward = new MainConfig.AfkSection.ZoneSection.RewardSection();
        }
        zone.reward.intervalSeconds = atLeast("afk.zone.reward.intervalSeconds", zone.reward.intervalSeconds, 1);
        if (zone.reward.commands == null) {
            zone.reward.commands = new ArrayList<>();
        } else {
            zone.reward.commands.removeIf(command -> command == null || command.isBlank());
        }
        if (zone.enabled && zone.world.isBlank()) {
            warn("afk.zone.world", "пусто", "зона отключена");
            zone.enabled = false;
        }
    }

    private int atLeast(String path, int value, int min) {
        if (value >= min) {
            return value;
        }
        warn(path, String.valueOf(value), String.valueOf(min));
        return min;
    }

    private void warn(String path, String actual, String fallback) {
        plugin.getLogger().warning(path + " = " + actual + " — исправлено на " + fallback);
    }
}
