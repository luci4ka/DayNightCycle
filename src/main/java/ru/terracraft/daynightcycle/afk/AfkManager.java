package ru.terracraft.daynightcycle.afk;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;
import ru.terracraft.daynightcycle.DayNightCyclePlugin;
import ru.terracraft.daynightcycle.api.event.DncAfkToggleEvent;
import ru.terracraft.daynightcycle.config.MainConfig;
import ru.terracraft.daynightcycle.lang.MessageKey;
import ru.terracraft.daynightcycle.platform.Permissions;
import ru.terracraft.daynightcycle.platform.Tasks;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * AFK-система: определяет простой по последней активности, уведомляет игрока
 * в action bar, ведёт AFK-зону и сообщает менеджеру сна о смене статуса.
 * <p>
 * Публичные методы потокобезопасны — их можно звать из любых событий,
 * включая асинхронный чат. Всё, что требует потока игрока, уходит
 * в его регион через {@link Tasks}.
 * <p>
 * Поддерживается внешний AFK-статус через PlaceholderAPI: тогда встроенный
 * таймаут не используется, а статус читается из указанного плейсхолдера.
 */
public final class AfkManager {

    private static final long TICK_PERIOD_TICKS = 20L;
    private static final long ACTIVITY_THROTTLE_MS = 1_000L;

    private final DayNightCyclePlugin plugin;
    private final AfkZoneService zoneService;
    /** Игроки в AFK по встроенной системе. */
    private final Set<UUID> afk = ConcurrentHashMap.newKeySet();
    /** Игроки в AFK по данным внешнего плагина. */
    private final Set<UUID> externalAfk = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> lastActivity = new ConcurrentHashMap<>();
    private final Map<UUID, Long> afkSince = new ConcurrentHashMap<>();
    private final Map<UUID, Component> tabBase = new ConcurrentHashMap<>();
    private @Nullable ScheduledTask task;
    private volatile boolean externalMode;

    public AfkManager(DayNightCyclePlugin plugin) {
        this.plugin = plugin;
        this.zoneService = new AfkZoneService(plugin);
    }

    public void start() {
        stop();
        refreshExternalMode();
        zoneService.start();
        task = Tasks.globalTimer(plugin, TICK_PERIOD_TICKS, TICK_PERIOD_TICKS, this::tick);
    }

    public void stop() {
        Tasks.cancel(task);
        task = null;
        zoneService.stop();
    }

    public void reload() {
        stop();
        afk.clear();
        externalAfk.clear();
        lastActivity.clear();
        afkSince.clear();
        tabBase.clear();
        start();
    }

    public void onQuit(@Nullable Player player) {
        if (player == null) {
            return;
        }
        UUID playerId = player.getUniqueId();
        afk.remove(playerId);
        externalAfk.remove(playerId);
        lastActivity.remove(playerId);
        afkSince.remove(playerId);
        tabBase.remove(playerId);
        zoneService.onAfkEnded(player);
    }

    // ═══════════════ СОСТОЯНИЕ ═══════════════

    /** AFK-зона (телепорт + награды). */
    public AfkZoneService zone() {
        return zoneService;
    }

    /** Включён ли режим внешнего AFK через PlaceholderAPI. */
    public boolean isExternalMode() {
        return externalMode;
    }

    public boolean isAfk(@Nullable Player player) {
        if (player == null) {
            return false;
        }
        UUID playerId = player.getUniqueId();
        return externalMode ? externalAfk.contains(playerId) : afk.contains(playerId);
    }

    /** Сколько миллисекунд игрок уже находится в AFK (0 — не в AFK). */
    public long afkMillis(@Nullable Player player) {
        if (player == null || !isAfk(player)) {
            return 0L;
        }
        Long since = afkSince.get(player.getUniqueId());
        return since == null ? 0L : Math.max(0L, System.currentTimeMillis() - since);
    }

    public int countAfk() {
        int count = 0;
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (isAfk(player)) {
                count++;
            }
        }
        return count;
    }

    /**
     * Отмечает активность игрока. Если он был в AFK — снимает статус.
     * Потокобезопасно.
     */
    public void updateActivity(@Nullable Player player) {
        if (player == null || externalMode) {
            return;
        }
        UUID playerId = player.getUniqueId();
        long now = System.currentTimeMillis();
        Long last = lastActivity.get(playerId);

        // Не чаще раза в секунду, но выход из AFK обрабатываем всегда.
        if (last != null && now - last < ACTIVITY_THROTTLE_MS && !afk.contains(playerId)) {
            return;
        }
        lastActivity.put(playerId, now);

        if (transition(player, false, false)) {
            announce(player, MessageKey.AFK_DISABLED);
            onLeftAfk(player);
        }
    }

    /** Ручное переключение статуса командой /afk. */
    public void toggleAfk(@Nullable Player player) {
        if (player == null) {
            return;
        }
        if (!plugin.getMainConfig().afk.enabled) {
            announce(player, MessageKey.AFK_DISABLED_SYSTEM);
            return;
        }
        if (externalMode) {
            announce(player, MessageKey.AFK_EXTERNAL_MODE);
            return;
        }
        if (player.hasPermission(Permissions.BYPASS)) {
            return;
        }

        boolean nextState = !isAfk(player);
        if (!transition(player, nextState, true)) {
            return;
        }

        MessageKey stateMessage = nextState ? MessageKey.AFK_STATE_ON : MessageKey.AFK_STATE_OFF;
        Tasks.entity(plugin, player, () -> {
            var lang = plugin.getLanguageManager();
            lang.sendActionBar(player, MessageKey.AFK_MANUAL_TOGGLE,
                    Placeholder.component("state", lang.render(stateMessage, player)));
        });

        if (nextState) {
            onEnteredAfk(player, true);
        } else {
            onLeftAfk(player);
        }
    }

    /**
     * Программная установка AFK-статуса (для API и других плагинов).
     *
     * @return true, если статус изменился
     */
    public boolean setAfk(@Nullable Player player, boolean state) {
        if (player == null || externalMode) {
            return false;
        }
        if (!transition(player, state, true)) {
            return false;
        }
        announce(player, state ? MessageKey.AFK_ENABLED : MessageKey.AFK_DISABLED);
        if (state) {
            onEnteredAfk(player, true);
        } else {
            onLeftAfk(player);
        }
        return true;
    }

    // ═══════════════ ВНУТРЕННЕЕ ═══════════════

    private void refreshExternalMode() {
        MainConfig.AfkSection.ExternalSection external = plugin.getMainConfig().afk.external;
        boolean placeholderApi = plugin.getServer().getPluginManager().isPluginEnabled("PlaceholderAPI");
        boolean placeholderSet = external.placeholder != null && !external.placeholder.isBlank();
        this.externalMode = external.enabled && placeholderApi && placeholderSet;
        if (external.enabled && !placeholderApi) {
            plugin.getLogger().warning("afk.external включён, но PlaceholderAPI не найден — работает встроенная AFK-система.");
        }
    }

    /** Глобальный тик: проверяет всех онлайн-игроков. */
    private void tick() {
        MainConfig.AfkSection settings = plugin.getMainConfig().afk;
        if (!settings.enabled) {
            return;
        }
        long timeoutMs = settings.timeoutMinutes * 60_000L;
        long now = System.currentTimeMillis();

        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (externalMode) {
                Tasks.entity(plugin, player, () -> pollExternal(player));
            } else {
                Tasks.entity(plugin, player, () -> evaluateIdle(player, now, timeoutMs));
            }
        }
    }

    /** Вызывается в регионе игрока (встроенная система). */
    private void evaluateIdle(Player player, long now, long timeoutMs) {
        UUID playerId = player.getUniqueId();

        if (player.hasPermission(Permissions.BYPASS) || isExempt(player)) {
            lastActivity.put(playerId, now);
            if (transition(player, false, false)) {
                onLeftAfk(player);
            }
            return;
        }

        Long last = lastActivity.get(playerId);
        if (last == null) {
            lastActivity.put(playerId, now);
            return;
        }
        if (afk.contains(playerId) || now - last < timeoutMs) {
            return;
        }

        if (transition(player, true, false)) {
            announce(player, MessageKey.AFK_ENABLED);
            onEnteredAfk(player, false);
        }
    }

    /** Игрок не может уйти в AFK: мир, игровой режим или зона-исключение. */
    private boolean isExempt(Player player) {
        MainConfig.AfkSection settings = plugin.getMainConfig().afk;
        if (settings.ignoredWorlds.contains(player.getWorld().getName())) {
            return true;
        }
        if (!settings.ignoredGameModes.isEmpty()
                && settings.ignoredGameModes.contains(player.getGameMode().name())) {
            return true;
        }
        if (!settings.ignoredZones.isEmpty()) {
            Location location = player.getLocation();
            String world = location.getWorld() == null ? "" : location.getWorld().getName();
            for (MainConfig.AfkSection.Box box : settings.ignoredZones) {
                if (box.world.equals(world) && insideBox(box, location)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean insideBox(MainConfig.AfkSection.Box box, Location location) {
        return between(location.getX(), box.minX, box.maxX)
                && between(location.getY(), box.minY, box.maxY)
                && between(location.getZ(), box.minZ, box.maxZ);
    }

    private static boolean between(double value, double first, double second) {
        return value >= Math.min(first, second) && value <= Math.max(first, second);
    }

    /** Вызывается в регионе игрока (внешний AFK через PlaceholderAPI). */
    private void pollExternal(Player player) {
        String placeholder = plugin.getMainConfig().afk.external.placeholder;
        if (placeholder == null || placeholder.isBlank()) {
            return;
        }
        boolean external;
        try {
            external = isTruthy(me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, placeholder));
        } catch (Throwable throwable) {
            return;
        }

        UUID playerId = player.getUniqueId();
        if (external) {
            if (externalAfk.add(playerId)) {
                afkSince.put(playerId, System.currentTimeMillis());
                announce(player, MessageKey.AFK_ENABLED);
                updateTab(player, true);
                requestSleepCheck(player);
            }
        } else if (externalAfk.remove(playerId)) {
            afkSince.remove(playerId);
            announce(player, MessageKey.AFK_DISABLED);
            updateTab(player, false);
            requestSleepCheck(player);
        }
    }

    private static boolean isTruthy(String raw) {
        if (raw == null) {
            return false;
        }
        String value = raw.trim().toLowerCase(Locale.ROOT);
        return value.equals("true") || value.equals("yes") || value.equals("1");
    }

    /**
     * Меняет внутренний статус AFK, вызывая {@link DncAfkToggleEvent}.
     *
     * @return true, если статус действительно изменился
     */
    private boolean transition(Player player, boolean newState, boolean manual) {
        UUID playerId = player.getUniqueId();
        if (afk.contains(playerId) == newState) {
            return false;
        }

        DncAfkToggleEvent event = new DncAfkToggleEvent(player, newState, manual);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return false;
        }

        if (newState) {
            afk.add(playerId);
            afkSince.put(playerId, System.currentTimeMillis());
        } else {
            afk.remove(playerId);
            afkSince.remove(playerId);
            lastActivity.put(playerId, System.currentTimeMillis());
        }
        return true;
    }

    private void onEnteredAfk(Player player, boolean manual) {
        zoneService.onAfkStarted(player, manual);
        updateTab(player, true);
        requestSleepCheck(player);
    }

    private void onLeftAfk(Player player) {
        zoneService.onAfkEnded(player);
        updateTab(player, false);
        requestSleepCheck(player);
    }

    private void announce(Player player, MessageKey key) {
        Tasks.entity(plugin, player, () -> plugin.getLanguageManager().sendActionBar(player, key));
    }

    private void updateTab(Player player, boolean afkNow) {
        if (!plugin.getMainConfig().afk.tabList) {
            return;
        }
        UUID playerId = player.getUniqueId();
        Tasks.entity(plugin, player, () -> {
            if (afkNow) {
                Component current = player.playerListName();
                if (current == null) {
                    current = Component.text(player.getName());
                }
                tabBase.put(playerId, current);
                player.playerListName(current.append(Component.space())
                        .append(plugin.getLanguageManager().render(MessageKey.AFK_TAB_SUFFIX, player)));
            } else {
                Component base = tabBase.remove(playerId);
                if (base != null) {
                    player.playerListName(base);
                }
            }
        });
    }

    /** Перепроверяет сон в мире игрока (после смены AFK-статуса). */
    private void requestSleepCheck(Player player) {
        Tasks.entity(plugin, player, () -> {
            World world = player.getWorld();
            Tasks.global(plugin, () -> plugin.getSleepManager().checkSleep(world));
        });
    }
}
