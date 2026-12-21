package ru.terracraft.daynightcycle.api.event;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.List;

/**
 * Вызывается перед выдачей награды за AFK.
 * Список команд можно изменить, а событие — отменить.
 */
public final class DncAfkRewardEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final List<String> commands;
    private boolean cancelled;

    public DncAfkRewardEvent(Player player, List<String> commands) {
        this.player = player;
        this.commands = commands;
    }

    public Player getPlayer() {
        return player;
    }

    /** Изменяемый список команд, которые будут выполнены от имени консоли. */
    public List<String> getCommands() {
        return commands;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
