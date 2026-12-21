package ru.terracraft.daynightcycle.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import ru.terracraft.daynightcycle.DayNightCyclePlugin;
import ru.terracraft.daynightcycle.lang.MessageKey;
import ru.terracraft.daynightcycle.platform.Permissions;

/**
 * Команда {@code /afk} — ручное переключение AFK-статуса.
 */
public final class AfkCommand {

    private final DayNightCyclePlugin plugin;

    public AfkCommand(DayNightCyclePlugin plugin) {
        this.plugin = plugin;
    }

    public LiteralCommandNode<CommandSourceStack> build() {
        return Commands.literal("afk")
                .requires(source -> source.getSender().hasPermission(Permissions.AFK))
                .executes(ctx -> {
                    CommandSender sender = ctx.getSource().getSender();
                    if (!(sender instanceof Player player)) {
                        plugin.getLanguageManager().send(sender, MessageKey.ERROR_PLAYER_ONLY);
                        return 0;
                    }
                    plugin.getAfkManager().toggleAfk(player);
                    return Command.SINGLE_SUCCESS;
                })
                .build();
    }
}
