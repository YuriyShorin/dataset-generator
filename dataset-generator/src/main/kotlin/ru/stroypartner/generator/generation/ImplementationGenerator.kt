package ru.stroypartner.generator.generation

import ru.stroypartner.generator.calculation.Money
import ru.stroypartner.generator.calendar.WorkCalendar
import ru.stroypartner.generator.catalog.SalesTerritories
import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.entity.ImplementationProgress
import ru.stroypartner.generator.entity.ImplementationProject
import ru.stroypartner.generator.entity.ImplementationWorkPackage
import ru.stroypartner.generator.model.ImplementationSchedule
import ru.stroypartner.generator.model.SyntheticDataset
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import kotlin.math.floor
import kotlin.math.sqrt
import kotlin.random.Random

internal object ImplementationGenerator {
    fun populate(
        data: SyntheticDataset,
        config: GeneratorProperties,
    ) {
        val schedule = ImplementationSchedule(config.implementationStart)
        val project =
            ImplementationProject(
                "Внедрение регламента передачи B2B-клиентов",
                schedule.start,
                schedule.plannedEnd,
                schedule.start.takeIf { it <= config.cutoff },
                schedule.actualEnd.takeIf { it <= config.cutoff },
                SalesTerritories.regions.first(),
            )
        data.implementationProjects += project
        val names = listOf("Анализ AS-IS", "Регламент передачи", "Настройка CRM", "Пилот", "Масштабирование")
        val criteria =
            listOf("Согласованы требования", "Утверждён регламент", "Пройдены тесты", "Приняты результаты пилота", "Клиенты переведены")
        val budgets = listOf("200000.00", "300000.00", "700000.00", "400000.00", "400000.00")
        val plannedWeeks = listOf(0 to 2, 2 to 4, 4 to 8, 8 to 12, 12 to 16)
        val actualWeeks = listOf(0 to 2, 2 to 4, 4 to 9, 9 to 14, 14 to 18)
        val costFactors = listOf(1.02, 0.97, 1.18, 1.12, 1.08)
        // An independent stream keeps project accounting from changing client behaviour draws.
        val random = Random(config.seed xor 731003)
        val reportDates = sortedSetOf<LocalDate>()
        if (schedule.start.minusDays(1) >= config.start && schedule.start.minusDays(1) <= config.cutoff) {
            reportDates += schedule.start.minusDays(1)
        }
        var date = schedule.start.plusDays(6)
        while (date <= config.cutoff) {
            reportDates += date
            date = date.plusWeeks(1)
        }
        if (config.cutoff >= schedule.start) reportDates += config.cutoff
        val finalCosts =
            names.indices.map { index ->
                val plannedStart = schedule.start.plusWeeks(plannedWeeks[index].first.toLong())
                val plannedEnd = schedule.start.plusWeeks(plannedWeeks[index].second.toLong()).minusDays(1)
                val actualStart = schedule.start.plusWeeks(actualWeeks[index].first.toLong())
                val actualEnd = schedule.start.plusWeeks(actualWeeks[index].second.toLong()).minusDays(1)
                val workPackage =
                    ImplementationWorkPackage(
                        project,
                        index + 1,
                        names[index],
                        criteria[index],
                        plannedStart,
                        plannedEnd,
                        actualStart.takeIf { it <= config.cutoff },
                        actualEnd.takeIf { it <= config.cutoff },
                        BigDecimal(budgets[index]),
                    )
                data.implementationPackages += workPackage
                Money.round(workPackage.budget * BigDecimal.valueOf(costFactors[index] + random.nextDouble(-0.02, 0.02)))
            }
        // One report date is completed for every package before moving to the next date.
        reportDates.forEach { reportDate ->
            data.implementationPackages.forEachIndexed { index, workPackage ->
                val actualStart = schedule.start.plusWeeks(actualWeeks[index].first.toLong())
                val actualEnd = schedule.start.plusWeeks(actualWeeks[index].second.toLong()).minusDays(1)
                val planned = fraction(workPackage.plannedStart, workPackage.plannedEnd, reportDate)
                val actual = fraction(actualStart, actualEnd, reportDate)
                // Twenty equal weighted, accepted work units per package; spending is independent.
                val completed = BigDecimal.valueOf(floor(actual * 20 + 1e-9) / 20).setScale(6, RoundingMode.HALF_UP)
                val spending = 0.65 * actual + 0.35 * sqrt(actual)
                data.implementationProgress +=
                    ImplementationProgress(
                        workPackage,
                        reportDate,
                        BigDecimal.valueOf(planned).setScale(6, RoundingMode.HALF_UP),
                        completed,
                        Money.round(finalCosts[index] * BigDecimal.valueOf(spending)),
                    )
            }
        }
    }

    private fun fraction(
        start: LocalDate,
        end: LocalDate,
        date: LocalDate,
    ): Double {
        if (date < start) return 0.0
        if (date >= end) return 1.0
        val total = start.datesUntil(end.plusDays(1)).filter(WorkCalendar::isWorkday).count()
        val elapsed = start.datesUntil(date.plusDays(1)).filter(WorkCalendar::isWorkday).count()
        // Acceptance occurs at the end of the calendar week, even if its last workday is earlier.
        return (elapsed.toDouble() / maxOf(1, total)).coerceAtMost(0.999999)
    }
}
