package ru.terracraft.daynightcycle.sleep;

import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerBedEnterEvent;
import org.bukkit.event.player.PlayerBedLeaveEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import ru.terracraft.daynightcycle.DayNightCyclePlugin;
import ru.terracraft.daynightcycle.platform.Tasks;

/**
 * Реакция на события сна: поход в кровать, выход из неё, выход игрока, смена мира.
 */
public final class SleepListener implements Listener {

    /** Задержка перед проверкой: инвентарь/состояние сна обновляются после события. */
    private static final long CHECK_DELAY_TICKS = 1L;

    private final DayNightCyclePlugin plugin;

    public SleepListener(DayNightCyclePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onBedEnter(PlayerBedEnterEvent event) {
        if (event.isCancelled() || !event.enterAction().canSleep().success()) {
            return;
        }
        scheduleCheck(event.getPlayer().getWorld());
    }

    @EventHandler
    public void onBedLeave(PlayerBedLeaveEvent event) {
        scheduleCheck(event.getPlayer().getWorld());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        World world = player.getWorld();

        plugin.getAfkManager().onQuit(player);
        plugin.getLanguageManager().invalidateLocale(player);
        scheduleCheck(world);
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        scheduleCheck(event.getFrom());
        scheduleCheck(event.getPlayer().getWorld());
    }

    private void scheduleCheck(World world) {
        Tasks.globalLater(plugin, CHECK_DELAY_TICKS, () -> plugin.getSleepManager().checkSleep(world));
    }
}
