package ru.terracraft.daynightcycle.cycle;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TimeUtilTest {

    @Test
    void toTime24MapsMinecraftDayToClock() {
        assertEquals("06:00", TimeUtil.toTime24(0L));
        assertEquals("12:00", TimeUtil.toTime24(6_000L));
        assertEquals("18:00", TimeUtil.toTime24(12_000L));
        assertEquals("00:00", TimeUtil.toTime24(18_000L));
        assertEquals("14:30", TimeUtil.toTime24(8_500L));
        assertEquals("05:59", TimeUtil.toTime24(23_999L));
    }

    @Test
    void toTime24HandlesNegativeAndLargeValues() {
        assertEquals(TimeUtil.toTime24(0L), TimeUtil.toTime24(24_000L));
        assertEquals(TimeUtil.toTime24(0L), TimeUtil.toTime24(-24_000L));
        assertEquals("18:00", TimeUtil.toTime24(12_000L + 48_000L));
    }

    @Test
    void formatClockProducesHoursMinutesSeconds() {
        assertEquals("00:00:00", TimeUtil.formatClock(0L));
        assertEquals("00:00:00", TimeUtil.formatClock(-500L));
        assertEquals("00:05:32", TimeUtil.formatClock(332_000L));
        assertEquals("01:02:03", TimeUtil.formatClock(3_723_000L));
        assertEquals("25:00:00", TimeUtil.formatClock(25L * 3600L * 1000L));
    }
}
