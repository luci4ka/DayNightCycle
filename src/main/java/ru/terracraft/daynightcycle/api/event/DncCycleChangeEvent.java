package ru.terracraft.daynightcycle.api.event;

import org.bukkit.World;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jspecify.annotations.Nullable;

/**
 * Вызывается после изменения длительности дня/ночи (команда /dnc set).
 */
public final class DncCycleChangeEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final @Nullable World world;
    private final int dayMinutes;
    private final int nightMinutes;

    public DncCycleChangeEvent(@Nullable World world, int dayMinutes, int nightMinutes) {
        this.world = world;
        this.dayMinutes = dayMinutes;
        this.nightMinutes = nightMinutes;
    }

    /** Мир, для которого изменились настройки, или null для глобальных значений. */
    public @Nullable World getWorld() {
        return world;
    }

    public int getDayMinutes() {
        return dayMinutes;
    }

    public int getNightMinutes() {
        return nightMinutes;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
