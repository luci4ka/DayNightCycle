package ru.terracraft.daynightcycle.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jspecify.annotations.Nullable;
import ru.terracraft.daynightcycle.DayNightCyclePlugin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Хранилище исходных значений gamerules для «замороженных» миров.
 * Переживает краш сервера, запись атомарная: сначала в .tmp, потом переименование.
 */
public final class StateStorage {

    /** Исходные значения gamerules мира до включения плагина. */
    public record Original(boolean advanceTime, int sleepPercent) {
    }

    private static final String ROOT = "worlds";
    private static final String KEY_ADVANCE = "advance";
    private static final String KEY_SLEEP_PERCENT = "sleep-percent";

    private final DayNightCyclePlugin plugin;
    private final Path file;
    private final Path tmpFile;
    private final Map<UUID, Original> frozen = new ConcurrentHashMap<>();
    private final AtomicBoolean dirty = new AtomicBoolean(false);

    public StateStorage(DayNightCyclePlugin plugin) {
        this.plugin = plugin;
        this.file = plugin.getDataFolder().toPath().resolve("state.yml");
        this.tmpFile = file.resolveSibling("state.yml.tmp");
    }

    public void load() {
        frozen.clear();
        dirty.set(false);
        if (!Files.isRegularFile(file)) {
            return;
        }

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file.toFile());
        ConfigurationSection root = yaml.getConfigurationSection(ROOT);
        if (root == null) {
            return;
        }

        for (String key : root.getKeys(false)) {
            try {
                UUID worldId = UUID.fromString(key);
                boolean advance = root.getBoolean(key + "." + KEY_ADVANCE, true);
                int sleepPercent = root.getInt(key + "." + KEY_SLEEP_PERCENT, 100);
                frozen.put(worldId, new Original(advance, sleepPercent));
            } catch (IllegalArgumentException ignored) {
                plugin.getLogger().warning("state.yml: пропущен некорректный UUID мира: " + key);
            }
        }
        plugin.getLogger().info("Загружено состояние для " + frozen.size() + " замороженных миров.");
    }

    /** Пишет state.yml, если были изменения. */
    public void saveIfDirty() {
        if (!dirty.getAndSet(false)) {
            return;
        }

        YamlConfiguration yaml = new YamlConfiguration();
        yaml.options().setHeader(List.of("DayNightCycle — исходные gamerules миров"));
        for (Map.Entry<UUID, Original> entry : frozen.entrySet()) {
            String path = ROOT + "." + entry.getKey();
            yaml.set(path + "." + KEY_ADVANCE, entry.getValue().advanceTime());
            yaml.set(path + "." + KEY_SLEEP_PERCENT, entry.getValue().sleepPercent());
        }

        try {
            Files.writeString(tmpFile, yaml.saveToString(), StandardCharsets.UTF_8);
            try {
                Files.move(tmpFile, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(tmpFile, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            plugin.getLogger().warning("Не удалось сохранить state.yml: " + e.getMessage());
        }
    }

    public @Nullable Original get(UUID worldId) {
        return frozen.get(worldId);
    }

    public void put(UUID worldId, Original original) {
        if (!original.equals(frozen.put(worldId, original))) {
            dirty.set(true);
        }
    }

    public void remove(UUID worldId) {
        if (frozen.remove(worldId) != null) {
            dirty.set(true);
        }
    }

    public Map<UUID, Original> all() {
        return Map.copyOf(frozen);
    }
}
