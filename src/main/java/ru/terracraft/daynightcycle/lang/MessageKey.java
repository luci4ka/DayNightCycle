package ru.terracraft.daynightcycle.lang;

/**
 * Все ключи локализации. Значение {@link #path()} совпадает с ключом в lang/*.yml.
 */
public enum MessageKey {

    // ─── AFK ───
    AFK_ENABLED("afk.enabled"),
    AFK_DISABLED("afk.disabled"),
    AFK_DISABLED_SYSTEM("afk.disabled.system"),
    AFK_EXTERNAL_MODE("afk.external-mode"),
    AFK_MANUAL_TOGGLE("afk.manual.toggle"),
    AFK_STATE_ON("afk.state.on"),
    AFK_STATE_OFF("afk.state.off"),
    AFK_CHAT_SUFFIX("afk.chat.suffix"),
    AFK_TAB_SUFFIX("afk.tab.suffix"),
    AFK_ZONE_TELEPORTED("afk.zone.teleported"),
    AFK_ZONE_REWARD("afk.zone.reward"),

    // ─── Сон ───
    SLEEP_SKIP("sleep.skip"),
    SLEEP_ANIMATION_START("sleep.animation.start"),

    // ─── Цикл ───
    CYCLE_SET_SUCCESS("cycle.set.success"),
    CYCLE_DAY_START("cycle.day.start"),
    CYCLE_NIGHT_START("cycle.night.start"),
    CYCLE_FROZEN("cycle.frozen"),
    CYCLE_UNFROZEN("cycle.unfrozen"),

    // ─── Команды: reload ───
    COMMAND_RELOAD_SUCCESS("command.reload.success"),
    COMMAND_RELOAD_ERROR("command.reload.error"),

    // ─── Команды: status ───
    COMMAND_STATUS_HEADER("command.status.header"),
    COMMAND_STATUS_DAY("command.status.day"),
    COMMAND_STATUS_NIGHT("command.status.night"),
    COMMAND_STATUS_AFK_TIMEOUT("command.status.afk-timeout"),
    COMMAND_STATUS_AFK_PLAYERS("command.status.afk-players"),
    COMMAND_STATUS_FREEZE("command.status.freeze"),
    COMMAND_STATUS_FOOTER("command.status.footer"),

    // ─── Команды: info ───
    COMMAND_INFO_HEADER("command.info.header"),
    COMMAND_INFO_VERSION("command.info.version"),
    COMMAND_INFO_AUTHOR("command.info.author"),
    COMMAND_INFO_LANGUAGES("command.info.languages"),
    COMMAND_INFO_PAPI("command.info.papi"),
    COMMAND_INFO_BSTATS("command.info.bstats"),
    COMMAND_INFO_FOOTER("command.info.footer"),

    // ─── Команды: time ───
    COMMAND_TIME_HEADER("command.time.header"),
    COMMAND_TIME_WORLD("command.time.world"),
    COMMAND_TIME_DAY("command.time.day"),
    COMMAND_TIME_FOOTER("command.time.footer"),
    COMMAND_TIME_WORLD_OVERWORLD("command.time.world.overworld"),
    COMMAND_TIME_WORLD_NETHER("command.time.world.nether"),
    COMMAND_TIME_WORLD_END("command.time.world.end"),
    COMMAND_TIME_WORLD_OTHER("command.time.world.other"),

    // ─── Команды: worlds ───
    COMMAND_WORLDS_HEADER("command.worlds.header"),
    COMMAND_WORLDS_ENTRY("command.worlds.entry"),
    COMMAND_WORLDS_DETAILS("command.worlds.details"),
    COMMAND_WORLDS_FOOTER("command.worlds.footer"),

    // ─── Команды: lang ───
    COMMAND_LANG_SUCCESS("command.lang.success"),
    COMMAND_LANG_CURRENT("command.lang.current"),
    COMMAND_LANG_RESET("command.lang.reset"),
    COMMAND_LANG_UNKNOWN("command.lang.unknown"),
    COMMAND_LANG_LIST("command.lang.list"),

    // ─── Команды: zone ───
    COMMAND_ZONE_SET("command.zone.set"),
    COMMAND_ZONE_CLEARED("command.zone.cleared"),
    COMMAND_ZONE_INFO("command.zone.info"),
    COMMAND_ZONE_INFO_DISABLED("command.zone.info-disabled"),

    // ─── Команды: debug ───
    COMMAND_DEBUG_HEADER("command.debug.header"),
    COMMAND_DEBUG_LINE("command.debug.line"),
    COMMAND_DEBUG_FOOTER("command.debug.footer"),

    // ─── Состояния ───
    STATE_ENABLED("state.enabled"),
    STATE_DISABLED("state.disabled"),
    STATE_YES("state.yes"),
    STATE_NO("state.no"),

    // ─── Список спящих ───
    SLEEPLIST_HEADER("sleeplist.header"),
    SLEEPLIST_ENTRY("sleeplist.entry"),
    SLEEPLIST_REMOVE_BUTTON("sleeplist.remove-button"),
    SLEEPLIST_REMOVE_HOVER("sleeplist.remove-hover"),
    SLEEPLIST_ADDED("sleeplist.added"),
    SLEEPLIST_REMOVED("sleeplist.removed"),
    SLEEPLIST_NOT_FOUND("sleeplist.not-found"),
    SLEEPLIST_INVALID_NAME("sleeplist.invalid-name"),

    // ─── Ошибки ───
    ERROR_NO_PERMISSION("error.no-permission"),
    ERROR_PLAYER_ONLY("error.player-only");

    private final String path;

    MessageKey(String path) {
        this.path = path;
    }

    public String path() {
        return path;
    }
}
