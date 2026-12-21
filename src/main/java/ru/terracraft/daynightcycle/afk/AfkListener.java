package ru.terracraft.daynightcycle.afk;

import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.vehicle.VehicleMoveEvent;
import org.bukkit.inventory.EquipmentSlot;
import ru.terracraft.daynightcycle.DayNightCyclePlugin;
import ru.terracraft.daynightcycle.lang.MessageKey;

import java.util.regex.Pattern;

/**
 * Слушает активность игрока и сообщает о ней {@link AfkManager}.
 */
public final class AfkListener implements Listener {

    /** Команда /afk не должна снимать AFK-статус (иначе переключатель не работает). */
    private static final Pattern AFK_COMMAND = Pattern.compile("^/(\\w+:)?afk(\\s.*)?$", Pattern.CASE_INSENSITIVE);
    /** Минимальный поворот камеры, считающийся активностью (градусы). */
    private static final double LOOK_THRESHOLD = 1.0;
    /** Минимальное смещение по вертикали, считающееся движением (блоки). */
    private static final double VERTICAL_THRESHOLD = 0.5;

    private final DayNightCyclePlugin plugin;

    public AfkListener(DayNightCyclePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!plugin.getMainConfig().afk.resetOnMove) {
            return;
        }
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) {
            return;
        }

        if (plugin.getMainConfig().afk.smartMovement) {
            if (isSameSpot(from, to)) {
                return;
            }
        } else if (from.equals(to)) {
            return;
        }
        plugin.getAfkManager().updateActivity(event.getPlayer());
    }

    private static boolean isSameSpot(Location from, Location to) {
        boolean sameBlock = from.getBlockX() == to.getBlockX()
                && from.getBlockZ() == to.getBlockZ()
                && Math.abs(from.getY() - to.getY()) < VERTICAL_THRESHOLD;
        boolean sameLook = angleDiff(from.getYaw(), to.getYaw()) < LOOK_THRESHOLD
                && angleDiff(from.getPitch(), to.getPitch()) < LOOK_THRESHOLD;
        return sameBlock && sameLook;
    }

    private static double angleDiff(double a, double b) {
        return Math.abs((a - b + 540.0) % 360.0 - 180.0);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onVehicleMove(VehicleMoveEvent event) {
        if (!plugin.getMainConfig().afk.resetOnMove) {
            return;
        }
        for (Entity passenger : event.getVehicle().getPassengers()) {
            if (passenger instanceof Player player) {
                plugin.getAfkManager().updateActivity(player);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        if (!plugin.getMainConfig().afk.resetOnChat) {
            return;
        }
        // updateActivity потокобезопасен — планировщик не нужен.
        plugin.getAfkManager().updateActivity(event.getPlayer());
    }

    /** Добавляет пометку AFK к нику в чате (если включено в конфиге). */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onChatSuffix(AsyncChatEvent event) {
        if (!plugin.getMainConfig().afk.chatSuffix) {
            return;
        }
        Player player = event.getPlayer();
        if (!plugin.getAfkManager().isAfk(player)) {
            return;
        }
        ChatRenderer original = event.renderer();
        Component suffix = plugin.getLanguageManager().render(MessageKey.AFK_CHAT_SUFFIX, player);
        event.renderer((source, sourceDisplayName, message, viewer) -> original.render(
                source, sourceDisplayName.append(Component.space()).append(suffix), message, viewer));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        if (!plugin.getMainConfig().afk.resetOnChat) {
            return;
        }
        if (AFK_COMMAND.matcher(event.getMessage()).matches()) {
            return;
        }
        plugin.getAfkManager().updateActivity(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (!plugin.getMainConfig().afk.resetOnInteract) {
            return;
        }
        if (event.getAction() == Action.PHYSICAL || event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        plugin.getAfkManager().updateActivity(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (!plugin.getMainConfig().afk.resetOnInteract) {
            return;
        }
        plugin.getAfkManager().updateActivity(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!plugin.getMainConfig().afk.resetOnInteract) {
            return;
        }
        if (event.getWhoClicked() instanceof Player player) {
            plugin.getAfkManager().updateActivity(player);
        }
    }
}
