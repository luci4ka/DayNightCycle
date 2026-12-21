package ru.terracraft.daynightcycle.platform;

/**
 * Все права плагина в одном месте.
 */
public final class Permissions {

    public static final String AFK = "dnc.afk";
    public static final String BYPASS = "dnc.bypass";
    /** Игрок с этим правом блокирует пропуск ночи, пока сам не спит. */
    public static final String SLEEP_VETO = "dnc.sleep.veto";

    public static final String COMMAND_STATUS = "dnc.command.status";
    public static final String COMMAND_INFO = "dnc.command.info";
    public static final String COMMAND_TIME = "dnc.command.time";
    public static final String COMMAND_SET = "dnc.command.set";
    public static final String COMMAND_RELOAD = "dnc.command.reload";
    public static final String COMMAND_SLEEPLIST = "dnc.command.sleeplist";
    public static final String COMMAND_SLEEPLIST_VIEW = "dnc.command.sleeplist.view";
    public static final String COMMAND_LANG = "dnc.command.lang";
    public static final String COMMAND_FREEZE = "dnc.command.freeze";
    public static final String COMMAND_ZONE = "dnc.command.zone";
    public static final String COMMAND_DEBUG = "dnc.command.debug";

    private Permissions() {
    }
}
