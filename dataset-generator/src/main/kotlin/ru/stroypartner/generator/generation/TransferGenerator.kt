package ru.stroypartner.generator.generation

import ru.stroypartner.generator.calendar.BusinessTime
import ru.stroypartner.generator.calendar.WorkCalendar
import ru.stroypartner.generator.calendar.atMorning
import ru.stroypartner.generator.catalog.SalesTerritories
import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.constants.ScenarioTypes
import ru.stroypartner.generator.constants.TransferReasons
import ru.stroypartner.generator.constants.TransferStatuses
import ru.stroypartner.generator.entity.ClientAssignment
import ru.stroypartner.generator.entity.ClientTransfer
import ru.stroypartner.generator.entity.Manager
import ru.stroypartner.generator.model.ClientBehaviour
import ru.stroypartner.generator.model.ImplementationSchedule
import ru.stroypartner.generator.model.Scenario
import ru.stroypartner.generator.model.SyntheticDataset
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.random.Random

internal object TransferGenerator {
    fun generate(
        data: SyntheticDataset,
        config: GeneratorProperties,
        random: Random,
        index: Int,
        behaviour: ClientBehaviour,
    ) {
        val client = behaviour.client
        var manager =
            data.managers[index % config.managers].let { initial ->
                if (initial.terminationDate?.let { client.startDate >= it } == true) {
                    data.managers.first { it.terminationDate == null }
                } else {
                    initial
                }
            }
        val departure = manager.terminationDate
        var from = client.startDate.atMorning()
        val dates = mutableListOf<LocalDate>()
        val processScenarios = behaviour.scenarios.filter { it !in setOf(ScenarioTypes.STALE_CRM, ScenarioTypes.DISCOUNT_MARGIN) }
        if (processScenarios.isNotEmpty() || random.nextDouble() < config.transferFrequency) {
            val span = ChronoUnit.DAYS.between(config.start.plusMonths(3), config.cutoff.minusDays(95)).toInt()
            var date =
                if (ScenarioTypes.OVERLOAD in behaviour.scenarios) {
                    config.start.plusMonths(6).withDayOfMonth(1)
                } else {
                    config.start.plusMonths(3).plusDays(random.nextInt(maxOf(1, span)).toLong())
                }
            date = maxOf(date, client.startDate.plusDays(20))
            if (date <= config.cutoff.minusDays(90)) dates += date
            processScenarios.forEach { name ->
                val rule = config.anomalies.getValue(name)
                val first = maxOf(client.startDate.plusDays(1), rule.from)
                val last = minOf(rule.to.minusDays(if (name == ScenarioTypes.REPEATED_TRANSFER) 70 else 0), config.cutoff.minusDays(90))
                if (first <= last) {
                    val scenarioDate = date.coerceIn(first, last)
                    dates += scenarioDate
                    if (name == ScenarioTypes.REPEATED_TRANSFER) {
                        dates += scenarioDate.plusDays(35)
                        dates += scenarioDate.plusDays(70)
                    }
                }
            }
        }
        if (departure != null) {
            dates.removeAll { it < departure }
            dates += departure
        }
        dates.map(WorkCalendar::onOrAfter).distinct().sorted().forEach { date ->
            val schedule = ImplementationSchedule(config.implementationStart)
            val adoption = schedule.adoption(date, SalesTerritories.regions.indexOf(client.region), config.regions)
            val toBe =
                when (adoption) {
                    0.0 -> false
                    1.0 -> true
                    else -> random.nextDouble() < adoption
                }
            val load = { m: Manager ->
                data.assignments.count {
                    it.manager === m && it.validFrom <= date.atMorning() &&
                        (it.validTo == null || it.validTo!! > date.atMorning())
                }
            }
            val candidates = data.managers.filter { it !== manager && it.terminationDate == null }
            val next =
                if (ScenarioTypes.OVERLOAD in behaviour.scenarios && manager !== data.managers[0]) {
                    data.managers[0]
                } else {
                    if (toBe) {
                        candidates.minBy(load)
                    } else {
                        candidates[random.nextInt(candidates.size)]
                    }
                }
            val transferAt = BusinessTime.eventAt(date, random)
            data.assignments += ClientAssignment(client, manager, from, transferAt)
            val active = behaviour.scenarios.filter { name -> config.anomalies[name]!!.let { date in it.from..it.to } }.toSet()
            val complete = ScenarioTypes.INCOMPLETE !in active && random.nextDouble() < if (toBe) 0.96 else 0.60
            val action =
                ScenarioTypes.DECLINE_WITH_SLA in active ||
                    (ScenarioTypes.MISSING_ACTION !in active && random.nextDouble() < if (toBe) 0.98 else 0.88)
            val accepted = random.nextDouble() < if (toBe) 0.95 else 0.75
            val transfer =
                ClientTransfer(
                    client,
                    manager,
                    next,
                    transferAt,
                    if (accepted) transferAt.plusMinutes(random.nextLong(15, 91)) else null,
                    if (manager.terminationDate == date) {
                        TransferReasons.DISMISSAL
                    } else {
                        listOf(TransferReasons.VACATION, TransferReasons.INTERNAL_TRANSFER, TransferReasons.REDISTRIBUTION).random(random)
                    },
                    if (accepted) TransferStatuses.ACCEPTED else TransferStatuses.TRANSFERRED,
                    if (toBe) "TO_BE" else "AS_IS",
                    complete,
                    complete || random.nextBoolean(),
                    random.nextDouble() < 0.95,
                    action,
                    date.plusDays(25),
                    data.implementationProjects.single(),
                    schedule.phase(date),
                    BigDecimal.valueOf(adoption).setScale(6, RoundingMode.HALF_UP),
                )
            data.transfers += transfer
            active.filter { it !in setOf(ScenarioTypes.STALE_CRM, ScenarioTypes.DISCOUNT_MARGIN) }.forEach { name ->
                val rule = config.anomalies.getValue(name)
                data.scenarios +=
                    Scenario(
                        name,
                        client,
                        transfer,
                        next,
                        date,
                        minOf(date.plusDays(90), rule.to, config.cutoff),
                        rule.strength,
                        "frequency=${rule.frequency}; process=${transfer.processVersion}",
                    )
            }
            from = transferAt
            manager = next
        }
        data.assignments += ClientAssignment(client, manager, from, null)
        behaviour.scenarios.filter { it in setOf(ScenarioTypes.STALE_CRM, ScenarioTypes.DISCOUNT_MARGIN) }.forEach { name ->
            val rule = config.anomalies.getValue(name)
            val onset = maxOf(config.start.plusMonths(12), rule.from, client.startDate)
            val lastDate = minOf(rule.to, config.cutoff)
            if (onset <= lastDate) {
                data.scenarios +=
                    Scenario(
                        name,
                        client,
                        null,
                        null,
                        onset,
                        minOf(rule.to, config.cutoff),
                        rule.strength,
                        "frequency=${rule.frequency}; base=previous calendar year",
                    )
            }
        }
    }
}
