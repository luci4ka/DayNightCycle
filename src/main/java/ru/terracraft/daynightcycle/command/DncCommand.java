package ru.terracraft.daynightcycle.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;
import ru.terracraft.daynightcycle.DayNightCyclePlugin;
import ru.terracraft.daynightcycle.api.event.DncCycleChangeEvent;
import ru.terracraft.daynightcycle.config.MainConfig;
import ru.terracraft.daynightcycle.cycle.TimeUtil;
import ru.terracraft.daynightcycle.lang.LanguageManager;
import ru.terracraft.daynightcycle.lang.MessageKey;
import ru.terracraft.daynightcycle.platform.Permissions;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Команды {@code /daynightcycle} (алиас {@code /dnc}) и {@code /dtime}.
 * Регистрация — через Brigadier (Paper lifecycle API), без внешних библиотек.
 */
public final class DncCommand {

    private static final String MINUTES_ARG = "minutes";
    private static final String NAME_ARG = "name";
    private static final String LANG_ARG = "lang";
    private static final int MIN_MINUTES = 1;
    private static final int MAX_MINUTES = 1440;
    private static final Pattern NAME_PATTERN = Pattern.compile("^[A-Za-z0-9_.]{3,17}$");

    private final DayNightCyclePlugin plugin;

    public DncCommand(DayNightCyclePlugin plugin) {
        this.plugin = plugin;
    }

    /** Корневая команда /daynightcycle (+ алиас /dnc задаётся при регистрации). */
    public LiteralCommandNode<CommandSourceStack> build() {
        return Commands.literal("daynightcycle")
                .executes(ctx -> {
                    sendInfo(ctx.getSource());
                    return Command.SINGLE_SUCCESS;
                })
                .then(Commands.literal("info")
                        .requires(permission(Permissions.COMMAND_INFO))
                        .executes(ctx -> {
                            sendInfo(ctx.getSource());
                            return Command.SINGLE_SUCCESS;
                        }))
                .then(Commands.literal("status")
                        .requires(permission(Permissions.COMMAND_STATUS))
                        .executes(ctx -> {
                            sendStatus(ctx.getSource());
                            return Command.SINGLE_SUCCESS;
                        }))
                .then(Commands.literal("time")
                        .requires(permission(Permissions.COMMAND_TIME))
                        .executes(this::executeTime))
                .then(Commands.literal("reload")
                        .requires(permission(Permissions.COMMAND_RELOAD))
                        .executes(this::executeReload))
                .then(Commands.literal("set")
                        .requires(permission(Permissions.COMMAND_SET))
                        .then(Commands.literal("day")
                                .then(Commands.argument(MINUTES_ARG, IntegerArgumentType.integer(MIN_MINUTES, MAX_MINUTES))
                                        .executes(ctx -> setDuration(ctx, true))))
                        .then(Commands.literal("night")
                                .then(Commands.argument(MINUTES_ARG, IntegerArgumentType.integer(MIN_MINUTES, MAX_MINUTES))
                                        .executes(ctx -> setDuration(ctx, false)))))
                .then(Commands.literal("freeze")
                        .requires(permission(Permissions.COMMAND_FREEZE))
                        .executes(ctx -> setFrozen(ctx, !plugin.getTimeController().isFrozen()))
                        .then(Commands.literal("on")
                                .executes(ctx -> setFrozen(ctx, true)))
                        .then(Commands.literal("off")
                                .executes(ctx -> setFrozen(ctx, false))))
                .then(Commands.literal("worlds")
                        .requires(permission(Permissions.COMMAND_STATUS))
                        .executes(ctx -> {
                            sendWorlds(ctx.getSource());
                            return Command.SINGLE_SUCCESS;
                        }))
                .then(Commands.literal("lang")
                        .requires(permission(Permissions.COMMAND_LANG))
                        .executes(this::showLanguage)
                        .then(Commands.literal("reset")
                                .executes(this::resetLanguage))
                        .then(Commands.argument(LANG_ARG, StringArgumentType.word())
                                .suggests(this::suggestLanguages)
                                .executes(this::setLanguage)))
                .then(Commands.literal("zone")
                        .requires(permission(Permissions.COMMAND_ZONE))
                        .executes(ctx -> {
                            sendZoneInfo(ctx.getSource());
                            return Command.SINGLE_SUCCESS;
                        })
                        .then(Commands.literal("info")
                                .executes(ctx -> {
                                    sendZoneInfo(ctx.getSource());
                                    return Command.SINGLE_SUCCESS;
                                }))
                        .then(Commands.literal("set")
                                .executes(this::setZone))
                        .then(Commands.literal("clear")
                                .executes(this::clearZone)))
                .then(Commands.literal("debug")
                        .requires(permission(Permissions.COMMAND_DEBUG))
                        .executes(ctx -> {
                            sendDebug(ctx.getSource());
                            return Command.SINGLE_SUCCESS;
                        }))
                .then(Commands.literal("sleeplist")
                        .requires(permission(Permissions.COMMAND_SLEEPLIST_VIEW))
                        .executes(this::executeSleepList)
                        .then(Commands.literal("add")
                                .requires(permission(Permissions.COMMAND_SLEEPLIST))
                                .then(Commands.argument(NAME_ARG, StringArgumentType.word())
                                        .suggests(this::suggestOnlinePlayers)
                                        .executes(ctx -> modifySleepList(ctx, true))))
                        .then(Commands.literal("remove")
                                .requires(permission(Permissions.COMMAND_SLEEPLIST))
                                .then(Commands.argument(NAME_ARG, StringArgumentType.word())
                                        .suggests(this::suggestSleepList)
                                        .executes(ctx -> modifySleepList(ctx, false)))))
                .build();
    }

    /** Отдельная команда /dtime — то же, что /dnc time. */
    public LiteralCommandNode<CommandSourceStack> buildTime() {
        return Commands.literal("dtime")
                .requires(permission(Permissions.COMMAND_TIME))
                .executes(this::executeTime)
                .build();
    }

    // ═══════════════ ОБРАБОТЧИКИ ═══════════════

    private int executeTime(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        LanguageManager lang = plugin.getLanguageManager();

        if (sender instanceof Player player) {
            lang.sendTime(sender, player.getWorld());
        } else {
            for (World world : plugin.getServer().getWorlds()) {
                lang.sendTime(sender, world);
            }
        }
        return Command.SINGLE_SUCCESS;
    }

    private int executeReload(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        LanguageManager lang = plugin.getLanguageManager();

        String error = plugin.reloadAll();
        if (error == null) {
            lang.send(sender, MessageKey.COMMAND_RELOAD_SUCCESS);
            return Command.SINGLE_SUCCESS;
        }
        lang.send(sender, MessageKey.COMMAND_RELOAD_ERROR, Placeholder.unparsed("error", error));
        return 0;
    }

    private int setDuration(CommandContext<CommandSourceStack> ctx, boolean day) {
        CommandSender sender = ctx.getSource().getSender();
        int minutes = IntegerArgumentType.getInteger(ctx, MINUTES_ARG);

        MainConfig.CycleSection cycle = plugin.getMainConfig().cycle;
        if (day) {
            cycle.dayMinutes = minutes;
        } else {
            cycle.nightMinutes = minutes;
        }
        plugin.getConfigLoader().saveConfig();
        plugin.getTimeController().reload();
        Bukkit.getPluginManager().callEvent(new DncCycleChangeEvent(null, cycle.dayMinutes, cycle.nightMinutes));

        plugin.getLanguageManager().send(sender, MessageKey.CYCLE_SET_SUCCESS,
                Placeholder.unparsed("day", Integer.toString(cycle.dayMinutes)),
                Placeholder.unparsed("night", Integer.toString(cycle.nightMinutes)));
        return Command.SINGLE_SUCCESS;
    }

    private int setFrozen(CommandContext<CommandSourceStack> ctx, boolean frozen) {
        CommandSender sender = ctx.getSource().getSender();
        plugin.getTimeController().setFrozen(frozen);
        plugin.getLanguageManager().send(sender, frozen ? MessageKey.CYCLE_FROZEN : MessageKey.CYCLE_UNFROZEN);
        return Command.SINGLE_SUCCESS;
    }

    // ─── Мир: /dnc lang ───

    private int showLanguage(CommandContext<CommandSourceStack> ctx) {
        Player player = requirePlayer(ctx.getSource());
        if (player == null) {
            return 0;
        }
        LanguageManager lang = plugin.getLanguageManager();
        lang.send(player, MessageKey.COMMAND_LANG_CURRENT,
                Placeholder.unparsed("lang", lang.getPlayerLocale(player)));
        lang.send(player, MessageKey.COMMAND_LANG_LIST,
                Placeholder.unparsed("list", String.join(", ", lang.getAvailableLanguages())));
        return Command.SINGLE_SUCCESS;
    }

    private int setLanguage(CommandContext<CommandSourceStack> ctx) {
        Player player = requirePlayer(ctx.getSource());
        if (player == null) {
            return 0;
        }
        LanguageManager lang = plugin.getLanguageManager();
        String code = StringArgumentType.getString(ctx, LANG_ARG);

        if (!lang.setPlayerLanguage(player, code)) {
            lang.send(player, MessageKey.COMMAND_LANG_UNKNOWN,
                    Placeholder.unparsed("lang", code),
                    Placeholder.unparsed("list", String.join(", ", lang.getAvailableLanguages())));
            return 0;
        }
        lang.send(player, MessageKey.COMMAND_LANG_SUCCESS, Placeholder.unparsed("lang", code.toLowerCase(Locale.ROOT)));
        return Command.SINGLE_SUCCESS;
    }

    private int resetLanguage(CommandContext<CommandSourceStack> ctx) {
        Player player = requirePlayer(ctx.getSource());
        if (player == null) {
            return 0;
        }
        plugin.getLanguageManager().resetPlayerLanguage(player);
        plugin.getLanguageManager().send(player, MessageKey.COMMAND_LANG_RESET);
        return Command.SINGLE_SUCCESS;
    }

    // ─── AFK-зона: /dnc zone ───

    private int setZone(CommandContext<CommandSourceStack> ctx) {
        Player player = requirePlayer(ctx.getSource());
        if (player == null) {
            return 0;
        }
        Location location = player.getLocation();
        World world = player.getWorld();

        MainConfig.AfkSection.ZoneSection zone = plugin.getMainConfig().afk.zone;
        zone.enabled = true;
        zone.world = world.getName();
        zone.x = location.getX();
        zone.y = location.getY();
        zone.z = location.getZ();
        zone.yaw = location.getYaw();
        zone.pitch = location.getPitch();
        plugin.getConfigLoader().saveConfig();

        LanguageManager lang = plugin.getLanguageManager();
        lang.send(player, MessageKey.COMMAND_ZONE_SET,
                Placeholder.unparsed("world", world.getName()),
                Placeholder.unparsed("x", formatCoordinate(zone.x)),
                Placeholder.unparsed("y", formatCoordinate(zone.y)),
                Placeholder.unparsed("z", formatCoordinate(zone.z)),
                Placeholder.unparsed("radius", formatCoordinate(zone.radius)));
        return Command.SINGLE_SUCCESS;
    }

    private int clearZone(CommandContext<CommandSourceStack> ctx) {
        MainConfig.AfkSection.ZoneSection zone = plugin.getMainConfig().afk.zone;
        zone.enabled = false;
        zone.world = "";
        plugin.getConfigLoader().saveConfig();
        plugin.getLanguageManager().send(ctx.getSource().getSender(), MessageKey.COMMAND_ZONE_CLEARED);
        return Command.SINGLE_SUCCESS;
    }

    private void sendZoneInfo(CommandSourceStack source) {
        CommandSender sender = source.getSender();
        LanguageManager lang = plugin.getLanguageManager();
        Player viewer = viewer(sender);
        MainConfig.AfkSection.ZoneSection zone = plugin.getMainConfig().afk.zone;

        if (!zone.enabled || zone.world.isBlank()) {
            lang.send(sender, MessageKey.COMMAND_ZONE_INFO_DISABLED);
            return;
        }
        MessageKey rewardKey = zone.reward.enabled ? MessageKey.STATE_ENABLED : MessageKey.STATE_DISABLED;
        lang.send(sender, MessageKey.COMMAND_ZONE_INFO,
                Placeholder.unparsed("world", zone.world),
                Placeholder.unparsed("x", formatCoordinate(zone.x)),
                Placeholder.unparsed("y", formatCoordinate(zone.y)),
                Placeholder.unparsed("z", formatCoordinate(zone.z)),
                Placeholder.unparsed("radius", formatCoordinate(zone.radius)),
                Placeholder.component("reward", lang.render(rewardKey, viewer)));
    }

    private static String formatCoordinate(double value) {
        return "%.1f".formatted(value);
    }

    // ─── Список спящих ───

    private int executeSleepList(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        LanguageManager lang = plugin.getLanguageManager();
        Player viewer = viewer(sender);
        boolean canEdit = sender.hasPermission(Permissions.COMMAND_SLEEPLIST);
        List<String> players = plugin.getSleepList().players;

        lang.send(sender, MessageKey.SLEEPLIST_HEADER, Placeholder.unparsed("count", Integer.toString(players.size())));
        for (String name : players) {
            TagResolver removePlaceholder = canEdit
                    ? Placeholder.component("remove", removeButton(lang, viewer, name))
                    : Placeholder.component("remove", Component.empty());
            lang.send(sender, MessageKey.SLEEPLIST_ENTRY,
                    Placeholder.unparsed("name", name), removePlaceholder);
        }
        return Command.SINGLE_SUCCESS;
    }

    private Component removeButton(LanguageManager lang, @Nullable Player viewer, String name) {
        return lang.render(MessageKey.SLEEPLIST_REMOVE_BUTTON, viewer)
                .clickEvent(ClickEvent.runCommand("/dnc sleeplist remove " + name))
                .hoverEvent(HoverEvent.showText(lang.render(MessageKey.SLEEPLIST_REMOVE_HOVER, viewer,
                        Placeholder.unparsed("name", name))));
    }

    private int modifySleepList(CommandContext<CommandSourceStack> ctx, boolean add) {
        CommandSender sender = ctx.getSource().getSender();
        LanguageManager lang = plugin.getLanguageManager();
        String name = StringArgumentType.getString(ctx, NAME_ARG);
        TagResolver placeholder = Placeholder.unparsed("name", name);

        if (!NAME_PATTERN.matcher(name).matches()) {
            lang.send(sender, MessageKey.SLEEPLIST_INVALID_NAME, placeholder);
            return 0;
        }

        List<String> players = plugin.getSleepList().players;
        if (add) {
            if (players.stream().noneMatch(existing -> existing.equalsIgnoreCase(name))) {
                players.add(name);
                plugin.getConfigLoader().saveSleepList();
            }
            lang.send(sender, MessageKey.SLEEPLIST_ADDED, placeholder);
            return Command.SINGLE_SUCCESS;
        }

        if (players.removeIf(existing -> existing.equalsIgnoreCase(name))) {
            plugin.getConfigLoader().saveSleepList();
            lang.send(sender, MessageKey.SLEEPLIST_REMOVED, placeholder);
            return Command.SINGLE_SUCCESS;
        }
        lang.send(sender, MessageKey.SLEEPLIST_NOT_FOUND, placeholder);
        return 0;
    }

    // ═══════════════ ПОДСКАЗКИ ═══════════════

    private CompletableFuture<Suggestions> suggestOnlinePlayers(CommandContext<CommandSourceStack> ctx,
                                                               SuggestionsBuilder builder) {
        String input = builder.getRemainingLowerCase();
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            String name = player.getName();
            if (name.toLowerCase(Locale.ROOT).startsWith(input)) {
                builder.suggest(name);
            }
        }
        return builder.buildFuture();
    }

    private CompletableFuture<Suggestions> suggestSleepList(CommandContext<CommandSourceStack> ctx,
                                                           SuggestionsBuilder builder) {
        String input = builder.getRemainingLowerCase();
        for (String name : plugin.getSleepList().players) {
            if (name.toLowerCase(Locale.ROOT).startsWith(input)) {
                builder.suggest(name);
            }
        }
        return builder.buildFuture();
    }

    private CompletableFuture<Suggestions> suggestLanguages(CommandContext<CommandSourceStack> ctx,
                                                           SuggestionsBuilder builder) {
        String input = builder.getRemainingLowerCase();
        for (String code : plugin.getLanguageManager().getAvailableLanguages()) {
            if (code.startsWith(input)) {
                builder.suggest(code);
            }
        }
        return builder.buildFuture();
    }

    // ═══════════════ ВЫВОД ═══════════════

    private void sendStatus(CommandSourceStack source) {
        CommandSender sender = source.getSender();
        LanguageManager lang = plugin.getLanguageManager();
        Player viewer = viewer(sender);
        MainConfig cfg = plugin.getMainConfig();

        boolean frozen = plugin.getTimeController().isFrozen();
        MessageKey freezeKey = frozen ? MessageKey.STATE_YES : MessageKey.STATE_NO;

        lang.send(sender, MessageKey.COMMAND_STATUS_HEADER);
        lang.send(sender, MessageKey.COMMAND_STATUS_DAY,
                Placeholder.unparsed("day", Integer.toString(cfg.cycle.dayMinutes)));
        lang.send(sender, MessageKey.COMMAND_STATUS_NIGHT,
                Placeholder.unparsed("night", Integer.toString(cfg.cycle.nightMinutes)));
        lang.send(sender, MessageKey.COMMAND_STATUS_AFK_TIMEOUT,
                Placeholder.unparsed("timeout", Integer.toString(cfg.afk.timeoutMinutes)));
        lang.send(sender, MessageKey.COMMAND_STATUS_AFK_PLAYERS,
                Placeholder.unparsed("count", Integer.toString(plugin.getAfkManager().countAfk())));
        lang.send(sender, MessageKey.COMMAND_STATUS_FREEZE,
                Placeholder.component("state", lang.render(freezeKey, viewer)));
        lang.send(sender, MessageKey.COMMAND_STATUS_FOOTER);
    }

    private void sendWorlds(CommandSourceStack source) {
        CommandSender sender = source.getSender();
        LanguageManager lang = plugin.getLanguageManager();
        Player viewer = viewer(sender);
        var timeController = plugin.getTimeController();
        boolean frozen = timeController.isFrozen();

        lang.send(sender, MessageKey.COMMAND_WORLDS_HEADER);
        for (World world : plugin.getServer().getWorlds()) {
            long ticks = timeController.cachedTime(world);
            MessageKey managedKey = timeController.manages(world) ? MessageKey.STATE_YES : MessageKey.STATE_NO;
            MessageKey frozenKey = frozen ? MessageKey.STATE_YES : MessageKey.STATE_NO;

            lang.send(sender, MessageKey.COMMAND_WORLDS_ENTRY,
                    Placeholder.component("world", lang.worldLabel(viewer, world)),
                    Placeholder.unparsed("time", TimeUtil.toTime24(ticks)),
                    Placeholder.unparsed("ticks", Long.toString(ticks)));
            lang.send(sender, MessageKey.COMMAND_WORLDS_DETAILS,
                    Placeholder.component("managed", lang.render(managedKey, viewer)),
                    Placeholder.component("frozen", lang.render(frozenKey, viewer)),
                    Placeholder.unparsed("day", Integer.toString(timeController.dayMinutes(world))),
                    Placeholder.unparsed("night", Integer.toString(timeController.nightMinutes(world))));
        }
        lang.send(sender, MessageKey.COMMAND_WORLDS_FOOTER);
    }

    private void sendDebug(CommandSourceStack source) {
        CommandSender sender = source.getSender();
        LanguageManager lang = plugin.getLanguageManager();
        Player viewer = viewer(sender);
        var timeController = plugin.getTimeController();
        var afkManager = plugin.getAfkManager();
        MainConfig cfg = plugin.getMainConfig();

        lang.send(sender, MessageKey.COMMAND_DEBUG_HEADER);
        debugLine(sender, lang, viewer, "platform", plugin.isFolia() ? "Folia" : "Paper");
        debugLine(sender, lang, viewer, "server", Bukkit.getVersion());
        debugLine(sender, lang, viewer, "java", System.getProperty("java.version"));
        debugLine(sender, lang, viewer, "plugin", plugin.getPluginMeta().getVersion());
        debugLine(sender, lang, viewer, "worlds", Integer.toString(Bukkit.getWorlds().size()));
        debugLine(sender, lang, viewer, "frozen", Boolean.toString(timeController.isFrozen()));
        debugLine(sender, lang, viewer, "freezeAtTime", Integer.toString(cfg.cycle.freezeAtTime));
        debugLine(sender, lang, viewer, "cycle.events", Integer.toString(cfg.cycle.events.size()));
        debugLine(sender, lang, viewer, "afk.enabled", Boolean.toString(cfg.afk.enabled));
        debugLine(sender, lang, viewer, "afk.external", cfg.afk.external.enabled ? "on (" + cfg.afk.external.placeholder + ")" : "off");
        debugLine(sender, lang, viewer, "afk.count", Integer.toString(afkManager.countAfk()));
        debugLine(sender, lang, viewer, "zone.enabled", Boolean.toString(cfg.afk.zone.enabled));
        debugLine(sender, lang, viewer, "zone.world", cfg.afk.zone.world.isBlank() ? "-" : cfg.afk.zone.world);
        debugLine(sender, lang, viewer, "state.worlds", Integer.toString(plugin.getStateStorage().all().size()));

        if (viewer != null) {
            var snapshot = plugin.getSleepManager().snapshot(viewer.getWorld());
            String sleep = snapshot == null ? "0/0" : snapshot.sleeping() + "/" + snapshot.required();
            debugLine(sender, lang, viewer, "sleep(" + viewer.getWorld().getName() + ")", sleep);
            debugLine(sender, lang, viewer, "afk.zone.in", Boolean.toString(afkManager.zone().isInZone(viewer)));
            debugLine(sender, lang, viewer, "lang", lang.getPlayerLocale(viewer));
        }
        lang.send(sender, MessageKey.COMMAND_DEBUG_FOOTER);
    }

    private void debugLine(CommandSender sender, LanguageManager lang, @Nullable Player viewer, String key, String value) {
        lang.send(sender, MessageKey.COMMAND_DEBUG_LINE,
                Placeholder.unparsed("key", key), Placeholder.unparsed("value", value));
    }

    private void sendInfo(CommandSourceStack source) {
        CommandSender sender = source.getSender();
        if (!sender.hasPermission(Permissions.COMMAND_STATUS) && !sender.hasPermission(Permissions.COMMAND_INFO)) {
            plugin.getLanguageManager().send(sender, MessageKey.ERROR_NO_PERMISSION);
            return;
        }

        Player viewer = viewer(sender);
        LanguageManager lang = plugin.getLanguageManager();

        String version = plugin.getPluginMeta().getVersion();
        String authors = String.join(", ", plugin.getPluginMeta().getAuthors());
        String languages = String.join(", ", lang.getAvailableLanguages());

        boolean placeholderApi = plugin.getServer().getPluginManager().isPluginEnabled("PlaceholderAPI");
        boolean metrics = plugin.getMetrics() != null;

        lang.send(sender, MessageKey.COMMAND_INFO_HEADER);
        lang.send(sender, MessageKey.COMMAND_INFO_VERSION, Placeholder.unparsed("version", version));
        lang.send(sender, MessageKey.COMMAND_INFO_AUTHOR, Placeholder.unparsed("author", authors));
        lang.send(sender, MessageKey.COMMAND_INFO_LANGUAGES, Placeholder.unparsed("languages", languages));
        lang.send(sender, MessageKey.COMMAND_INFO_PAPI, statePlaceholder(lang, viewer, placeholderApi));
        lang.send(sender, MessageKey.COMMAND_INFO_BSTATS, statePlaceholder(lang, viewer, metrics));
        lang.send(sender, MessageKey.COMMAND_INFO_FOOTER);
    }

    private static TagResolver statePlaceholder(LanguageManager lang, @Nullable Player viewer, boolean enabled) {
        MessageKey key = enabled ? MessageKey.STATE_ENABLED : MessageKey.STATE_DISABLED;
        return Placeholder.component("state", lang.render(key, viewer));
    }

    private @Nullable Player requirePlayer(CommandSourceStack source) {
        if (source.getSender() instanceof Player player) {
            return player;
        }
        plugin.getLanguageManager().send(source.getSender(), MessageKey.ERROR_PLAYER_ONLY);
        return null;
    }

    private static @Nullable Player viewer(CommandSender sender) {
        return sender instanceof Player player ? player : null;
    }

    private static Predicate<CommandSourceStack> permission(String permission) {
        return source -> source.getSender().hasPermission(permission);
    }
}
