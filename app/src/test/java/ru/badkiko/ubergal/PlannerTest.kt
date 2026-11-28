package ru.badkiko.ubergal

import org.junit.Assert.*
import org.junit.Test
import java.time.*

class PlannerTest {
    private val anchor = LocalDate.of(2026, 11, 28)
    private val p = Plan(anchor = anchor)
    @Test fun shiftRepeatsInBothDirections() {
        assertEquals(Shift.FREE, p.shift(anchor.minusDays(1)))
        assertEquals(Shift.WORK, p.shift(anchor))
        assertEquals(Shift.WORK, p.shift(anchor.plusDays(1)))
        assertEquals(Shift.FREE, p.shift(anchor.plusDays(2)))
        assertEquals(Shift.FREE, p.shift(anchor.plusDays(3)))
        assertEquals(Shift.WORK, p.shift(anchor.plusDays(4)))
    }
    @Test fun overrideWins() {
        assertEquals(Shift.FREE, p.copy(overrides = mapOf(anchor to Shift.FREE)).shift(anchor))
    }
    @Test fun alarmSkipsOffDaysAndPastTime() {
        val now = anchor.plusDays(1).atTime(10, 0).atZone(ZoneId.of("Europe/Berlin"))
        val next = p.copy(workEnabled = true).nextAlarm(now)
        assertEquals(anchor.plusDays(4).atTime(7, 0).atZone(now.zone), next)
    }
    @Test fun alarmUsesFreeTime() {
        val now = anchor.plusDays(2).atStartOfDay(ZoneId.of("Europe/Berlin"))
        assertEquals(now.plusHours(9), p.copy(freeEnabled = true).nextAlarm(now))
    }
    @Test fun noEnabledAlarms() { assertNull(p.nextAlarm(anchor.atStartOfDay(ZoneId.of("UTC")))) }
    @Test fun cycleRecordedAndPredicted() {
        val c = p.copy(cycleStarts = setOf(anchor))
        assertEquals(Phase.UNKNOWN, c.phase(anchor.minusDays(1)))
        assertEquals(Phase.PERIOD, c.phase(anchor))
        assertEquals(Phase.FERTILE, c.phase(anchor.plusDays(10)))
        assertEquals(Phase.OVULATION, c.phase(anchor.plusDays(14)))
        assertEquals(Phase.PREDICTED_PERIOD, c.phase(anchor.plusDays(28)))
        assertEquals(anchor.plusDays(28), c.predictedStart(anchor))
    }
    @Test fun historicalCyclesNotInvented() {
        val c = p.copy(cycleStarts = setOf(anchor, anchor.plusDays(35)))
        assertEquals(Phase.OTHER, c.phase(anchor.plusDays(28)))
    }
}
