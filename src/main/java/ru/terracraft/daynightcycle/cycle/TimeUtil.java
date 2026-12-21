package ru.terracraft.daynightcycle.cycle;

/**
 * Вспомогательные методы для игрового времени.
 */
public final class TimeUtil {

    /** Длительность полных суток в тиках. */
    public static final long FULL_DAY_TICKS = 24_000L;
    /** Длительность дня (и ночи) в тиках. */
    public static final long HALF_DAY_TICKS = 12_000L;
    /** Смещение: 0 тиков игрового времени = 06:00. */
    private static final long DAY_START_MINUTES = 6L * 60L;

    private TimeUtil() {
    }

    /**
     * Конвертирует тики Minecraft в формат 24 часа (HH:mm).
     * 0 тиков = 06:00, 12000 тиков = 18:00.
     */
    public static String toTime24(long ticks) {
        long timeOfDay = Math.floorMod(ticks, FULL_DAY_TICKS);
        long totalMinutes = (timeOfDay * 1440L / FULL_DAY_TICKS + DAY_START_MINUTES) % 1440L;
        return "%02d:%02d".formatted(totalMinutes / 60L, totalMinutes % 60L);
    }

    /**
     * Форматирует длительность в вид {@code HH:mm:ss} (например, время в AFK).
     */
    public static String formatClock(long millis) {
        long totalSeconds = Math.max(0L, millis) / 1000L;
        long hours = totalSeconds / 3600L;
        long minutes = totalSeconds % 3600L / 60L;
        long seconds = totalSeconds % 60L;
        return "%02d:%02d:%02d".formatted(hours, minutes, seconds);
    }
}
