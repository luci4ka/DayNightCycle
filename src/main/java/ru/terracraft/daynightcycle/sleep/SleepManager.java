package ru.terracraft.daynightcycle.sleep;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;
import ru.terracraft.daynightcycle.DayNightCyclePlugin;
import ru.terracraft.daynightcycle.api.event.DncNightSkipEvent;
import ru.terracraft.daynightcycle.config.MainConfig;
import ru.terracraft.daynightcycle.cycle.TimeUtil;
import ru.terracraft.daynightcycle.lang.MessageKey;
import ru.terracraft.daynightcycle.platform.Permissions;
import ru.terracraft.daynightcycle.platform.Tasks;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Логика пропуска ночи: подсчёт спящих, анимация рассвета, очистка погоды.
 * <p>
 * Все методы, меняющие состояние мира, вызываются в глобальном регионе.
 * Состояние игроков (спит / AFK / игровой режим) читается в регионе самого игрока,
 * поэтому менеджер корректно работает и на Folia.
 */
public final class SleepManager {

    /** С какого тика игроки могут спать. */
    private static final long SLEEP_FROM_TICKS = 12_500L;
    /** До какого тика (включительно) действует окно сна. */
    private static final long SLEEP_TO_TICKS = 23_500L;

    /** Последний подсчёт спящих в мире — для плейсхолдеров. */
    public record SleepSnapshot(int sleeping, int required) {
    }

    private final DayNightCyclePlugin plugin;
    /** Миры, в которых сейчас идёт пропуск ночи (или анимация рассвета). */
    private final Set<UUID> skipping = ConcurrentHashMap.newKeySet();
    /** Миры, для которых уже идёт асинхронный подсчёт спящих. */
    private final Set<UUID> checking = ConcurrentHashMap.newKeySet();
    private final Map<UUID, ScheduledTask> animations = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastSkipAt = new ConcurrentHashMap<>();
    private final Map<UUID, SleepSnapshot> snapshots = new ConcurrentHashMap<>();

    public SleepManager(DayNightCyclePlugin plugin) {
        this.plugin = plugin;
    }

    public void reload() {
        shutdown();
    }

    public void shutdown() {
        animations.values().forEach(ScheduledTask::cancel);
        animations.clear();
        skipping.clear();
        checking.clear();
        lastSkipAt.clear();
        snapshots.clear();
    }

    public boolean isSkipping(World world) {
        return skipping.contains(world.getUID());
    }

    /** Последний известный подсчёт спящих в мире (для плейсхолдеров). */
    public @Nullable SleepSnapshot snapshot(World world) {
        return snapshots.get(world.getUID());
    }

    /** Сбрасывает состояние выгруженного мира. */
    public void forgetWorld(World world) {
        UUID worldId = world.getUID();
        cancelAnimation(worldId);
        skipping.remove(worldId);
        checking.remove(worldId);
        lastSkipAt.remove(worldId);
        snapshots.remove(worldId);
    }

    // ═══════════════ ПРОВЕРКА СНА ═══════════════

    /**
     * Проверяет, достаточно ли спящих, и при необходимости пропускает ночь.
     * Вызывать из глобального региона (главный поток).
     */
    public void checkSleep(World world) {
        MainConfig.SleepSection settings = plugin.getMainConfig().sleep;
        if (!settings.enabled || world.getEnvironment() != World.Environment.NORMAL) {
            return;
        }
        if (settings.blockedWorlds.contains(world.getName())) {
            return;
        }

        UUID worldId = world.getUID();
        if (skipping.contains(worldId) || onCooldown(worldId)) {
            return;
        }

        long time = world.getTime();
        if (time < SLEEP_FROM_TICKS || time > SLEEP_TO_TICKS) {
            return;
        }

        if (!checking.add(worldId)) {
            return;
        }

        List<Player> players = List.copyOf(world.getPlayers());
        if (players.isEmpty()) {
            checking.remove(worldId);
            return;
        }

        Tally tally = new Tally(world, players.size(), forcedSleepers());
        for (Player player : players) {
            player.getScheduler().execute(plugin, () -> tally.sample(player), tally::retire, 0L);
        }
    }

    private boolean onCooldown(UUID worldId) {
        int cooldownSeconds = plugin.getMainConfig().sleep.skipCooldownSeconds;
        if (cooldownSeconds <= 0) {
            return false;
        }
        Long last = lastSkipAt.get(worldId);
        return last != null && System.currentTimeMillis() - last < cooldownSeconds * 1000L;
    }

    private Set<String> forcedSleepers() {
        Set<String> forced = new HashSet<>();
        for (String name : plugin.getSleepList().players) {
            if (name != null && !name.isBlank()) {
                forced.add(name.toLowerCase(Locale.ROOT));
            }
        }
        return forced;
    }

    /**
     * Подсчёт спящих. Каждый игрок опрашивается в своём регионе (Folia),
     * когда все ответы получены — решение принимается в глобальном регионе.
     */
    private final class Tally {

        private final World world;
        private final UUID worldId;
        private final Set<String> forcedSleepers;
        private final AtomicInteger pending;
        private final AtomicInteger eligible = new AtomicInteger();
        private final AtomicInteger sleeping = new AtomicInteger();
        private final AtomicInteger inBed = new AtomicInteger();
        private final AtomicInteger veto = new AtomicInteger();

        private Tally(World world, int playerCount, Set<String> forcedSleepers) {
            this.world = world;
            this.worldId = world.getUID();
            this.forcedSleepers = forcedSleepers;
            this.pending = new AtomicInteger(playerCount);
        }

        /** Вызывается в регионе игрока. */
        private void sample(Player player) {
            try {
                if (player.hasPermission(Permissions.BYPASS) || player.isSleepingIgnored()) {
                    return;
                }
                eligible.incrementAndGet();

                boolean actuallySleeping = player.isSleeping();
                if (actuallySleeping) {
                    inBed.incrementAndGet();
                }
                boolean countedSleeping = actuallySleeping || countsAsSleeping(player);
                if (countedSleeping) {
                    sleeping.incrementAndGet();
                }
                if (!countedSleeping && player.hasPermission(Permissions.SLEEP_VETO)) {
                    veto.incrementAndGet();
                }
            } finally {
                complete();
            }
        }

        /** Игрок выгрузился до опроса — просто уменьшаем счётчик. */
        private void retire() {
            complete();
        }

        private boolean countsAsSleeping(Player player) {
            if (forcedSleepers.contains(player.getName().toLowerCase(Locale.ROOT))) {
                return true;
            }
            return plugin.getMainConfig().sleep.afkCountsAsSleeping && plugin.getAfkManager().isAfk(player);
        }

        private void complete() {
            if (pending.decrementAndGet() == 0) {
                Tasks.global(plugin, this::decide);
            }
        }

        /** Вызывается в глобальном регионе. */
        private void decide() {
            checking.remove(worldId);
            World current = plugin.getServer().getWorld(worldId);
            if (current == null) {
                return;
            }

            MainConfig.SleepSection settings = plugin.getMainConfig().sleep;
            int eligibleCount = eligible.get();
            int sleepingCount = sleeping.get();
            int required = SleepMath.requiredSleepers(eligibleCount, settings.percent);
            snapshots.put(worldId, new SleepSnapshot(sleepingCount, required));

            if (eligibleCount < settings.minPlayers) {
                return;
            }
            if (eligibleCount <= 0 || inBed.get() <= 0) {
                return;
            }
            if (veto.get() > 0) {
                return;
            }
            if (sleepingCount < required) {
                return;
            }
            skipNight(current, sleepingCount, required);
        }
    }

    // ═══════════════ ПРОПУСК НОЧИ ═══════════════

    private void skipNight(World world, int sleepingCount, int required) {
        UUID worldId = world.getUID();
        if (skipping.contains(worldId)) {
            return;
        }

        DncNightSkipEvent event = new DncNightSkipEvent(world, sleepingCount, required);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return;
        }
        if (!skipping.add(worldId)) {
            return;
        }
        lastSkipAt.put(worldId, System.currentTimeMillis());

        MainConfig.SleepSection.AnimationSection animation = plugin.getMainConfig().sleep.animation;
        int animationTicks = animation.enabled ? animation.durationSeconds * 20 : 0;
        if (animationTicks <= 0) {
            finishSkip(world, sleepingCount, required);
        } else {
            animateDawn(world, sleepingCount, required, animationTicks);
        }
    }

    private void animateDawn(World world, int sleepingCount, int required, int totalTicks) {
        UUID worldId = world.getUID();
        cancelAnimation(worldId);

        long startTime = world.getTime();
        long deltaToDawn = Math.floorMod(-startTime, TimeUtil.FULL_DAY_TICKS);

        broadcast(world, MessageKey.SLEEP_ANIMATION_START);

        ScheduledTask task = Tasks.globalTimer(plugin, 1L, 1L, new Runnable() {
            private int elapsed;

            @Override
            public void run() {
                World current = plugin.getServer().getWorld(worldId);
                if (current == null || !skipping.contains(worldId)) {
                    cancelAnimation(worldId);
                    skipping.remove(worldId);
                    return;
                }

                elapsed++;
                if (elapsed >= totalTicks) {
                    finishSkip(current, sleepingCount, required);
                    return;
                }

                long progress = Math.round((double) elapsed / totalTicks * deltaToDawn);
                current.setTime((startTime + progress) % TimeUtil.FULL_DAY_TICKS);
            }
        });
        animations.put(worldId, task);
    }

    private void finishSkip(World world, int sleepingCount, int required) {
        UUID worldId = world.getUID();
        cancelAnimation(worldId);

        world.setTime(0L);
        MainConfig.SleepSection settings = plugin.getMainConfig().sleep;
        if (settings.clearWeather) {
            world.setStorm(false);
            world.setThundering(false);
        }

        if (settings.broadcastSkip) {
            broadcast(world, MessageKey.SLEEP_SKIP,
                    Placeholder.unparsed("sleeping", Integer.toString(sleepingCount)),
                    Placeholder.unparsed("required", Integer.toString(required)));
        }

        skipping.remove(worldId);
    }

    private void broadcast(World world, MessageKey key, TagResolver... placeholders) {
        for (Player player : List.copyOf(world.getPlayers())) {
            Tasks.entity(plugin, player, () -> plugin.getLanguageManager().send(player, key, placeholders));
        }
    }

    private void cancelAnimation(UUID worldId) {
        Tasks.cancel(animations.remove(worldId));
    }
}
