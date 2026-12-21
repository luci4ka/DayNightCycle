package ru.terracraft.daynightcycle.sleep;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SleepMathTest {

    @Test
    void emptyWorldNeedsNobody() {
        assertEquals(0, SleepMath.requiredSleepers(0, 0.5));
        assertEquals(0, SleepMath.requiredSleepers(-3, 0.5));
    }

    @Test
    void atLeastOneSleeperIsAlwaysRequired() {
        assertEquals(1, SleepMath.requiredSleepers(1, 0.5));
        assertEquals(1, SleepMath.requiredSleepers(10, 0.0));
    }

    @Test
    void percentRoundsUp() {
        assertEquals(1, SleepMath.requiredSleepers(2, 0.5));
        assertEquals(2, SleepMath.requiredSleepers(3, 0.5));
        assertEquals(7, SleepMath.requiredSleepers(10, 0.7));
        assertEquals(10, SleepMath.requiredSleepers(10, 1.0));
    }

    @Test
    void floatingPointNoiseDoesNotAddExtraSleeper() {
        // 0.3 * 10 = 3.0000000000000004 → должно быть 3, а не 4
        assertEquals(3, SleepMath.requiredSleepers(10, 0.3));
        assertEquals(3, SleepMath.requiredSleepers(3, 1.0));
        assertEquals(1, SleepMath.requiredSleepers(10, 0.1));
    }
}
