package ru.terracraft.daynightcycle.afk;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;
import ru.terracraft.daynightcycle.DayNightCyclePlugin;
import ru.terracraft.daynightcycle.api.event.DncAfkRewardEvent;
import ru.terracraft.daynightcycle.api.event.DncAfkZoneTeleportEvent;
import ru.terracraft.daynightcycle.config.MainConfig;
import ru.terracraft.daynightcycle.lang.MessageKey;
import ru.terracraft.daynightcycle.platform.Tasks;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * AFK-зона: телепортирует ушедших в AFK игроков в заданное место
 * и выдаёт награды за время, проведённое в AFK.
 * <p>
 * Работает на Paper и Folia: телепорт — через {@code teleportAsync},
 * состояние игрока читается в его регионе, команды награды — в глобальном.
 */
public final class AfkZoneService {

    private static final long TICK_PERIOD_TICKS = 20L;

    private final DayNightCyclePlugin plugin;
    /** Игроки, которые сейчас находятся в AFK-зоне. */
    private final Set<UUID> inZone = ConcurrentHashMap.newKeySet();
    /** Накопленные секунды для награды. */
    private final Map<UUID, Integer> eligibleSeconds = new ConcurrentHashMap<>();
    private @Nullable ScheduledTask task;

    public AfkZoneService(DayNightCyclePlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        task = Tasks.globalTimer(plugin, TICK_PERIOD_TICKS, TICK_PERIOD_TICKS, this::tick);
    }

    public void stop() {
        Tasks.cancel(task);
        task = null;
        inZone.clear();
        eligibleSeconds.clear();
    }

    public void reload() {
        stop();
        start();
    }

    public boolean isInZone(@Nullable Player player) {
        return player != null && inZone.contains(player.getUniqueId());
    }

    /** Точка телепорта AFK-зоны, если она настроена и включена. */
    public Optional<Location> zoneLocation() {
        MainConfig.AfkSection.ZoneSection zone = plugin.getMainConfig().afk.zone;
        if (!zone.enabled || zone.world.isBlank()) {
            return Optional.empty();
        }
        World world = Bukkit.getWorld(zone.world);
        if (world == null) {
            return Optional.empty();
        }
        return Optional.of(new Location(world, zone.x, zone.y, zone.z, zone.yaw, zone.pitch));
    }

    // ═══════════════ ПЕРЕХОДЫ AFK ═══════════════

    /** Игрок только что стал AFK (вызывается из любого потока). */
    public void onAfkStarted(Player player, boolean manual) {
        MainConfig.AfkSection.ZoneSection zone = plugin.getMainConfig().afk.zone;
        if (!zone.enabled) {
            return;
        }
        if (manual ? !zone.teleportOnManual : !zone.teleportOnAuto) {
            return;
        }
        if (!canUseZone(player, zone)) {
            return;
        }
        Tasks.entity(plugin, player, () -> teleportToZone(player, zone));
    }

    /** Игрок перестал быть AFK. */
    public void onAfkEnded(@Nullable Player player) {
        if (player == null) {
            return;
        }
        UUID playerId = player.getUniqueId();
        inZone.remove(playerId);
        eligibleSeconds.remove(playerId);
    }

    private void teleportToZone(Player player, MainConfig.AfkSection.ZoneSection zone) {
        World world = Bukkit.getWorld(zone.world);
        if (world == null) {
            return;
        }
        UUID playerId = player.getUniqueId();
        if (insideZone(zone, player.getLocation())) {
            inZone.add(playerId);
            return;
        }

        Location destination = new Location(world, zone.x, zone.y, zone.z, zone.yaw, zone.pitch);
        DncAfkZoneTeleportEvent event = new DncAfkZoneTeleportEvent(player, player.getLocation(), destination);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return;
        }

        player.teleportAsync(event.getTo()).thenAccept(success -> {
            if (Boolean.TRUE.equals(success)) {
                inZone.add(playerId);
                Tasks.entity(plugin, player,
                        () -> plugin.getLanguageManager().sendActionBar(player, MessageKey.AFK_ZONE_TELEPORTED));
            }
        });
    }

    // ═══════════════ НАГРАДЫ ═══════════════

    private void tick() {
        MainConfig.AfkSection.ZoneSection zone = activeZone();
        if (zone == null) {
            return;
        }
        AfkManager afkManager = plugin.getAfkManager();
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (!afkManager.isAfk(player)) {
                UUID playerId = player.getUniqueId();
                inZone.remove(playerId);
                eligibleSeconds.remove(playerId);
                continue;
            }
            Tasks.entity(plugin, player, () -> updatePlayer(player, zone));
        }
    }

    private MainConfig.AfkSection.@Nullable ZoneSection activeZone() {
        MainConfig.AfkSection.ZoneSection zone = plugin.getMainConfig().afk.zone;
        if (!zone.enabled && !zone.reward.enabled) {
            return null;
        }
        if (zone.reward.enabled && zone.reward.requireZone && !zone.enabled) {
            return null;
        }
        return zone;
    }

    /** Вызывается в регионе игрока. */
    private void updatePlayer(Player player, MainConfig.AfkSection.ZoneSection zone) {
        if (!plugin.getAfkManager().isAfk(player)) {
            return;
        }
        UUID playerId = player.getUniqueId();
        boolean inside = insideZone(zone, player.getLocation());
        if (inside) {
            inZone.add(playerId);
        } else {
            inZone.remove(playerId);
        }

        if (!zone.reward.enabled || (zone.reward.requireZone && !inside)) {
            eligibleSeconds.remove(playerId);
            return;
        }
        if (!canUseZone(player, zone) || zone.reward.commands.isEmpty()) {
            return;
        }

        int seconds = eligibleSeconds.merge(playerId, 1, Integer::sum);
        if (seconds >= zone.reward.intervalSeconds) {
            eligibleSeconds.put(playerId, 0);
            grantReward(player, zone);
        }
    }

    private void grantReward(Player player, MainConfig.AfkSection.ZoneSection zone) {
        List<String> commands = new ArrayList<>(zone.reward.commands.size());
        for (String raw : zone.reward.commands) {
            commands.add(raw.replace("%player%", player.getName()));
        }

        DncAfkRewardEvent event = new DncAfkRewardEvent(player, commands);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled() || event.getCommands().isEmpty()) {
            return;
        }

        List<String> toRun = List.copyOf(event.getCommands());
        Tasks.global(plugin, () -> {
            for (String command : toRun) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
            }
        });

        if (zone.reward.message) {
            plugin.getLanguageManager().sendActionBar(player, MessageKey.AFK_ZONE_REWARD);
        }
    }

    // ═══════════════ ГЕОМЕТРИЯ ═══════════════

    private static boolean canUseZone(Player player, MainConfig.AfkSection.ZoneSection zone) {
        return zone.permission.isBlank() || player.hasPermission(zone.permission);
    }

    /** Находится ли точка внутри радиуса AFK-зоны. */
    public static boolean insideZone(MainConfig.AfkSection.ZoneSection zone, Location location) {
        if (location.getWorld() == null || zone.world.isBlank()
                || !location.getWorld().getName().equals(zone.world)) {
            return false;
        }
        double dx = location.getX() - zone.x;
        double dy = location.getY() - zone.y;
        double dz = location.getZ() - zone.z;
        return dx * dx + dy * dy + dz * dz <= zone.radius * zone.radius;
    }
}
