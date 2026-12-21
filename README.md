# DayNightCycle

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)
[![Paper](https://img.shields.io/badge/Paper-26.2-blue)](https://papermc.io/)
[![Folia](https://img.shields.io/badge/Folia-supported-green)](https://papermc.io/software/folia)
[![Java](https://img.shields.io/badge/Java-25-orange)](https://adoptium.net/)
[![bStats](https://img.shields.io/badge/bStats-34699-red)](https://bstats.org/plugin/bukkit/DayNightCycle/34699)

Гибкое управление длительностью дня и ночи на Paper и Folia: свой цикл для каждого мира, заморозка времени, события по времени, пропуск сна, AFK-система с AFK-зоной и наградами, интеграция с PlaceholderAPI и публичное API.

---

## ✨ Возможности

**Цикл дня и ночи**
- ☀️ **Длительность дня и ночи** — в минутах, отдельно для каждого.
- 🌍 **Выбор миров** — все обычные миры или только указанные.
- 🧩 **Свой цикл для мира** — `cycle.perWorld.<мир>.dayMinutes / nightMinutes`.
- ❄️ **Заморозка времени** — `/dnc freeze [on|off]` и `cycle.freezeAtTime`.
- 🕒 **События по времени** — команды консоли на заданном тике (рассвет, ночь, ивенты).
- 🌅 **Уведомления о смене дня/ночи** — action bar или title + звук.

**Сон**
- 🌙 **Пропуск сна** — свой процент спящих, AFK-игроки и список спящих учитываются.
- ⚙️ **Условия** — `minPlayers`, кулдаун, `blockedWorlds`, вето-право `dnc.sleep.veto`.
- 🎬 **Анимация рассвета** — плавное ускорение ночи.
- 🔔 **Событие `DncNightSkipEvent`** — можно отменить пропуск ночи из другого плагина.

**AFK**
- 😴 **AFK-система** — авто-определение простоя, статус в action bar, `/afk`.
- 🔌 **Внешний AFK через PlaceholderAPI** — читать статус из EssentialsX/CMI вместо встроенного.
- 🚫 **Исключения** — миры, игровые режимы и прямоугольные зоны, где AFK не определяется.
- 💬 **Чат и TAB** — пометка AFK в чате и в списке игроков.
- 🏆 **AFK-зона с наградами** — телепорт ушедших в AFK в заданное место и выдача награды по таймеру (команды консоли).

**Прочее**
- ⏰ **Время** — `/dnc time` и `/dtime`, кликабельное копирование имени мира.
- 🌐 **4 языка** + свои файлы, автоматический выбор по локали клиента и личный язык `/dnc lang <код>`.
- 🔌 **PlaceholderAPI** — `%dnc_afk%`, `%dnc_afk_prefix%`, `%dnc_afk_time%`, `%dnc_time%`, `%dnc_ticks%`, `%dnc_sleeping%`, `%dnc_required%`, `%dnc_zone%`, `%dnc_world%`.
- 🧩 **Folia** — весь код работает через региональные планировщики (без `BukkitScheduler`).
- 🛠 **Публичное API и события** для других плагинов.
- 📊 **bStats** и 🔔 **Update Checker**.

---

## 📦 Установка

1. Скачай `DayNightCycle-1.2.0.jar`.
2. Положи в папку `plugins/`.
3. Опционально установи [PlaceholderAPI](https://www.spigotmc.org/resources/placeholderapi.6245/).
4. Перезапусти сервер.
5. Настрой `plugins/DayNightCycle/config.yml`.

**Требования:** Paper 26.2+ (или Folia 26.2+), Java 25. Внешние библиотеки для команд не нужны — команды зарегистрированы через Brigadier.

---

## ⚙️ Конфигурация

### `config.yml` (сокращённо)

```yaml
configVersion: 103
language: ru_ru
updateCheck: true

cycle:
  enabled: true
  dayMinutes: 20
  nightMinutes: 10
  worlds: []                 # пусто = все обычные миры
  disableVanillaCycle: true
  freezeAtTime: -1           # 0–23999, -1 = выключено
  perWorld:                  # свой цикл для отдельных миров
    world_pvp:
      dayMinutes: 5
      nightMinutes: 5
  events:                    # команды консоли на заданном тике (раз в игровой день)
    - time: 0
      commands:
        - "say Рассвет!"
    - time: 13000
      commands:
        - "weather clear"
  transitions:
    announceDay: true
    announceNight: true
    sound: "block.note_block.bell"   # пусто = без звука
    title: false                     # true = крупный title вместо action bar

sleep:
  enabled: true
  percent: 0.5
  afkCountsAsSleeping: true
  broadcastSkip: true
  clearWeather: true
  minPlayers: 1
  skipCooldownSeconds: 0
  blockedWorlds: []
  animation:
    enabled: true
    durationSeconds: 3

afk:
  enabled: false
  timeoutMinutes: 5
  resetOnMove: true
  resetOnChat: true
  resetOnInteract: true
  smartMovement: true
  ignoredWorlds: []
  ignoredGameModes: []       # CREATIVE, SPECTATOR, ...
  ignoredZones:              # прямоугольные зоны, где AFK не определяется
    - world: world
      minX: -10.0
      minY: 60.0
      minZ: -10.0
      maxX: 10.0
      maxY: 80.0
      maxZ: 10.0
  chatSuffix: true           # пометка AFK в чате
  tabList: false             # пометка AFK в списке игроков
  display:
    text: "AFK"
  external:
    enabled: false
    placeholder: "%essentials_afk%"
  zone:
    enabled: false
    world: ""
    x: 0.0
    y: 64.0
    z: 0.0
    yaw: 0.0
    pitch: 0.0
    radius: 8.0
    teleportOnAuto: true
    teleportOnManual: true
    permission: ""
    reward:
      enabled: true
      intervalSeconds: 60
      requireZone: true
      message: true
      commands:
        - "give %player% diamond 1"
```

### `sleeplist.yml`

```yaml
# Игроки, которые всегда считаются спящими (регистр не важен)
players:
  - Ivan
```

### `players.yml`

Создаётся автоматически: хранит личный язык игроков (`/dnc lang <код>`).

### `state.yml`

Служебный файл: исходные gamerules миров, в которых плагин отключил ванильный цикл.

### Миграция конфига

`configVersion` позволяет обновлять конфиг между версиями: при старте старые значения аккуратно переводятся в новый формат (сейчас `101/102 → 103`), недостающие ключи добавляются со значениями по умолчанию.

---

## 🎮 Команды

| Команда | Описание | Право |
|---|---|---|
| `/dnc` | Информация о плагине | `dnc.command.status` |
| `/dnc status` | Текущие настройки: день, ночь, AFK, заморозка | `dnc.command.status` |
| `/dnc info` | Версия, автор, языки, статус интеграций | `dnc.command.info` |
| `/dnc time` | Время в мире (клик по миру — копировать имя) | `dnc.command.time` |
| `/dtime` | То же, что `/dnc time` | `dnc.command.time` |
| `/dnc worlds` | Все миры: время, цикл, заморозка | `dnc.command.status` |
| `/dnc reload` | Перезагрузить конфигурацию | `dnc.command.reload` |
| `/dnc set day <мин>` | Длительность дня (1–1440) | `dnc.command.set` |
| `/dnc set night <мин>` | Длительность ночи (1–1440) | `dnc.command.set` |
| `/dnc freeze [on\|off]` | Заморозить / разморозить время | `dnc.command.freeze` |
| `/dnc lang [код]` | Показать/сменить личный язык (`reset` — сбросить) | `dnc.command.lang` |
| `/dnc zone` / `info` | Информация об AFK-зоне | `dnc.command.zone` |
| `/dnc zone set` | Сделать AFK-зоной текущую позицию | `dnc.command.zone` |
| `/dnc zone clear` | Отключить AFK-зону | `dnc.command.zone` |
| `/dnc debug` | Диагностика: платформа, миры, AFK, сон, зона | `dnc.command.debug` |
| `/dnc sleeplist` | Список спящих (кнопка `[×]` удаляет игрока) | `dnc.command.sleeplist.view` |
| `/dnc sleeplist add <ник>` | Добавить игрока в список | `dnc.command.sleeplist` |
| `/dnc sleeplist remove <ник>` | Удалить игрока из списка | `dnc.command.sleeplist` |
| `/afk` | Переключить AFK-статус | `dnc.afk` |

Полное имя команды — `/daynightcycle`, алиас — `/dnc`.

---

## 🔑 Права

| Право | Описание | По умолчанию |
|---|---|---|
| `dnc.command.status` | `/dnc`, `/dnc status`, `/dnc worlds` | Все |
| `dnc.command.info` | `/dnc info` | Все |
| `dnc.command.time` | `/dnc time`, `/dtime` | Все |
| `dnc.command.lang` | `/dnc lang` | Все |
| `dnc.command.reload` | `/dnc reload` | OP |
| `dnc.command.set` | `/dnc set day|night` | OP |
| `dnc.command.freeze` | `/dnc freeze` | OP |
| `dnc.command.zone` | `/dnc zone set|clear|info` | OP |
| `dnc.command.debug` | `/dnc debug` | OP |
| `dnc.command.sleeplist` | Управление списком спящих | OP |
| `dnc.command.sleeplist.view` | Просмотр списка спящих | OP (дочернее у `.sleeplist`) |
| `dnc.afk` | `/afk` | Все |
| `dnc.bypass` | Не уходит в AFK и не учитывается при пропуске сна | Нет |
| `dnc.sleep.veto` | Пока игрок не спит, ночь не пропускается | Нет |

---

## 🏆 AFK-зона с наградами

Зона включается либо вручную в `config.yml` (`afk.zone.*`), либо командой:

```
/dnc zone set     # сделать текущую позицию центром зоны
/dnc zone info    # посмотреть координаты
/dnc zone clear   # выключить зону
```

Как это работает:
1. Игрок уходит в AFK (по таймауту или через `/afk`) → плагин телепортирует его в точку зоны (`teleportOnAuto` / `teleportOnManual`).
2. Пока игрок в AFK и внутри радиуса (`radius`), каждые `reward.intervalSeconds` секунд выполняются команды награды от имени консоли (`%player%` заменяется на ник).
3. Если игрок двигается/взаимодействует — AFK снимается, награда перестаёт начисляться.
4. Если `reward.requireZone: false` — награда начисляется за AFK в любом месте.
5. Событие `DncAfkRewardEvent` позволяет изменить список команд или отменить награду; `DncAfkZoneTeleportEvent` — отменить/изменить точку телепорта.

Пример награды:

```yaml
afk:
  zone:
    reward:
      intervalSeconds: 300
      commands:
        - "eco give %player% 50"
        - "give %player% cookie 1"
```

---

## 🔌 PlaceholderAPI

| Плейсхолдер | Описание |
|---|---|
| `%dnc_afk%` | Текст AFK, если игрок в AFK, иначе пусто |
| `%dnc_afk_prefix%` | То же + пробел |
| `%dnc_afk_time%` | Сколько игрок уже в AFK (`HH:mm:ss`) |
| `%dnc_time%` | Игровое время в формате `HH:mm` |
| `%dnc_ticks%` | Игровое время в тиках |
| `%dnc_sleeping%` | Сколько игроков сейчас считается спящими в мире игрока |
| `%dnc_required%` | Сколько спящих нужно для пропуска ночи |
| `%dnc_zone%` | `yes`, если игрок в AFK-зоне, иначе `no` |
| `%dnc_world%` | Название мира (цветное) |

Время и статистика сна берутся из потокобезопасных снимков, поэтому плейсхолдеры безопасно запрашивать из асинхронных плагинов (TAB, scoreboard) и на Folia.

---

## 🌐 Языки

Файлы лежат в `plugins/DayNightCycle/lang/`: `ru_ru.yml`, `en_us.yml`, `es_es.yml`, `zh_cn.yml`.

- Тексты оформлены в [MiniMessage](https://docs.advntr.dev/minimessage/format).
- Плейсхолдеры пишутся в угловых скобках: `<day>`, `<time>`, `<name>`, `<world>`, `<error>` и т.д.
- Значения плейсхолдеров экранируются — подставить разметку через них нельзя.
- Тег `<prefix>` подставляет строку `prefix` из файла; `<state>` — готовый цветной компонент.

Личный язык игрока: `/dnc lang en_us` (сохраняется в `players.yml`), `/dnc lang reset` — вернуться к локали клиента.

Свой язык: скопируй `en_us.yml` → `fr_fr.yml`, переведи, выполни `/dnc reload`. Недостающие ключи подтягиваются из `ru_ru`.

---

## 🧩 API для разработчиков

```java
DayNightCyclePlugin plugin = (DayNightCyclePlugin) Bukkit.getPluginManager().getPlugin("DayNightCycle");
DncApi api = plugin.getApi();

api.isAfk(player);
api.setAfk(player, true);          // с событием DncAfkToggleEvent
api.afkMillis(player);
api.isInAfkZone(player);
api.isTimeFrozen();
api.setTimeFrozen(true);
api.managesWorld(world);
api.dayMinutes(world);
api.currentTime(world);
api.sleeping(world);               // sleeping / required
api.reload();
```

События (обычные Bukkit-события, можно подписаться через `@EventHandler`):

| Событие | Отменяемое | Когда |
|---|---|---|
| `DncNightSkipEvent` | да | перед пропуском ночи |
| `DncAfkToggleEvent` | да | смена AFK-статуса (авто или `/afk`) |
| `DncAfkZoneTeleportEvent` | да | перед телепортом в AFK-зону (можно изменить точку) |
| `DncAfkRewardEvent` | да | перед выдачей награды (можно изменить команды) |
| `DncCycleChangeEvent` | нет | после `/dnc set day|night` |

---

## ❓ FAQ

### AFK снимается при движении?

При `smartMovement: true` игнорируются микро-сдвиги. Нужно, чтобы снимался любой сдвиг — `smartMovement: false`.

### Как использовать AFK из EssentialsX/CMI?

```yaml
afk:
  external:
    enabled: true
    placeholder: "%essentials_afk%"   # или "%cmi_user_afk%"
```

При включённом внешнем режиме встроенный таймаут отключается, `/afk` отвечает, что статусом управляет внешний плагин, а зона/сон/плейсхолдеры используют внешний статус.

### Ночь не пропускается, хотя все спят?

- Проверь `sleep.enabled`, `sleep.percent`, `sleep.minPlayers`.
- Учитываются только игроки в том же мире без `dnc.bypass`.
- Нужен хотя бы один реально спящий (в кровати).
- Игрок с `dnc.sleep.veto`, который не спит, блокирует пропуск.
- `sleep.blockedWorlds` и `sleep.skipCooldownSeconds` тоже могут мешать.

### Как изменить длительность дня/ночи?

```
/dnc set day 30
/dnc set night 15
```
или `config.yml` (+ `cycle.perWorld` для отдельного мира) и `/dnc reload`.

### Работает ли на Spigot / Bukkit?

Нет. Нужен Paper API (Adventure, Brigadier, GameRules, региональные планировщики).

### Работает ли на Folia?

Да: `folia-supported: true`, все задачи — через `GlobalRegionScheduler`/`EntityScheduler`, телепорты — `teleportAsync`, состояние игроков читается в их регионах.

### Куда сообщать о багах?

- [GitHub Issues](https://github.com/luci4ka/DayNightCycle/issues)
- Для диагностики приложи вывод `/dnc debug`.

---

## 🔧 Сборка и тесты

### Требования

- Java 25
- Gradle 9.x

### Сборка

```bash
git clone https://github.com/luci4ka/DayNightCycle.git
cd DayNightCycle
gradle clean test shadowJar
```

Готовый jar: `build/libs/DayNightCycle-1.2.0.jar`

### Тесты

`gradle test` запускает 12 юнит-тестов (без сервера):

- `TimeUtilTest` — конвертация тиков в `HH:mm` и формат `HH:mm:ss`;
- `SleepMathTest` — расчёт требуемого числа спящих (включая погрешность `double`);
- `ConfigMigratorTest` — миграция версий конфига;
- `LangFilesTest` — совпадение ключей во всех 4 языках с `MessageKey` и корректный разбор каждой строки в MiniMessage.

---

## 🛠️ Технологии

- **Paper API 26.2** (`paper-api:26.2.build.135-stable`)
- **Brigadier** — команды через `LifecycleEvents.COMMANDS`
- **Adventure / MiniMessage** — тексты, плейсхолдеры, клики, title, звуки
- **ConfigLib 4.8.1** — YAML-конфиги с комментариями и миграцией
- **bStats 3.2.1**, **mc-plugin-update-notifier**
- **Java 25** — records, pattern matching, switch-выражения, text blocks
- **JUnit 5** — юнит-тесты

---

## 📋 Структура проекта

```
DayNightCycle/
├── src/main/java/ru/terracraft/daynightcycle/
│   ├── DayNightCyclePlugin.java     # главный класс: lifecycle, миры, права, метрики
│   ├── afk/                         # AFK-менеджер, AFK-зона и награды, слушатель активности
│   ├── api/                         # DncApi и события (DncNightSkipEvent, DncAfkToggleEvent, ...)
│   ├── command/                     # Brigadier-команды (/dnc, /dtime, /afk)
│   ├── config/                      # ConfigLib-конфиги, миграция, state.yml
│   ├── cycle/                       # время: per-world цикл, заморозка, события, утилиты
│   ├── lang/                        # i18n: YAML + MiniMessage + личный язык
│   ├── listener/                    # WorldListener
│   ├── platform/                    # Tasks (Folia/Paper планировщики), Permissions
│   ├── placeholder/                 # PlaceholderAPI
│   ├── sleep/                       # пропуск сна, анимация, математика сна
│   └── update/                      # проверка обновлений
├── src/main/resources/
│   ├── paper-plugin.yml
│   └── lang/ (ru_ru, en_us, es_es, zh_cn)
├── src/test/java/                   # JUnit 5 тесты
├── build.gradle
├── LICENSE
└── README.md
```
