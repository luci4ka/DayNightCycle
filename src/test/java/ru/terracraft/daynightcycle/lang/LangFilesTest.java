package ru.terracraft.daynightcycle.lang;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Проверяет, что все языковые файлы:
 * <ul>
 *   <li>содержат все ключи из {@link MessageKey} и не содержат лишних;</li>
 *   <li>корректно разбираются MiniMessage и не оставляют «висячих» тегов.</li>
 * </ul>
 */
class LangFilesTest {

    private static final Path LANG_DIR = Path.of("src", "main", "resources", "lang");
    private static final List<String> BUNDLED = List.of("ru_ru", "en_us", "es_es", "zh_cn");
    private static final Pattern ENTRY = Pattern.compile("^([A-Za-z0-9_.\\-]+):\\s+\"(.*)\"\\s*$");
    private static final List<String> PLACEHOLDERS = List.of(
            "day", "night", "timeout", "count", "sleeping", "required", "name", "time", "ticks",
            "world", "version", "author", "languages", "error", "state", "lang", "list", "x", "y", "z",
            "radius", "reward", "managed", "frozen", "key", "value", "remove", "player");

    @Test
    void allLanguagesHaveSameKeysAsMessageKeyEnum() throws IOException {
        List<String> expected = new ArrayList<>();
        expected.add("prefix");
        for (MessageKey key : MessageKey.values()) {
            expected.add(key.path());
        }

        for (String code : BUNDLED) {
            Map<String, String> entries = read(code);
            List<String> missing = expected.stream().filter(key -> !entries.containsKey(key)).toList();
            List<String> extra = entries.keySet().stream().filter(key -> !expected.contains(key)).toList();
            assertTrue(missing.isEmpty(), code + ": нет ключей " + missing);
            assertTrue(extra.isEmpty(), code + ": лишние ключи " + extra);
        }
    }

    @Test
    void allMessagesParseAsMiniMessageWithoutLeftoverTags() throws IOException {
        MiniMessage miniMessage = MiniMessage.miniMessage();

        for (String code : BUNDLED) {
            Map<String, String> entries = read(code);
            for (Map.Entry<String, String> entry : entries.entrySet()) {
                if (entry.getKey().equals("prefix")) {
                    miniMessage.deserialize(entry.getValue());
                    continue;
                }
                Component component = miniMessage.deserialize(entry.getValue(), resolvers());
                String plain = PlainTextComponentSerializer.plainText().serialize(component);
                assertFalse(plain.contains("<") || plain.contains(">"),
                        code + "." + entry.getKey() + " оставил неразобранный тег: " + plain);
            }
        }
    }

    private static TagResolver resolvers() {
        List<TagResolver> resolvers = new ArrayList<>();
        for (String placeholder : PLACEHOLDERS) {
            resolvers.add(Placeholder.unparsed(placeholder, placeholder));
        }
        resolvers.add(TagResolver.resolver("prefix", Tag.inserting(Component.text("DayNightCycle |"))));
        return TagResolver.resolver(resolvers);
    }

    private static Map<String, String> read(String code) throws IOException {
        Map<String, String> result = new LinkedHashMap<>();
        List<String> lines = Files.readAllLines(LANG_DIR.resolve(code + ".yml"), StandardCharsets.UTF_8);
        for (String line : lines) {
            String trimmed = line.strip();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            Matcher matcher = ENTRY.matcher(line);
            assertTrue(matcher.matches(), code + ".yml: некорректная строка: " + line);
            result.put(matcher.group(1), matcher.group(2));
        }
        return result;
    }
}
