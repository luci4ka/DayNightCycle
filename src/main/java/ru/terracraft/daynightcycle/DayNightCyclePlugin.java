package ru.terracraft.daynightcycle;

import org.bstats.bukkit.Metrics;
import org.bstats.charts.SimplePie;
import org.bukkit.GameRules;
import org.bukkit.World;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;
import ru.terracraft.daynightcycle.afk.AfkListener;
import ru.terracraft.daynightcycle.afk.AfkManager;
import ru.terracraft.daynightcycle.api.DncApi;
import ru.terracraft.daynightcycle.command.CommandRegistrar;
import ru.terracraft.daynightcycle.config.ConfigLoader;
import ru.terracraft.daynightcycle.config.MainConfig;
import ru.terracraft.daynightcycle.config.SleepListConfig;
import ru.terracraft.daynightcycle.config.StateStorage;
import ru.terracraft.daynightcycle.cycle.TimeController;
import ru.terracraft.daynightcycle.lang.LanguageManager;
import ru.terracraft.daynightcycle.lang.LocaleListener;
import ru.terracraft.daynightcycle.listener.WorldListener;
import ru.terracraft.daynightcycle.platform.Permissions;
import ru.terracraft.daynightcycle.platform.Tasks;
import ru.terracraft.daynightcycle.placeholder.DncExpansion;
import ru.terracraft.daynightcycle.sleep.SleepListener;
import ru.terracraft.daynightcycle.sleep.SleepManager;
import ru.terracraft.daynightcycle.update.DncUpdateChecker;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public final class DayNightCyclePlugin extends JavaPlugin {

    private static final int BSTATS_PLUGIN_ID = 34699;
    /** PLAYERS_SLEEPING_PERCENTAGE = 101 — ванильный пропуск ночи отключён. */
    private static final int NO_SLEEP_PERCENT = 101;

    private ConfigLoader configLoader;
    private LanguageManager languageManager;
    private TimeController timeController;
    private AfkManager afkManager;
    private SleepManager sleepManager;
    private DncUpdateChecker updateChecker;
    private StateStorage stateStorage;
    private DncApi api;
    private @Nullable DncExpansion placeholderExpansion;
    private @Nullable Metrics metrics;

    private boolean loaded;

    @Override
    public void onEnable() {
        if (!getDataFolder().exists() && !getDataFolder().mkdirs()) {
            getLogger().severe("Не удалось создать папку плагина!");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        this.stateStorage = new StateStorage(this);
        stateStorage.load();

        registerPermissions();

        this.configLoader = new ConfigLoader(this);
        try {
            configLoader.load();
            loaded = true;
        } catch (Exception e) {
            getLogger().severe("Не удалось загрузить конфиг: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        this.languageManager = new LanguageManager(this, getMainConfig().language);
        this.timeController = new TimeController(this);
        this.afkManager = new AfkManager(this);
        this.sleepManager = new SleepManager(this);
        this.api = new DncApi(this);

        var pluginManager = getServer().getPluginManager();
        pluginManager.registerEvents(new AfkListener(this), this);
        pluginManager.registerEvents(new SleepListener(this), this);
        pluginManager.registerEvents(new LocaleListener(this), this);
        pluginManager.registerEvents(new WorldListener(this), this);

        getServer().getWorlds().forEach(world -> syncWorld(world, false));
        cleanupStaleState();
        stateStorage.saveIfDirty();

        new CommandRegistrar(this).registerLifecycle();
        registerPlaceholderApi(pluginManager);

        this.updateChecker = new DncUpdateChecker(this);
        if (getMainConfig().updateCheck) {
            updateChecker.check();
        }

        timeController.start();
        afkManager.start();
        initMetrics();

        MainConfig cfg = getMainConfig();
        getLogger().info("DayNightCycle включён (" + (isFolia() ? "Folia" : "Paper") + "). День: "
                + cfg.cycle.dayMinutes + " мин, ночь: " + cfg.cycle.nightMinutes + " мин.");
    }

    @Override
    public void onDisable() {
        if (timeController != null) {
            timeController.stop();
        }
        if (afkManager != null) {
            afkManager.stop();
        }
        if (sleepManager != null) {
            sleepManager.shutdown();
        }

        if (stateStorage != null) {
            for (UUID worldId : List.copyOf(stateStorage.all().keySet())) {
                World world = getServer().getWorld(worldId);
                if (world != null) {
                    syncWorld(world, true);
                }
            }
            stateStorage.saveIfDirty();
        }

        if (placeholderExpansion != null) {
            placeholderExpansion.unregister();
            placeholderExpansion = null;
        }
        if (metrics != null) {
            try {
                metrics.shutdown();
            } catch (RuntimeException ignored) {
                // bStats не должен мешать выключению плагина
            }
            metrics = null;
        }
        getLogger().info("DayNightCycle выключен.");
    }

    // ═══════════════ СОСТОЯНИЕ МИРОВ ═══════════════

    /** Удаляет записи о мирах, которых больше нет на диске. */
    private void cleanupStaleState() {
        Set<UUID> existing = getServer().getWorlds().stream()
                .map(World::getUID)
                .collect(Collectors.toSet());
        for (UUID worldId : List.copyOf(stateStorage.all().keySet())) {
            if (!existing.contains(worldId)) {
                stateStorage.remove(worldId);
            }
        }
    }

    /**
     * Приводит gamerules мира в соответствие с конфигом.
     * Если плагин «замораживает» ванильный цикл — запоминает исходные значения,
     * чтобы вернуть их при выключении или исключении мира из списка.
     */
    public void syncWorld(World world, boolean forceRestore) {
        MainConfig cfg = null;
        boolean freeze = false;

        if (!forceRestore && loaded) {
            cfg = getMainConfig();
            freeze = cfg.cycle.enabled
                    && cfg.cycle.disableVanillaCycle
                    && world.getEnvironment() == World.Environment.NORMAL
                    && appliesTo(cfg.cycle.worlds, world);
        }

        StateStorage.Original original = stateStorage.get(world.getUID());
        if (freeze) {
            if (original == null) {
                Boolean advance = world.getGameRuleValue(GameRules.ADVANCE_TIME);
                Integer sleepPercent = world.getGameRuleValue(GameRules.PLAYERS_SLEEPING_PERCENTAGE);
                original = new StateStorage.Original(
                        Boolean.TRUE.equals(advance),
                        sleepPercent != null ? sleepPercent : 100);
                stateStorage.put(world.getUID(), original);
            }
            world.setGameRule(GameRules.ADVANCE_TIME, false);
            world.setGameRule(GameRules.PLAYERS_SLEEPING_PERCENTAGE,
                    cfg.sleep.enabled ? NO_SLEEP_PERCENT : original.sleepPercent());
        } else if (original != null) {
            world.setGameRule(GameRules.ADVANCE_TIME, original.advanceTime());
            world.setGameRule(GameRules.PLAYERS_SLEEPING_PERCENTAGE, original.sleepPercent());
            stateStorage.remove(world.getUID());
        }
    }

    private static boolean appliesTo(List<String> worlds, World world) {
        return worlds.isEmpty() || worlds.contains(world.getName());
    }

    /** Полностью забывает мир: возвращает gamerules и чистит кэши. */
    public void forgetWorld(World world) {
        syncWorld(world, true);
        if (timeController != null) {
            timeController.forgetWorld(world);
        }
        if (sleepManager != null) {
            sleepManager.forgetWorld(world);
        }
    }

    // ═══════════════ ПРАВА ═══════════════

    private void registerPermissions() {
        var pluginManager = getServer().getPluginManager();
        record Definition(String name, PermissionDefault defaultAccess) {
        }

        List.of(
                new Definition(Permissions.AFK, PermissionDefault.TRUE),
                new Definition(Permissions.BYPASS, PermissionDefault.FALSE),
                new Definition(Permissions.SLEEP_VETO, PermissionDefault.FALSE),
                new Definition(Permissions.COMMAND_STATUS, PermissionDefault.TRUE),
                new Definition(Permissions.COMMAND_INFO, PermissionDefault.TRUE),
                new Definition(Permissions.COMMAND_TIME, PermissionDefault.TRUE),
                new Definition(Permissions.COMMAND_LANG, PermissionDefault.TRUE),
                new Definition(Permissions.COMMAND_SLEEPLIST, PermissionDefault.OP),
                new Definition(Permissions.COMMAND_SLEEPLIST_VIEW, PermissionDefault.OP),
                new Definition(Permissions.COMMAND_SET, PermissionDefault.OP),
                new Definition(Permissions.COMMAND_FREEZE, PermissionDefault.OP),
                new Definition(Permissions.COMMAND_ZONE, PermissionDefault.OP),
                new Definition(Permissions.COMMAND_DEBUG, PermissionDefault.OP),
                new Definition(Permissions.COMMAND_RELOAD, PermissionDefault.OP)
        ).forEach(definition -> {
            if (pluginManager.getPermission(definition.name()) == null) {
                pluginManager.addPermission(new Permission(definition.name(), definition.defaultAccess()));
            }
        });

        Permission sleepList = pluginManager.getPermission(Permissions.COMMAND_SLEEPLIST);
        if (sleepList != null) {
            sleepList.getChildren().put(Permissions.COMMAND_SLEEPLIST_VIEW, true);
            sleepList.recalculatePermissibles();
        }
    }

    // ═══════════════ ИНТЕГРАЦИИ ═══════════════

    private void registerPlaceholderApi(PluginManager pluginManager) {
        if (!pluginManager.isPluginEnabled("PlaceholderAPI")) {
            return;
        }
        DncExpansion expansion = new DncExpansion(this);
        if (expansion.register()) {
            this.placeholderExpansion = expansion;
            getLogger().info("PlaceholderAPI: зарегистрированы плейсхолдеры %dnc_afk%, %dnc_afk_prefix%, "
                    + "%dnc_afk_time%, %dnc_time%, %dnc_ticks%, %dnc_sleeping%, %dnc_required%,"
                    + " %dnc_zone%, %dnc_world%");
        } else {
            getLogger().warning("PlaceholderAPI: не удалось зарегистрировать расширение");
        }
    }

    private void initMetrics() {
        try {
            this.metrics = new Metrics(this, BSTATS_PLUGIN_ID);
            metrics.addCustomChart(new SimplePie("platform", () -> isFolia() ? "Folia" : "Paper"));
            metrics.addCustomChart(new SimplePie("day_minutes", () -> String.valueOf(getMainConfig().cycle.dayMinutes)));
            metrics.addCustomChart(new SimplePie("night_minutes", () -> String.valueOf(getMainConfig().cycle.nightMinutes)));
            metrics.addCustomChart(new SimplePie("per_world_cycle", () -> String.valueOf(!getMainConfig().cycle.perWorld.isEmpty())));
            metrics.addCustomChart(new SimplePie("afk_enabled", () -> String.valueOf(getMainConfig().afk.enabled)));
            metrics.addCustomChart(new SimplePie("afk_external", () -> String.valueOf(getMainConfig().afk.external.enabled)));
            metrics.addCustomChart(new SimplePie("afk_zone", () -> String.valueOf(getMainConfig().afk.zone.enabled)));
            metrics.addCustomChart(new SimplePie("sleep_enabled", () -> String.valueOf(getMainConfig().sleep.enabled)));
            metrics.addCustomChart(new SimplePie("sleep_percent", () -> String.valueOf(getMainConfig().sleep.percent)));
            metrics.addCustomChart(new SimplePie("language", () -> getMainConfig().language));
            metrics.addCustomChart(new SimplePie("worlds_managed", () -> String.valueOf(getMainConfig().cycle.worlds.size())));
            metrics.addCustomChart(new SimplePie("time_events", () -> String.valueOf(getMainConfig().cycle.events.size())));
        } catch (RuntimeException e) {
            getLogger().warning("bStats не инициализирован: " + e.getMessage());
        }
    }

    /** Запущен ли сервер на Folia (а не на обычном Paper). */
    public boolean isFolia() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    // ═══════════════ ПЕРЕЗАГРУЗКА ═══════════════

    /**
     * Перезагружает конфиги и сервисы. Возвращает null при успехе, иначе текст ошибки.
     */
    public @Nullable String reloadAll() {
        try {
            configLoader.load();
            getServer().getWorlds().forEach(world -> syncWorld(world, false));
            languageManager.reload();
            timeController.reload();
            afkManager.reload();
            sleepManager.reload();
            stateStorage.saveIfDirty();
            Tasks.global(this, () -> getServer().getWorlds().forEach(sleepManager::checkSleep));
            return null;
        } catch (Exception e) {
            getLogger().warning("Ошибка перезагрузки: " + e.getMessage());
            return e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
        }
    }

    // ═══════════════ ГЕТТЕРЫ ═══════════════

    public MainConfig getMainConfig() {
        return configLoader.getConfig();
    }

    public SleepListConfig getSleepList() {
        return configLoader.getSleepList();
    }

    public LanguageManager getLanguageManager() {
        return languageManager;
    }

    public TimeController getTimeController() {
        return timeController;
    }

    public AfkManager getAfkManager() {
        return afkManager;
    }

    public SleepManager getSleepManager() {
        return sleepManager;
    }

    public ConfigLoader getConfigLoader() {
        return configLoader;
    }

    public StateStorage getStateStorage() {
        return stateStorage;
    }

    public @Nullable Metrics getMetrics() {
        return metrics;
    }

    public DncUpdateChecker getUpdateChecker() {
        return updateChecker;
    }

    /** Публичный API для других плагинов. */
    public DncApi getApi() {
        return api;
    }
}
