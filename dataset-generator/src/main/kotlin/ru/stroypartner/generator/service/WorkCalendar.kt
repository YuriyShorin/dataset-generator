package ru.stroypartner.generator.service

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId

fun LocalDate.atMorning(): OffsetDateTime = atTime(10, 0).atZone(ZoneId.of("Europe/Moscow")).toOffsetDateTime()

/** Federal five-day calendar, resolutions 1314/2023, 1335/2024, 1466/2025. */
object WorkCalendar {
    private val extraOff =
        listOf(
            "2024-04-29",
            "2024-04-30",
            "2024-05-10",
            "2024-12-30",
            "2024-12-31",
            "2025-05-02",
            "2025-05-08",
            "2025-06-13",
            "2025-11-03",
            "2025-12-31",
            "2026-01-09",
            "2026-03-09",
            "2026-05-11",
            "2026-12-31",
        ).map(LocalDate::parse).toSet()
    private val extraWork = listOf("2024-04-27", "2024-11-02", "2024-12-28", "2025-11-01").map(LocalDate::parse).toSet()

    fun isWorkday(date: LocalDate): Boolean {
        require(date.year in 2024..2026) { "Нет проверенного календаря за ${date.year}" }
        val holiday =
            (date.monthValue == 1 && date.dayOfMonth <= 8) ||
                date.toString().substring(5) in setOf("02-23", "03-08", "05-01", "05-09", "06-12", "11-04")
        return date in extraWork || (!holiday && date !in extraOff && date.dayOfWeek !in setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY))
    }

    fun add(
        date: LocalDate,
        days: Int,
    ): LocalDate {
        var result = date
        var left = days
        while (left > 0) {
            result = result.plusDays(1)
            if (isWorkday(result)) left--
        }
        return result
    }

    fun between(
        start: LocalDate,
        end: LocalDate,
    ): Int =
        if (end <= start) {
            0
        } else {
            start
                .plusDays(1)
                .datesUntil(end.plusDays(1))
                .filter(::isWorkday)
                .count()
                .toInt()
        }
}
