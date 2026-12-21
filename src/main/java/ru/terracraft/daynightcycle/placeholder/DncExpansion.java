package ru.terracraft.daynightcycle.placeholder;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;
import ru.terracraft.daynightcycle.DayNightCyclePlugin;
import ru.terracraft.daynightcycle.cycle.TimeUtil;
import ru.terracraft.daynightcycle.sleep.SleepManager;

import java.util.Locale;

/**
 * Плейсхолдеры PlaceholderAPI: {@code %dnc_afk%}, {@code %dnc_afk_prefix%},
 * {@code %dnc_time%}, {@code %dnc_ticks%}, {@code %dnc_world%}.
 * <p>
 * Время берётся из потокобезопасного снимка {@link ru.terracraft.daynightcycle.cycle.TimeController},
 * поэтому запросы из асинхронных плагинов (TAB, scoreboard) безопасны и на Folia.
 */
public final class DncExpansion extends PlaceholderExpansion {

    private static final String IDENTIFIER = "dnc";
    private static final String AUTHOR = "TerraCraft";
    private static final SleepManager.SleepSnapshot EMPTY_SNAPSHOT = new SleepManager.SleepSnapshot(0, 0);

    private final DayNightCyclePlugin plugin;
    private final LegacyComponentSerializer legacy = LegacyComponentSerializer.legacySection();

    public DncExpansion(DayNightCyclePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return IDENTIFIER;
    }

    @Override
    public @NotNull String getAuthor() {
        return AUTHOR;
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onRequest(@Nullable OfflinePlayer offline, @NotNull String params) {
        if (offline == null || !offline.isOnline()) {
            return "";
        }
        Player player = offline.getPlayer();
        if (player == null) {
            return "";
        }

        return switch (params.toLowerCase(Locale.ROOT)) {
            case "afk" -> plugin.getAfkManager().isAfk(player)
                    ? plugin.getMainConfig().afk.display.text : "";
            case "afk_prefix" -> plugin.getAfkManager().isAfk(player)
                    ? plugin.getMainConfig().afk.display.text + " " : "";
            case "afk_time" -> TimeUtil.formatClock(plugin.getAfkManager().afkMillis(player));
            case "time" -> TimeUtil.toTime24(ticks(player));
            case "ticks" -> Long.toString(ticks(player));
            case "sleeping" -> Integer.toString(sleepSnapshot(player).sleeping());
            case "required" -> Integer.toString(sleepSnapshot(player).required());
            case "zone" -> plugin.getAfkManager().zone().isInZone(player) ? "yes" : "no";
            case "world" -> legacy.serialize(plugin.getLanguageManager().worldLabel(player, world(player)));
            default -> null;
        };
    }

    private SleepManager.SleepSnapshot sleepSnapshot(Player player) {
        SleepManager.SleepSnapshot snapshot = plugin.getSleepManager().snapshot(world(player));
        return snapshot != null ? snapshot : EMPTY_SNAPSHOT;
    }

    private long ticks(Player player) {
        return plugin.getTimeController().cachedTime(world(player));
    }

    private World world(Player player) {
        return player.getWorld();
    }
}
