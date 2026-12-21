package ru.terracraft.daynightcycle.command;

import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import ru.terracraft.daynightcycle.DayNightCyclePlugin;

import java.util.List;

/**
 * Регистрирует команды плагина через Brigadier (Paper lifecycle API).
 */
public final class CommandRegistrar {

    private final DayNightCyclePlugin plugin;

    public CommandRegistrar(DayNightCyclePlugin plugin) {
        this.plugin = plugin;
    }

    /** Подключает обработчик {@link LifecycleEvents#COMMANDS}. */
    public void registerLifecycle() {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            Commands commands = event.registrar();
            DncCommand dnc = new DncCommand(plugin);

            commands.register(dnc.build(), "Manage the day/night cycle", List.of("dnc"));
            commands.register(dnc.buildTime(), "Show in-game world time", List.of("dtime"));
            commands.register(new AfkCommand(plugin).build(), "Toggle AFK status");

            plugin.getLogger().info("Зарегистрированы команды: /daynightcycle (/dnc), /dtime, /afk");
        });
    }
}
