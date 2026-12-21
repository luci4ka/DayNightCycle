package ru.terracraft.daynightcycle.sleep;

/**
 * Чистая математика пропуска сна — вынесена отдельно, чтобы её можно было тестировать
 * без запуска сервера.
 */
public final class SleepMath {

    private static final double EPSILON = 1E-9;

    private SleepMath() {
    }

    /**
     * Сколько спящих нужно, чтобы пропустить ночь.
     * Минимум один, даже если процент очень маленький или равен нулю.
     */
    public static int requiredSleepers(int eligiblePlayers, double percent) {
        if (eligiblePlayers <= 0) {
            return 0;
        }
        return Math.max(1, (int) Math.ceil(eligiblePlayers * percent - EPSILON));
    }
}
