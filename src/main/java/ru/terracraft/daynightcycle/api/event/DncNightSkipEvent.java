package ru.terracraft.daynightcycle.api.event;

import org.bukkit.World;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Вызывается перед пропуском ночи. Если событие отменено — ночь не пропускается.
 */
public final class DncNightSkipEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final World world;
    private final int sleeping;
    private final int required;
    private boolean cancelled;

    public DncNightSkipEvent(World world, int sleeping, int required) {
        this.world = world;
        this.sleeping = sleeping;
        this.required = required;
    }

    public World getWorld() {
        return world;
    }

    public int getSleeping() {
        return sleeping;
    }

    public int getRequired() {
        return required;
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
