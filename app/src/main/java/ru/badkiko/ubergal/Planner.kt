package ru.badkiko.ubergal

import java.time.*
import java.time.temporal.ChronoUnit

enum class Shift { WORK, FREE }
enum class Phase { PERIOD, PREDICTED_PERIOD, OVULATION, FERTILE, OTHER, UNKNOWN }
enum class Palette { DYNAMIC, EXPRESSIVE, MONO }
enum class Appearance { SYSTEM, LIGHT, DARK }

data class Plan(
    val anchor: LocalDate = LocalDate.now(),
    val overrides: Map<LocalDate, Shift> = emptyMap(),
    val workAlarm: LocalTime = LocalTime.of(7, 0),
    val freeAlarm: LocalTime = LocalTime.of(9, 0),
    val workEnabled: Boolean = false,
    val freeEnabled: Boolean = false,
    val vibrate: Boolean = true,
    val ringtone: String = "",
    val cycleStarts: Set<LocalDate> = emptySet(),
    val cycleLength: Int = 28,
    val periodLength: Int = 5,
    val palette: Palette = Palette.DYNAMIC,
    val appearance: Appearance = Appearance.SYSTEM,
    val widgetCycle: Boolean = false
) {
    fun shift(date: LocalDate): Shift = overrides[date] ?: if (
        Math.floorMod(ChronoUnit.DAYS.between(anchor, date), 4L) < 2L
    ) Shift.WORK else Shift.FREE

    fun nextShift(date: LocalDate, target: Shift): LocalDate? =
        (0L..366L).map(date::plusDays).firstOrNull { shift(it) == target }

    fun nextAlarm(now: ZonedDateTime = ZonedDateTime.now()): ZonedDateTime? {
        for (i in 0L..366L) {
            val day = now.toLocalDate().plusDays(i)
            val work = shift(day) == Shift.WORK
            if (if (work) !workEnabled else !freeEnabled) continue
            val candidate = day.atTime(if (work) workAlarm else freeAlarm).atZone(now.zone)
            if (candidate.isAfter(now)) return candidate
        }
        return null
    }

    fun predictedStart(today: LocalDate): LocalDate? {
        val last = cycleStarts.filter { !it.isAfter(today) }.maxOrNull() ?: return null
        val days = ChronoUnit.DAYS.between(last, today)
        return last.plusDays((days / cycleLength + 1) * cycleLength)
    }

    fun phase(date: LocalDate): Phase {
        val start = cycleStarts.filter { !it.isAfter(date) }.maxOrNull() ?: return Phase.UNKNOWN
        val elapsed = ChronoUnit.DAYS.between(start, date)
        if (elapsed < periodLength) return Phase.PERIOD
        // Do not retrospectively invent a cycle between two recorded starts.
        if (cycleStarts.any { it.isAfter(date) }) return Phase.OTHER
        val day = (elapsed % cycleLength).toInt()
        val ovulation = cycleLength - 14
        return when {
            day < periodLength -> Phase.PREDICTED_PERIOD
            day == ovulation -> Phase.OVULATION
            day in (ovulation - 5).coerceAtLeast(0)..(ovulation + 1) -> Phase.FERTILE
            else -> Phase.OTHER
        }
    }
}
