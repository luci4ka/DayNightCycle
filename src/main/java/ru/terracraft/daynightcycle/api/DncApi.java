package ru.terracraft.daynightcycle.api;

import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;
import ru.terracraft.daynightcycle.DayNightCyclePlugin;
import ru.terracraft.daynightcycle.sleep.SleepManager;

/**
 * Публичный фасад плагина для других плагинов и скриптов.
 * <p>
 * Получить экземпляр: {@code DayNightCyclePlugin#getApi()}.
 * Для реакции на события используйте Bukkit-события из пакета
 * {@code ru.terracraft.daynightcycle.api.event}.
 */
public final class DncApi {

    private final DayNightCyclePlugin plugin;

    public DncApi(DayNightCyclePlugin plugin) {
        this.plugin = plugin;
    }

    // ─── AFK ───

    public boolean isAfk(@Nullable Player player) {
        return plugin.getAfkManager().isAfk(player);
    }

    /** Устанавливает AFK-статус (с событием DncAfkToggleEvent). Возвращает true, если статус изменился. */
    public boolean setAfk(@Nullable Player player, boolean state) {
        return plugin.getAfkManager().setAfk(player, state);
    }

    /** Сколько миллисекунд игрок уже в AFK (0 — не в AFK). */
    public long afkMillis(@Nullable Player player) {
        return plugin.getAfkManager().afkMillis(player);
    }

    /** Находится ли игрок в AFK-зоне. */
    public boolean isInAfkZone(@Nullable Player player) {
        return plugin.getAfkManager().zone().isInZone(player);
    }

    /** Управляется ли AFK внешним плагином через PlaceholderAPI. */
    public boolean isExternalAfkMode() {
        return plugin.getAfkManager().isExternalMode();
    }

    // ─── Время ───

    public boolean isTimeFrozen() {
        return plugin.getTimeController().isFrozen();
    }

    public void setTimeFrozen(boolean frozen) {
        plugin.getTimeController().setFrozen(frozen);
    }

    public boolean managesWorld(World world) {
        return plugin.getTimeController().manages(world);
    }

    public int dayMinutes(World world) {
        return plugin.getTimeController().dayMinutes(world);
    }

    public int nightMinutes(World world) {
        return plugin.getTimeController().nightMinutes(world);
    }

    public long currentTime(World world) {
        return plugin.getTimeController().cachedTime(world);
    }

    // ─── Сон ───

    public SleepManager.@Nullable SleepSnapshot sleeping(World world) {
        return plugin.getSleepManager().snapshot(world);
    }

    // ─── Прочее ───

    /** Перезагружает плагин. Возвращает null при успехе, иначе текст ошибки. */
    public @Nullable String reload() {
        return plugin.reloadAll();
    }
}
