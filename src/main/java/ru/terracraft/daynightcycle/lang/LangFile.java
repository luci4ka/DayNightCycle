package ru.terracraft.daynightcycle.lang;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jspecify.annotations.Nullable;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Один языковой файл: плоская карта «ключ → строка MiniMessage».
 */
public final class LangFile {

    private static final char BOM = '\uFEFF';

    private final Map<String, String> strings;
    private final String sourceName;

    private LangFile(Map<String, String> strings, String sourceName) {
        this.strings = strings;
        this.sourceName = sourceName;
    }

    public static LangFile load(Path file) throws IOException {
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return load(reader, file.getFileName().toString());
        }
    }

    public static LangFile load(InputStream stream, String sourceName) throws IOException {
        try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return load(reader, sourceName);
        }
    }

    public static LangFile load(Reader source, String sourceName) throws IOException {
        String content = readWithoutBom(source);

        YamlConfiguration config = new YamlConfiguration();
        config.options().parseComments(false);
        try {
            config.loadFromString(content);
        } catch (InvalidConfigurationException e) {
            throw new IOException("Некорректный YAML в " + sourceName + " (" + e.getMessage() + ")", e);
        }

        Map<String, String> map = new LinkedHashMap<>();
        for (String key : config.getKeys(true)) {
            if (config.get(key) instanceof String value) {
                map.put(key, value);
            }
        }
        return new LangFile(Collections.unmodifiableMap(map), sourceName);
    }

    private static String readWithoutBom(Reader source) throws IOException {
        StringBuilder content = new StringBuilder();
        BufferedReader reader = source instanceof BufferedReader buffered ? buffered : new BufferedReader(source);
        int first = reader.read();
        if (first != -1 && first != BOM) {
            content.append((char) first);
        }
        char[] buffer = new char[4096];
        int read;
        while ((read = reader.read(buffer)) != -1) {
            content.append(buffer, 0, read);
        }
        return content.toString();
    }

    public @Nullable String getString(String path) {
        return strings.get(path);
    }

    public Map<String, String> getAll() {
        return strings;
    }

    public String sourceName() {
        return sourceName;
    }

    public int size() {
        return strings.size();
    }
}
