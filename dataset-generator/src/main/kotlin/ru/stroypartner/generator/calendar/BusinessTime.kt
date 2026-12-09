package ru.stroypartner.generator.calendar

import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import kotlin.random.Random

object BusinessTime {
    val zone: ZoneId = ZoneId.of("Europe/Moscow")

    fun eventAt(
        date: LocalDate,
        random: Random,
    ): OffsetDateTime =
        date
            .atTime(9, 0)
            .plusMinutes(random.nextLong(0, 451))
            .atZone(zone)
            .toOffsetDateTime()

    fun endOfDay(date: LocalDate): OffsetDateTime = date.atTime(18, 0).atZone(zone).toOffsetDateTime()
}

fun LocalDate.atMorning(): OffsetDateTime = atTime(10, 0).atZone(BusinessTime.zone).toOffsetDateTime()
