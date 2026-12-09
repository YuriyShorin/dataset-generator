package ru.stroypartner.generator.model

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Calendar weeks of the presentation, with one extra week each for CRM and pilot. */
class ImplementationSchedule(
    val start: LocalDate,
) {
    val plannedEnd: LocalDate = start.plusWeeks(16).minusDays(1)
    val pilotStart: LocalDate = start.plusWeeks(9)
    val rolloutStart: LocalDate = start.plusWeeks(14)
    val actualEnd: LocalDate = start.plusWeeks(18).minusDays(1)
    val stableStart: LocalDate = actualEnd.plusDays(1)

    fun phase(date: LocalDate): String =
        when {
            date < start -> "AS_IS"
            date < stableStart -> "IMPLEMENTATION"
            else -> "TO_BE"
        }

    fun adoption(
        date: LocalDate,
        regionIndex: Int,
        regions: Int,
    ): Double {
        val begins =
            if (regionIndex == 0) {
                pilotStart
            } else {
                rolloutStart.plusDays((regionIndex - 1) * 14L / maxOf(1, regions - 1))
            }
        if (date < begins) return 0.0
        if (date >= stableStart) return 1.0
        val elapsed = ChronoUnit.DAYS.between(begins, date).toDouble()
        val duration = ChronoUnit.DAYS.between(begins, stableStart).toDouble()
        return (0.25 + 0.75 * elapsed / duration).coerceIn(0.0, 1.0)
    }
}
