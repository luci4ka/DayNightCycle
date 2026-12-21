package ru.terracraft.daynightcycle.lang;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;
import ru.terracraft.daynightcycle.DayNightCyclePlugin;
import ru.terracraft.daynightcycle.cycle.TimeUtil;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * Локализация плагина: YAML-файлы с сообщениями в формате MiniMessage.
 * <p>
 * Текст сообщений может содержать плейсхолдеры MiniMessage
 * ({@code <day>}, {@code <time>}, {@code <player>}) и тег {@code <prefix>}.
 * Значения плейсхолдеров экранируются и не интерпретируются как разметка.
 */
public final class LanguageManager {

    private static final String DEFAULT_LANGUAGE = "ru_ru";
    private static final String LANG_EXTENSION = ".yml";
    private static final String LANG_FOLDER = "lang";
    private static final String PREFIX_TAG = "prefix";
    private static final String PREFIX_KEY = "prefix";

    /** Языки, которые поставляются вместе с плагином. */
    private static final List<String> BUNDLED_LANGUAGES = List.of("ru_ru", "en_us", "es_es", "zh_cn");

    private final DayNightCyclePlugin plugin;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();
    private final Map<UUID, String> localeCache = new ConcurrentHashMap<>();
    private final Map<String, TagResolver> prefixCache = new ConcurrentHashMap<>();

    private volatile Map<String, LangFile> languages = Map.of();
    private volatile String currentLanguage;
    private volatile @Nullable LangFile bundledDefault;

    public LanguageManager(DayNightCyclePlugin plugin, @Nullable String initialLanguage) {
        this.plugin = plugin;
        this.currentLanguage = normalizeCode(initialLanguage != null ? initialLanguage : DEFAULT_LANGUAGE);
        loadBundledDefault();
        loadLanguages();
    }

    // ═══════════════ ЗАГРУЗКА ═══════════════

    private void loadBundledDefault() {
        try (InputStream in = plugin.getResource(LANG_FOLDER + "/" + DEFAULT_LANGUAGE + LANG_EXTENSION)) {
            if (in != null) {
                this.bundledDefault = LangFile.load(in, "bundled:" + DEFAULT_LANGUAGE);
            }
        } catch (IOException e) {
            plugin.getLogger().warning("Не удалось загрузить встроенный язык: " + e.getMessage());
        }
    }

    public void loadLanguages() {
        Path langFolder = plugin.getDataFolder().toPath().resolve(LANG_FOLDER);
        try {
            Files.createDirectories(langFolder);
        } catch (IOException e) {
            plugin.getLogger().warning("Не удалось создать папку lang/: " + e.getMessage());
        }
        copyBundledLanguages(langFolder);

        Map<String, LangFile> loaded = loadFiles(langFolder);

        String configured = plugin.getMainConfig().language;
        if (configured != null && !configured.isBlank()) {
            this.currentLanguage = normalizeCode(configured);
        }
        if (!loaded.containsKey(currentLanguage)) {
            plugin.getLogger().warning("Язык '" + currentLanguage + "' не найден — используется " + DEFAULT_LANGUAGE);
            this.currentLanguage = DEFAULT_LANGUAGE;
        }

        this.languages = Map.copyOf(loaded);
        this.localeCache.clear();
        this.prefixCache.clear();
    }

    private Map<String, LangFile> loadFiles(Path langFolder) {
        Map<String, LangFile> loaded = new HashMap<>();
        try (Stream<Path> files = Files.list(langFolder)) {
            files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(LANG_EXTENSION))
                    .sorted()
                    .forEach(path -> loadFile(path, loaded));
        } catch (IOException e) {
            plugin.getLogger().warning("Не удалось прочитать папку lang/: " + e.getMessage());
        }
        return loaded;
    }

    private void loadFile(Path path, Map<String, LangFile> target) {
        String fileName = path.getFileName().toString();
        String code = normalizeCode(fileName.substring(0, fileName.length() - LANG_EXTENSION.length()));
        try {
            LangFile lang = LangFile.load(path);
            if (lang.size() == 0) {
                plugin.getLogger().warning("Языковой файл " + fileName + " пуст — пропущен.");
                return;
            }
            warnIfIncomplete(lang, fileName);
            target.put(code, lang);
        } catch (IOException e) {
            plugin.getLogger().warning("Не удалось загрузить " + fileName + ": " + e.getMessage());
        }
    }

    /** Предупреждает, если в языке не хватает больше 30% ключей относительно встроенного. */
    private void warnIfIncomplete(LangFile lang, String fileName) {
        LangFile reference = this.bundledDefault;
        if (reference == null || reference.size() == 0) {
            return;
        }
        Set<String> missing = new HashSet<>(reference.getAll().keySet());
        missing.removeAll(lang.getAll().keySet());
        if (missing.isEmpty()) {
            return;
        }
        double ratio = (double) missing.size() / reference.size();
        if (ratio > 0.3) {
            plugin.getLogger().warning("В " + fileName + " не хватает " + missing.size() + "/" + reference.size()
                    + " ключей (" + Math.round(ratio * 100) + "%). Отсутствующие берутся из " + DEFAULT_LANGUAGE
                    + ". Первый отсутствующий: " + missing.stream().sorted().findFirst().orElse("?"));
        }
    }

    private void copyBundledLanguages(Path langFolder) {
        for (String code : BUNDLED_LANGUAGES) {
            Path target = langFolder.resolve(code + LANG_EXTENSION);
            if (Files.exists(target)) {
                continue;
            }
            try {
                plugin.saveResource(LANG_FOLDER + "/" + code + LANG_EXTENSION, false);
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("Встроенный язык " + code + " отсутствует в jar.");
            }
        }
    }

    private static String normalizeCode(String raw) {
        return raw.toLowerCase(Locale.ROOT).replace('-', '_');
    }

    public void reload() {
        loadLanguages();
    }

    // ═══════════════ РЕНДЕР ═══════════════

    /** Сырой текст сообщения (MiniMessage) для игрока или языка по умолчанию. */
    public String getMessage(@Nullable Player viewer, MessageKey key) {
        LangFile lang = langFor(viewer);
        String value = lang == null ? null : lang.getString(key.path());
        if (value == null && bundledDefault != null) {
            value = bundledDefault.getString(key.path());
        }
        return value != null ? value : "<red>" + key.path() + "</red>";
    }

    public Component render(MessageKey key, @Nullable Player viewer, TagResolver... placeholders) {
        return renderRaw(getMessage(viewer, key), viewer, placeholders);
    }

    public Component renderRaw(@Nullable String text, @Nullable Player viewer, TagResolver... placeholders) {
        if (text == null || text.isEmpty()) {
            return Component.empty();
        }
        List<TagResolver> resolvers = new ArrayList<>(placeholders.length + 2);
        resolvers.addAll(Arrays.asList(placeholders));
        if (viewer != null) {
            resolvers.add(Placeholder.unparsed("player", viewer.getName()));
        }
        resolvers.add(prefixResolver(viewer));
        try {
            return miniMessage.deserialize(text, TagResolver.resolver(resolvers));
        } catch (Exception e) {
            return Component.text(text);
        }
    }

    /** Тег {@code <prefix>} с учётом языка игрока. */
    private TagResolver prefixResolver(@Nullable Player viewer) {
        String code = viewer != null ? getPlayerLocale(viewer) : currentLanguage;
        return prefixCache.computeIfAbsent(code, this::buildPrefixResolver);
    }

    private TagResolver buildPrefixResolver(String code) {
        LangFile lang = languages.get(code);
        if (lang == null) {
            lang = languages.get(currentLanguage);
        }
        String prefix = lang == null ? null : lang.getString(PREFIX_KEY);
        if (prefix == null || prefix.isEmpty()) {
            return TagResolver.empty();
        }
        try {
            return TagResolver.resolver(PREFIX_TAG, Tag.inserting(miniMessage.deserialize(prefix)));
        } catch (Exception e) {
            return TagResolver.empty();
        }
    }

    // ═══════════════ ОТПРАВКА ═══════════════

    public void send(CommandSender target, MessageKey key, TagResolver... placeholders) {
        Player viewer = target instanceof Player player ? player : null;
        target.sendMessage(render(key, viewer, placeholders));
    }

    public void sendActionBar(Player player, MessageKey key, TagResolver... placeholders) {
        player.sendActionBar(render(key, player, placeholders));
    }

    public void sendTime(CommandSender sender, World world) {
        Player viewer = sender instanceof Player player ? player : null;
        long ticks = plugin.getTimeController().cachedTime(world);
        Component worldComponent = worldLabel(viewer, world)
                .clickEvent(ClickEvent.copyToClipboard(world.getName()));

        sender.sendMessage(render(MessageKey.COMMAND_TIME_HEADER, viewer));
        sender.sendMessage(render(MessageKey.COMMAND_TIME_WORLD, viewer,
                Placeholder.component("world", worldComponent)));
        sender.sendMessage(render(MessageKey.COMMAND_TIME_DAY, viewer,
                Placeholder.unparsed("time", TimeUtil.toTime24(ticks)),
                Placeholder.unparsed("ticks", Long.toString(ticks))));
        sender.sendMessage(render(MessageKey.COMMAND_TIME_FOOTER, viewer));
    }

    // ═══════════════ ЯЗЫК ИГРОКА ═══════════════

    public String getPlayerLocale(@Nullable Player player) {
        if (player == null) {
            return currentLanguage;
        }
        return localeCache.computeIfAbsent(player.getUniqueId(), ignored -> resolvePlayerLanguage(player));
    }

    private String resolvePlayerLanguage(Player player) {
        String override = plugin.getConfigLoader().getPlayerData().languages.get(player.getUniqueId().toString());
        if (override != null && languages.containsKey(override)) {
            return override;
        }
        return resolveLocale(player.locale());
    }

    /** Личный язык игрока (/dnc lang <код>). Возвращает false, если язык не найден. */
    public boolean setPlayerLanguage(Player player, String rawCode) {
        String code = normalizeCode(rawCode);
        if (!languages.containsKey(code)) {
            return false;
        }
        plugin.getConfigLoader().getPlayerData().languages.put(player.getUniqueId().toString(), code);
        plugin.getConfigLoader().savePlayerData();
        localeCache.put(player.getUniqueId(), code);
        return true;
    }

    /** Сбрасывает личный язык игрока — снова используется локаль клиента. */
    public boolean resetPlayerLanguage(Player player) {
        String removed = plugin.getConfigLoader().getPlayerData().languages.remove(player.getUniqueId().toString());
        if (removed == null) {
            return false;
        }
        plugin.getConfigLoader().savePlayerData();
        localeCache.remove(player.getUniqueId());
        return true;
    }

    public boolean hasLanguage(String rawCode) {
        return languages.containsKey(normalizeCode(rawCode));
    }

    private String resolveLocale(Locale locale) {
        String full = normalizeCode(locale.toString());
        if (languages.containsKey(full)) {
            return full;
        }
        String language = normalizeCode(locale.getLanguage());
        String withCountry = language + "_" + normalizeCode(locale.getCountry());
        if (languages.containsKey(withCountry)) {
            return withCountry;
        }
        if (languages.containsKey(language)) {
            return language;
        }
        for (String code : languages.keySet()) {
            if (code.startsWith(language + "_")) {
                return code;
            }
        }
        return languages.containsKey(currentLanguage) ? currentLanguage : DEFAULT_LANGUAGE;
    }

    public void invalidateLocale(@Nullable Player player) {
        if (player != null) {
            localeCache.remove(player.getUniqueId());
        }
    }

    private @Nullable LangFile langFor(@Nullable Player player) {
        if (player == null) {
            return currentLang();
        }
        LangFile lang = languages.get(getPlayerLocale(player));
        return lang != null ? lang : currentLang();
    }

    private @Nullable LangFile currentLang() {
        LangFile lang = languages.get(currentLanguage);
        return lang != null ? lang : languages.get(DEFAULT_LANGUAGE);
    }

    public Set<String> getAvailableLanguages() {
        return languages.keySet();
    }

    /** Название мира, оформленное по языку игрока (готовый компонент). */
    public Component worldLabel(@Nullable Player viewer, World world) {
        MessageKey key = switch (world.getEnvironment()) {
            case NETHER -> MessageKey.COMMAND_TIME_WORLD_NETHER;
            case THE_END -> MessageKey.COMMAND_TIME_WORLD_END;
            default -> switch (world.getName().toLowerCase(Locale.ROOT)) {
                case "world", "overworld" -> MessageKey.COMMAND_TIME_WORLD_OVERWORLD;
                default -> MessageKey.COMMAND_TIME_WORLD_OTHER;
            };
        };
        return render(key, viewer, Placeholder.unparsed("world", world.getName()));
    }
}
