package ru.terracraft.daynightcycle.config;

import de.exlll.configlib.Comment;
import de.exlll.configlib.Configuration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Основной конфиг плагина (config.yml).
 * <p>
 * Имена ключей в YAML совпадают с именами полей (ConfigLib, форматтер IDENTITY),
 * поэтому переименование полей ломает существующие конфиги.
 */
@Configuration
public class MainConfig {

    @Comment("Версия конфига — служебное поле, не меняйте вручную")
    public int configVersion = ConfigMigrator.CURRENT_VERSION;

    @Comment("""
            Язык по умолчанию.
            Встроенные: ru_ru, en_us, es_es, zh_cn
            Свой язык: положите файл в plugins/DayNightCycle/lang/<code>.yml
            (например fr_fr.yml) и укажите здесь его код.
            """)
    public String language = "ru_ru";

    @Comment("Проверять обновления при старте (GitHub Releases)")
    public boolean updateCheck = true;

    @Comment("Настройки цикла дня/ночи")
    public CycleSection cycle = new CycleSection();

    @Comment("Настройки пропуска сна")
    public SleepSection sleep = new SleepSection();

    @Comment("Настройки AFK")
    public AfkSection afk = new AfkSection();

    // ═══════════════ ЦИКЛ ═══════════════

    @Configuration
    public static class CycleSection {

        @Comment("Включить управление циклом")
        public boolean enabled = true;

        @Comment("Длительность дня в реальных минутах (12000 тиков)")
        public int dayMinutes = 20;

        @Comment("Длительность ночи в реальных минутах (12000 тиков)")
        public int nightMinutes = 10;

        @Comment("Список миров (пусто = все обычные миры)")
        public List<String> worlds = new ArrayList<>();

        @Comment("""
                Отключить ванильный цикл (ADVANCE_TIME).
                Если false — ваш цикл и ванильный работают одновременно,
                время идёт примерно вдвое быстрее.
                """)
        public boolean disableVanillaCycle = true;

        @Comment("""
                Заморозить время на этом тике (0–23999, -1 = выключено).
                Пока время заморожено, цикл не двигает его.
                """)
        public int freezeAtTime = -1;

        @Comment("""
                Индивидуальные параметры цикла для отдельных миров.
                Значение -1 означает «использовать общие настройки».
                Пример:
                  perWorld:
                    world_pvp:
                      dayMinutes: 5
                      nightMinutes: 5
                """)
        public Map<String, WorldCycle> perWorld = new LinkedHashMap<>();

        @Comment("""
                Команды по игровому времени (от имени консоли).
                Выполняются один раз за игровой день, когда время пересекает указанный тик.
                Пример:
                  events:
                    - time: 0
                      commands:
                        - "say Рассвет!"
                    - time: 13000
                      commands:
                        - "weather clear"
                """)
        public List<TimeEvent> events = new ArrayList<>();

        @Comment("Уведомления о наступлении дня и ночи")
        public TransitionSection transitions = new TransitionSection();

        @Configuration
        public static class WorldCycle {

            @Comment("Длительность дня в минутах (-1 = как в общих настройках)")
            public int dayMinutes = -1;

            @Comment("Длительность ночи в минутах (-1 = как в общих настройках)")
            public int nightMinutes = -1;
        }

        @Configuration
        public static class TimeEvent {

            @Comment("Тик игрового времени (0–23999)")
            public int time = 0;

            @Comment("Команды от имени консоли")
            public List<String> commands = new ArrayList<>();
        }

        @Configuration
        public static class TransitionSection {

            @Comment("Сообщать о наступлении дня")
            public boolean announceDay = true;

            @Comment("Сообщать о наступлении ночи")
            public boolean announceNight = true;

            @Comment("Звук при смене дня/ночи (например block.note_block.bell; пусто = без звука)")
            public String sound = "block.note_block.bell";

            @Comment("Показывать крупный title, а не только action bar")
            public boolean title = false;
        }
    }

    // ═══════════════ СОН ═══════════════

    @Configuration
    public static class SleepSection {

        @Comment("Включить пропуск сна")
        public boolean enabled = true;

        @Comment("Процент спящих (0.5 = 50%)")
        public double percent = 0.5;

        @Comment("AFK-игроки считаются спящими")
        public boolean afkCountsAsSleeping = true;

        @Comment("Сообщение о пропуске ночи")
        public boolean broadcastSkip = true;

        @Comment("Сбрасывать погоду при пропуске ночи")
        public boolean clearWeather = true;

        @Comment("Минимум игроков в мире, чтобы пропуск сна сработал")
        public int minPlayers = 1;

        @Comment("Минимальная пауза между пропусками ночи в одном мире (секунды, 0 = без паузы)")
        public int skipCooldownSeconds = 0;

        @Comment("Миры, в которых пропуск сна не работает")
        public List<String> blockedWorlds = new ArrayList<>();

        @Comment("Анимация ускорения ночи")
        public AnimationSection animation = new AnimationSection();

        @Configuration
        public static class AnimationSection {

            @Comment("Включить анимацию")
            public boolean enabled = true;

            @Comment("Длительность анимации (сек)")
            public int durationSeconds = 3;
        }
    }

    // ═══════════════ AFK ═══════════════

    @Configuration
    public static class AfkSection {

        @Comment("Включить AFK-систему")
        public boolean enabled = false;

        @Comment("Таймаут AFK в минутах (5 = через 5 минут простоя)")
        public int timeoutMinutes = 5;

        @Comment("Сбрасывать AFK при движении")
        public boolean resetOnMove = true;

        @Comment("Сбрасывать AFK при чате/командах")
        public boolean resetOnChat = true;

        @Comment("Сбрасывать AFK при взаимодействии (клик, дроп, инвентарь)")
        public boolean resetOnInteract = true;

        @Comment("Игнорировать микро-сдвиги (толкание мобов, фантомы)")
        public boolean smartMovement = true;

        @Comment("Миры, в которых AFK не определяется")
        public List<String> ignoredWorlds = new ArrayList<>();

        @Comment("Режимы игры, в которых AFK не определяется (CREATIVE, SPECTATOR, ADVENTURE, SURVIVAL)")
        public List<String> ignoredGameModes = new ArrayList<>();

        @Comment("""
                Зоны, в которых AFK не определяется (прямоугольные области).
                Пример:
                  ignoredZones:
                    - world: world
                      minX: -10.0
                      minY: 60.0
                      minZ: -10.0
                      maxX: 10.0
                      maxY: 80.0
                      maxZ: 10.0
                """)
        public List<Box> ignoredZones = new ArrayList<>();

        @Comment("Добавлять текст AFK к нику в чате")
        public boolean chatSuffix = true;

        @Comment("Показывать AFK в списке игроков (TAB)")
        public boolean tabList = false;

        @Comment("Отображение AFK")
        public DisplaySection display = new DisplaySection();

        @Comment("Читать AFK-статус из внешнего плагина через PlaceholderAPI")
        public ExternalSection external = new ExternalSection();

        @Comment("AFK-зона: телепорт AFK-игроков в специальное место и награда за AFK")
        public ZoneSection zone = new ZoneSection();

        @Configuration
        public static class DisplaySection {

            @Comment("Текст AFK в action bar, чате, TAB и плейсхолдере")
            public String text = "AFK";
        }

        @Configuration
        public static class ExternalSection {

            @Comment("Использовать внешний AFK-статус вместо встроенного")
            public boolean enabled = false;

            @Comment("Плейсхолдер, возвращающий true/yes/1 для AFK-игрока (%essentials_afk%, %cmi_user_afk%)")
            public String placeholder = "%essentials_afk%";
        }

        @Configuration
        public static class Box {

            @Comment("Имя мира")
            public String world = "";

            public double minX = 0.0;
            public double minY = 0.0;
            public double minZ = 0.0;
            public double maxX = 0.0;
            public double maxY = 0.0;
            public double maxZ = 0.0;
        }

        @Configuration
        public static class ZoneSection {

            @Comment("Включить AFK-зону")
            public boolean enabled = false;

            @Comment("Мир AFK-зоны")
            public String world = "";

            @Comment("Точка телепорта — центр зоны")
            public double x = 0.0;
            public double y = 64.0;
            public double z = 0.0;

            public float yaw = 0.0f;
            public float pitch = 0.0f;

            @Comment("Радиус зоны в блоках (игроки дальше этого радиуса считаются вне зоны)")
            public double radius = 8.0;

            @Comment("Телепортировать при автоматическом уходе в AFK")
            public boolean teleportOnAuto = true;

            @Comment("Телепортировать при ручном переключении /afk")
            public boolean teleportOnManual = true;

            @Comment("Право, обязательное для телепорта и наград (пусто = для всех)")
            public String permission = "";

            @Comment("Награды за AFK")
            public RewardSection reward = new RewardSection();

            @Configuration
            public static class RewardSection {

                @Comment("Включить награды")
                public boolean enabled = true;

                @Comment("Интервал выдачи награды (секунды)")
                public int intervalSeconds = 60;

                @Comment("Награждать только игроков внутри AFK-зоны")
                public boolean requireZone = true;

                @Comment("Сообщать игроку о полученной награде")
                public boolean message = true;

                @Comment("""
                        Команды от имени консоли при выдаче награды.
                        %player% — имя игрока.
                        Пример:
                          commands:
                            - "give %player% diamond 1"
                            - "eco give %player% 100"
                        """)
                public List<String> commands = new ArrayList<>();
            }
        }
    }
}
