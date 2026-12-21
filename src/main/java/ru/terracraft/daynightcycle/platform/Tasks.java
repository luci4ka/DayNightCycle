package ru.terracraft.daynightcycle.platform;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.Nullable;

/**
 * Тонкая обёртка над региональными планировщиками Paper/Folia.
 * <p>
 * Paper реализует тот же API, что и Folia (задачи уходят в главный поток),
 * поэтому отдельная ветка «мы на Folia / мы на Paper» не нужна —
 * код одинаково работает на обеих платформах.
 */
public final class Tasks {

    private static final long MIN_DELAY_TICKS = 1L;

    private Tasks() {
    }

    /** Выполняет задачу в глобальном регионе (главный поток). */
    public static void global(Plugin plugin, Runnable action) {
        Bukkit.getGlobalRegionScheduler().execute(plugin, action);
    }

    /** Выполняет задачу в глобальном регионе с задержкой. */
    public static ScheduledTask globalLater(Plugin plugin, long delayTicks, Runnable action) {
        return Bukkit.getGlobalRegionScheduler().runDelayed(
                plugin, task -> action.run(), Math.max(MIN_DELAY_TICKS, delayTicks));
    }

    /** Периодическая задача в глобальном регионе. */
    public static ScheduledTask globalTimer(Plugin plugin, long delayTicks, long periodTicks, Runnable action) {
        return Bukkit.getGlobalRegionScheduler().runAtFixedRate(
                plugin, task -> action.run(),
                Math.max(MIN_DELAY_TICKS, delayTicks), Math.max(MIN_DELAY_TICKS, periodTicks));
    }

    /** Выполняет задачу в регионе сущности (для игрока — в его регионе). */
    public static void entity(Plugin plugin, Entity entity, Runnable action) {
        entity.getScheduler().execute(plugin, action, null, 0L);
    }

    /** Отменяет задачу, если она существует. */
    public static void cancel(@Nullable ScheduledTask task) {
        if (task != null) {
            task.cancel();
        }
    }
}
