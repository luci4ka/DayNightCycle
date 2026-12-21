package ru.terracraft.daynightcycle.cycle;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;
import ru.terracraft.daynightcycle.DayNightCyclePlugin;
import ru.terracraft.daynightcycle.config.MainConfig;
import ru.terracraft.daynightcycle.lang.MessageKey;
import ru.terracraft.daynightcycle.platform.Tasks;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Продвигает игровое время в разрешённых мирах с заданной скоростью.
 * <p>
 * Задача выполняется в глобальном регионе — только там можно менять время мира
 * (на Folia — глобальный регион, на Paper — главный поток).
 * <p>
 * Дополнительно: индивидуальный цикл для миров, заморозка времени,
 * уведомления о наступлении дня/ночи и выполнение команд в заданные тики.
 */
public final class TimeController {

    /** Период задачи в тиках. */
    private static final long PERIOD_TICKS = 2L;
    /** Тик, на котором начинается ночь. */
    private static final long NIGHT_START_TICK = TimeUtil.HALF_DAY_TICKS;

    private final DayNightCyclePlugin plugin;
    /** Дробный остаток тиков, который ещё не «накопился» до целого тика. */
    private final Map<UUID, Double> remainder = new ConcurrentHashMap<>();
    /** Снимок времени миров — безопасно читать из любого потока (PlaceholderAPI и т.п.). */
    private final Map<UUID, Long> timeSnapshot = new ConcurrentHashMap<>();

    private @Nullable ScheduledTask task;
    /** Время заморожено вручную командой /dnc freeze. */
    private volatile boolean frozen;
    /** Звук перехода (разбирается один раз при старте/перезагрузке). */
    private volatile @Nullable Sound transitionSound;

    public TimeController(DayNightCyclePlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        refreshTransitionSound();
        task = Tasks.globalTimer(plugin, PERIOD_TICKS, PERIOD_TICKS, this::tick);
    }

    public void stop() {
        Tasks.cancel(task);
        task = null;
        remainder.clear();
    }

    public void reload() {
        start();
    }

    private void refreshTransitionSound() {
        String raw = plugin.getMainConfig().cycle.transitions.sound;
        if (raw == null || raw.isBlank()) {
            transitionSound = null;
            return;
        }
        try {
            transitionSound = Sound.sound(Key.key(raw.trim()), Sound.Source.MASTER, 1.0f, 1.0f);
        } catch (RuntimeException e) {
            transitionSound = null;
            plugin.getLogger().warning("cycle.transitions.sound: некорректный ключ звука '" + raw + "'");
        }
    }

    /** Очищает состояние выгруженного мира. */
    public void forgetWorld(World world) {
        UUID worldId = world.getUID();
        remainder.remove(worldId);
        timeSnapshot.remove(worldId);
    }

    /** Время мира из последнего снимка. Можно вызывать из любого потока. */
    public long cachedTime(World world) {
        Long cached = timeSnapshot.get(world.getUID());
        return cached != null ? cached : world.getTime();
    }

    // ═══════════════ ЗАМОРОЗКА ═══════════════

    /** Время заморожено (вручную или через cycle.freezeAtTime). */
    public boolean isFrozen() {
        return frozen || plugin.getMainConfig().cycle.freezeAtTime >= 0;
    }

    /** Ручная заморозка времени. */
    public void setFrozen(boolean value) {
        if (this.frozen != value) {
            this.frozen = value;
            remainder.clear();
        }
    }

    // ═══════════════ ПАРАМЕТРЫ ЦИКЛА ═══════════════

    /** Длительность дня для конкретного мира (в минутах) с учётом perWorld. */
    public int dayMinutes(World world) {
        MainConfig.CycleSection cycle = plugin.getMainConfig().cycle;
        MainConfig.CycleSection.WorldCycle custom = cycle.perWorld.get(world.getName());
        if (custom != null && custom.dayMinutes > 0) {
            return custom.dayMinutes;
        }
        return cycle.dayMinutes;
    }

    /** Длительность ночи для конкретного мира (в минутах) с учётом perWorld. */
    public int nightMinutes(World world) {
        MainConfig.CycleSection cycle = plugin.getMainConfig().cycle;
        MainConfig.CycleSection.WorldCycle custom = cycle.perWorld.get(world.getName());
        if (custom != null && custom.nightMinutes > 0) {
            return custom.nightMinutes;
        }
        return cycle.nightMinutes;
    }

    /** Попадает ли мир под управление циклом. */
    public boolean manages(World world) {
        MainConfig.CycleSection cycle = plugin.getMainConfig().cycle;
        return cycle.enabled
                && world.getEnvironment() == World.Environment.NORMAL
                && (cycle.worlds.isEmpty() || cycle.worlds.contains(world.getName()));
    }

    // ═══════════════ ТИК ═══════════════

    private void tick() {
        MainConfig.CycleSection cycle = plugin.getMainConfig().cycle;
        double secondsPerRun = (double) PERIOD_TICKS / 20.0;
        int freezeAt = cycle.freezeAtTime;

        for (World world : plugin.getServer().getWorlds()) {
            long previous = world.getTime();
            long current = previous;

            if (freezeAt >= 0) {
                current = freezeAt;
                if (previous != current) {
                    world.setTime(current);
                }
            } else if (canAdvance(cycle, world) && !frozen) {
                double dayStep = TimeUtil.HALF_DAY_TICKS / (dayMinutes(world) * 60.0) * secondsPerRun;
                double nightStep = TimeUtil.HALF_DAY_TICKS / (nightMinutes(world) * 60.0) * secondsPerRun;
                double accumulated = remainder.getOrDefault(world.getUID(), 0.0)
                        + (previous < TimeUtil.HALF_DAY_TICKS ? dayStep : nightStep);
                long step = (long) accumulated;
                remainder.put(world.getUID(), accumulated - step);

                if (step > 0L) {
                    current = (previous + step) % TimeUtil.FULL_DAY_TICKS;
                    world.setTime(current);
                    handleTimeCrossings(cycle, world, previous, current);
                }
            }

            timeSnapshot.put(world.getUID(), current);
        }
    }

    private boolean canAdvance(MainConfig.CycleSection cycle, World world) {
        if (!cycle.enabled || !manages(world)) {
            return false;
        }
        return !plugin.getSleepManager().isSkipping(world);
    }

    /** Переходы через границы суток, смена дня/ночи и события по времени. */
    private void handleTimeCrossings(MainConfig.CycleSection cycle, World world, long previous, long current) {
        if (crossed(previous, current, NIGHT_START_TICK)) {
            if (cycle.transitions.announceNight) {
                announceTransition(world, cycle.transitions, MessageKey.CYCLE_NIGHT_START);
            }
        }
        if (crossed(previous, current, 0L)) {
            if (cycle.transitions.announceDay) {
                announceTransition(world, cycle.transitions, MessageKey.CYCLE_DAY_START);
            }
        }
        runScheduledCommands(cycle, world, previous, current);
    }

    /**
     * Было ли пересечение тика {@code boundary} при переходе {@code previous → current}
     * (с учётом перехода через 24000 → 0).
     */
    static boolean crossed(long previous, long current, long boundary) {
        if (previous == current) {
            return false;
        }
        long travelled = Math.floorMod(current - previous, TimeUtil.FULL_DAY_TICKS);
        if (travelled == 0L) {
            return false;
        }
        long distance = Math.floorMod(boundary - previous, TimeUtil.FULL_DAY_TICKS);
        return distance > 0L && distance <= travelled;
    }

    private void runScheduledCommands(MainConfig.CycleSection cycle, World world, long previous, long current) {
        if (cycle.events.isEmpty()) {
            return;
        }
        for (MainConfig.CycleSection.TimeEvent event : List.copyOf(cycle.events)) {
            if (!crossed(previous, current, event.time)) {
                continue;
            }
            for (String raw : event.commands) {
                String command = raw.replace("%world%", world.getName());
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
            }
        }
    }

    private void announceTransition(World world, MainConfig.CycleSection.TransitionSection transitions,
                                    MessageKey key) {
        Sound sound = transitionSound;
        boolean showTitle = transitions.title;

        for (Player player : List.copyOf(world.getPlayers())) {
            Tasks.entity(plugin, player, () -> {
                Component message = plugin.getLanguageManager().render(key, player);
                if (showTitle) {
                    player.showTitle(Title.title(message, Component.empty()));
                } else {
                    player.sendActionBar(message);
                }
                if (sound != null) {
                    player.playSound(sound);
                }
            });
        }
    }
}
