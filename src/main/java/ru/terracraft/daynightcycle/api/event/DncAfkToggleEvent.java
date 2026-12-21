package ru.terracraft.daynightcycle.api.event;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Вызывается при смене AFK-статуса игрока.
 * Отмена события запрещает смену статуса.
 */
public final class DncAfkToggleEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final boolean newState;
    private final boolean manual;
    private boolean cancelled;

    public DncAfkToggleEvent(Player player, boolean newState, boolean manual) {
        this.player = player;
        this.newState = newState;
        this.manual = manual;
    }

    public Player getPlayer() {
        return player;
    }

    /** Новый статус: true — игрок становится AFK, false — выходит из AFK. */
    public boolean getNewState() {
        return newState;
    }

    /** true, если переключение сделано командой /afk, false — автоматически. */
    public boolean isManual() {
        return manual;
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
