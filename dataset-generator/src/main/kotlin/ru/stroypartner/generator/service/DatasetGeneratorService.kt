package ru.stroypartner.generator.service

import org.springframework.stereotype.Service
import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.config.scenarioTypes
import ru.stroypartner.generator.entity.Client
import ru.stroypartner.generator.entity.ClientAssignment
import ru.stroypartner.generator.entity.ClientTransfer
import ru.stroypartner.generator.entity.ContactTask
import ru.stroypartner.generator.entity.Deal
import ru.stroypartner.generator.entity.DealStageHistory
import ru.stroypartner.generator.entity.Manager
import ru.stroypartner.generator.entity.Product
import ru.stroypartner.generator.entity.Sale
import ru.stroypartner.generator.model.Scenario
import ru.stroypartner.generator.model.SyntheticDataset
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.cos
import kotlin.random.Random

fun money(value: BigDecimal): BigDecimal = value.setScale(2, RoundingMode.HALF_UP)

private data class Behaviour(
    val client: Client,
    val size: Double,
    val frequency: Double,
    val lifecycle: Int,
    val assortment: List<Product>,
    val scenarios: Set<String>,
)

@Service
class DatasetGeneratorService {
    fun generate(config: GeneratorProperties): SyntheticDataset {
        val random = Random(config.seed)
        val data = SyntheticDataset()
        config.start.datesUntil(config.end.plusDays(1)).forEach { data.calendar[it] = WorkCalendar.isWorkday(it) }
        repeat(config.managers) { i ->
            data.managers += Manager("Менеджер ${i + 1}", "Группа ${i % config.regions + 1}", config.start.minusYears(1), null)
        }
        repeat(config.products) { i ->
            val category = listOf("adhesive", "plaster", "putty")[i % 3]
            data.products += Product("СтройПартнёр $category ${i + 1}", category, "bag")
        }
        val behaviours =
            (0 until config.clients).map { i ->
                val lifecycle = i % 10 // 0: new; 1: stopped; 2: irregular; others: regular.
                val clientStart = if (lifecycle == 0) config.start.plusMonths(8).plusDays((i % 20).toLong()) else config.start
                val type = listOf("federal_chain", "regional_chain", "store", "dealer")[i % 4]
                val channel = if (type == "dealer") "dealer" else "direct"
                val client = Client(type, channel, "Регион ${i % config.regions + 1}", clientStart)
                data.clients += client
                val scenarios =
                    scenarioTypes
                        .filter { name ->
                            val rule = config.anomalies[name]
                            rule != null && rule.frequency > 0 && rule.strength > 0 &&
                                rule.from <= config.cutoff && rule.to >= clientStart &&
                                i % 5 != 4 && random.nextDouble() < rule.frequency
                        }.toMutableSet()
                // An on-time conversation and absence of any first-contact task are mutually exclusive.
                if ("decline_with_sla" in scenarios) scenarios.removeAll(setOf("missing_action", "late_contact", "failed_attempt"))
                // Keep the discount experiment interpretable: demand collapse from stale CRM is a separate cohort.
                if ("discount_margin" in scenarios) scenarios.remove("stale_crm")
                val size = (if (i % 4 < 2) 300.0 else 130.0) * random.nextDouble(0.5, 2.0)
                Behaviour(
                    client,
                    size,
                    if (lifecycle == 2) 0.40 else random.nextDouble(0.78, 0.98),
                    lifecycle,
                    data.products.shuffled(random).take(random.nextInt(2, minOf(7, config.products) + 1)),
                    scenarios,
                )
            }
        // Build all responsibility timelines before deriving loads or purchase outcomes.
        behaviours.forEachIndexed { i, behaviour -> planTransfers(data, config, random, i, behaviour) }
        rebalanceChronologically(data, random)
        behaviours.forEach { behaviour -> planTasks(data, config, random, behaviour) }
        behaviours.forEach { behaviour -> planPurchases(data, config, random, behaviour) }
        AbcCalculator.populate(data, config)
        DatasetValidator.validate(data, config)
        data.metrics = DatasetReport.calculate(data, config)
        data.scenarios.forEach { scenario -> scenario.observed = DatasetReport.scenarioResult(data, scenario) }
        return data
    }

    private fun planTransfers(
        data: SyntheticDataset,
        config: GeneratorProperties,
        random: Random,
        index: Int,
        b: Behaviour,
    ) {
        val client = b.client
        var manager = data.managers[index % config.managers]
        var from = client.startDate.atMorning()
        val dates = mutableListOf<LocalDate>()
        val processScenarios = b.scenarios.filter { it !in setOf("stale_crm", "discount_margin") }
        if (processScenarios.isNotEmpty() || random.nextDouble() < config.transferFrequency) {
            val span = ChronoUnit.DAYS.between(config.start.plusMonths(3), config.cutoff.minusDays(95)).toInt()
            var date =
                if ("overload" in b.scenarios) {
                    config.start.plusMonths(6).withDayOfMonth(1)
                } else {
                    config.start.plusMonths(3).plusDays(random.nextInt(maxOf(1, span)).toLong())
                }
            date = maxOf(date, client.startDate.plusDays(20))
            if (date <= config.cutoff.minusDays(90)) dates += date
            processScenarios.forEach { name ->
                val rule = config.anomalies.getValue(name)
                val first = maxOf(client.startDate.plusDays(1), rule.from)
                val last = minOf(rule.to.minusDays(if (name == "repeated_transfer") 70 else 0), config.cutoff.minusDays(90))
                if (first <= last) {
                    val scenarioDate = date.coerceIn(first, last)
                    dates += scenarioDate
                    if (name == "repeated_transfer") {
                        dates += scenarioDate.plusDays(35)
                        dates += scenarioDate.plusDays(70)
                    }
                }
            }
        }
        dates.distinct().sorted().forEach { date ->
            val toBe = date >= config.toBe
            val load = { m: Manager ->
                data.assignments.count {
                    it.manager === m && it.validFrom <= date.atMorning() &&
                        (it.validTo == null || it.validTo!! > date.atMorning())
                }
            }
            val candidates = data.managers.filter { it !== manager }
            val next =
                if ("overload" in b.scenarios && manager !== data.managers[0]) {
                    data.managers[0]
                } else {
                    if (toBe) {
                        candidates.minBy(load)
                    } else {
                        candidates[random.nextInt(candidates.size)]
                    }
                }
            data.assignments += ClientAssignment(client, manager, from, date.atMorning())
            val active = b.scenarios.filter { name -> config.anomalies[name]!!.let { date in it.from..it.to } }.toSet()
            val complete = "incomplete" !in active && random.nextDouble() < if (toBe) 0.96 else 0.60
            val action = "decline_with_sla" in active || ("missing_action" !in active && random.nextDouble() < if (toBe) 0.98 else 0.88)
            val accepted = random.nextDouble() < if (toBe) 0.95 else 0.75
            val transfer =
                ClientTransfer(
                    client,
                    manager,
                    next,
                    date.atMorning(),
                    if (accepted) date.atMorning().plusHours(2) else null,
                    "redistribution",
                    if (accepted) "accepted" else "transferred",
                    if (toBe) "TO_BE" else "AS_IS",
                    complete,
                    complete || random.nextBoolean(),
                    random.nextDouble() < 0.95,
                    action,
                    date.plusDays(25),
                )
            data.transfers += transfer
            active.filter { it !in setOf("stale_crm", "discount_margin") }.forEach { name ->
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
            from = date.atMorning()
            manager = next
        }
        data.assignments += ClientAssignment(client, manager, from, null)
        b.scenarios.filter { it in setOf("stale_crm", "discount_margin") }.forEach { name ->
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

    private fun rebalanceChronologically(
        data: SyntheticDataset,
        random: Random,
    ) {
        val portfolio =
            data.assignments
                .groupBy { it.client }
                .mapValues { (_, periods) ->
                    periods.minBy { it.validFrom }.manager
                }.toMutableMap()
        data.transfers.sortedBy { it.transferDate }.forEach { transfer ->
            val previous = data.assignments.single { it.client === transfer.client && it.validTo == transfer.transferDate }
            val following = data.assignments.single { it.client === transfer.client && it.validFrom == transfer.transferDate }
            transfer.oldManager = previous.manager
            val candidates = data.managers.filter { it !== previous.manager }
            val overload = data.scenarios.any { it.transfer === transfer && it.type == "overload" }
            val next =
                when {
                    overload && data.managers.first() !== previous.manager -> data.managers.first()
                    transfer.processVersion == "TO_BE" ->
                        candidates.minBy { manager ->
                            portfolio.count { (client, owner) ->
                                client !== transfer.client && owner === manager && client.startDate.atMorning() <= transfer.transferDate
                            }
                        }
                    else -> candidates[random.nextInt(candidates.size)]
                }
            transfer.newManager = next
            following.manager = next
            portfolio[transfer.client] = next
            data.scenarios.filter { it.transfer === transfer }.forEach { it.manager = next }
        }
    }

    private fun planTasks(
        data: SyntheticDataset,
        config: GeneratorProperties,
        random: Random,
        b: Behaviour,
    ) {
        data.transfers.filter { it.client === b.client }.forEach { transfer ->
            if (transfer.nextActionSet != true) return@forEach
            val date = transfer.transferDate.toLocalDate()
            val active = data.scenarios.filter { it.transfer === transfer }.associateBy { it.type }
            val load =
                data.assignments.count {
                    it.manager === transfer.newManager && it.validFrom <= transfer.transferDate &&
                        (it.validTo == null || it.validTo!! > transfer.transferDate)
                }
            val overloaded = load > config.clients.toDouble() / config.managers * 1.6
            val late =
                "late_contact" in active || "repeated_transfer" in active ||
                    (
                        "decline_with_sla" !in active &&
                            (overloaded || random.nextDouble() < if (transfer.processVersion == "TO_BE") 0.08 else 0.35)
                    )
            val strength = active["late_contact"]?.strength ?: active["overload"]?.strength ?: active["repeated_transfer"]?.strength ?: 1.0
            val days =
                if ("decline_with_sla" in
                    active
                ) {
                    1
                } else if (late) {
                    (random.nextInt(7, 15) * strength).toInt().coerceAtLeast(3)
                } else {
                    random.nextInt(1, 3)
                }
            val completed = WorkCalendar.add(date, days).atMorning()
            val nextTransfer =
                data.transfers
                    .firstOrNull { it.client === b.client && it.transferDate > transfer.transferDate }
                    ?.transferDate
            val finished =
                completed.toLocalDate() <= config.cutoff && (nextTransfer == null || completed < nextTransfer) &&
                    (random.nextDouble() > 0.04 || "decline_with_sla" in active)
            val failed = "failed_attempt" in active
            data.tasks +=
                ContactTask(
                    transfer,
                    b.client,
                    transfer.newManager,
                    "first_contact",
                    transfer.transferDate,
                    WorkCalendar.add(date, 2).atMorning(),
                    if (finished) completed else null,
                    if (finished && !failed) completed.minusMinutes(10) else null,
                    if (finished) "completed" else "open",
                    if (!finished) {
                        null
                    } else if (failed) {
                        "Не удалось связаться; разговор не состоялся"
                    } else {
                        "Следующая закупка обсуждена"
                    },
                )
            val retryChance = (0.75 - 0.25 * (active["failed_attempt"]?.strength ?: 1.0)).coerceIn(0.0, 1.0)
            if (finished && failed && random.nextDouble() < retryChance) {
                val follow = WorkCalendar.add(completed.toLocalDate(), 2).atMorning()
                val done = follow.toLocalDate() <= config.cutoff && (nextTransfer == null || follow < nextTransfer)
                data.tasks +=
                    ContactTask(
                        transfer,
                        b.client,
                        transfer.newManager,
                        "follow_up",
                        completed,
                        follow,
                        if (done) follow else null,
                        if (done) follow else null,
                        if (done) "completed" else "open",
                        if (done) "Разговор после повторной попытки" else null,
                    )
            }
        }
    }

    private fun planPurchases(
        data: SyntheticDataset,
        config: GeneratorProperties,
        random: Random,
        b: Behaviour,
    ) {
        var month = b.client.startDate.withDayOfMonth(1)
        while (month <= config.cutoff) {
            val createdDate = maxOf(month.plusDays(random.nextInt(2, 9).toLong()), b.client.startDate)
            if (createdDate > config.cutoff) break
            val latest = data.transfers.lastOrNull { it.client === b.client && it.transferDate <= createdDate.atMorning() }
            val recent = latest?.takeIf { it.transferDate.toLocalDate().plusDays(90) >= createdDate }
            val incomplete = recent?.let { it.historyComplete != true || it.termsComplete != true } == true
            val contact =
                recent?.let { t ->
                    data.tasks
                        .filter { it.transfer === t }
                        .mapNotNull { it.contactAt }
                        .minOrNull()
                }
            val unattended =
                recent != null && createdDate > WorkCalendar.add(recent.transferDate.toLocalDate(), 2) &&
                    (contact == null || contact > WorkCalendar.add(recent.transferDate.toLocalDate(), 2).atMorning())
            val scenarios = data.scenarios.filter { it.client === b.client && createdDate in it.from..it.to }.associateBy { it.type }
            val stale = scenarios["stale_crm"]
            val margin = scenarios["discount_margin"]
            val decline = scenarios["decline_with_sla"]
            val seasonal = 1.0 + config.seasonality * cos((createdDate.monthValue - 7) * Math.PI / 6)
            val stopped = b.lifecycle == 1 && createdDate >= config.start.plusMonths(15)
            var chance = b.frequency * (0.85 + 0.15 * seasonal)
            if (unattended) {
                chance *=
                    (1.0 - 0.35 * (scenarios["late_contact"]?.strength ?: scenarios["missing_action"]?.strength ?: 1.0)).coerceAtLeast(0.05)
            }
            if (decline != null) chance *= (1.0 - 0.5 * decline.strength).coerceAtLeast(0.05)
            if (stale != null) chance *= 0.25
            if (stopped || random.nextDouble() > chance) {
                month = month.plusMonths(1)
                continue
            }
            val manager =
                data.assignments
                    .single {
                        it.client === b.client && it.validFrom <= createdDate.atMorning() &&
                            (it.validTo == null || it.validTo!! > createdDate.atMorning())
                    }.manager
            val load =
                data.assignments.count {
                    it.manager === manager && it.validFrom <= createdDate.atMorning() &&
                        (it.validTo == null || it.validTo!! > createdDate.atMorning())
                }
            val incompleteDelay = if (incomplete) (3 * (scenarios["incomplete"]?.strength ?: 1.0)).toInt().coerceAtLeast(1) else 0
            val overloadDelay =
                if (load >
                    config.clients.toDouble() / config.managers * 1.6
                ) {
                    (2 * (scenarios["overload"]?.strength ?: 1.0)).toInt()
                } else {
                    0
                }
            val delay = 1 + incompleteDelay + overloadDelay
            val win =
                random.nextDouble() <
                    (0.90 - if (incomplete) 0.23 * (scenarios["incomplete"]?.strength ?: 1.0) else 0.0).coerceIn(0.05, 0.98)
            val stageNames =
                if (win) {
                    listOf(
                        "request",
                        "proposal",
                        "negotiation",
                        "confirmed_order",
                    )
                } else {
                    listOf("request", "proposal", "negotiation")
                }
            val closeDate = WorkCalendar.add(createdDate, stageNames.size * delay)
            val closed = closeDate <= config.cutoff
            val actualStages = stageNames.filterIndexed { index, _ -> WorkCalendar.add(createdDate, index * delay) <= config.cutoff }
            val volume =
                b.size * seasonal * (1.0 + (random.nextDouble() * 2 - 1) * config.noise) *
                    (
                        if (stale !=
                            null
                        ) {
                            (1.0 - 0.95 * stale.strength).coerceAtLeast(0.02)
                        } else if ("stale_crm" in b.scenarios) {
                            6.0
                        } else {
                            1.0
                        }
                    ) *
                    (if (margin != null) 1.0 + 1.5 * margin.strength else 1.0) *
                    (if (decline != null) (1.0 - 0.45 * decline.strength).coerceAtLeast(0.05) else 1.0)
            val deal =
                Deal(
                    b.client,
                    manager,
                    createdDate.atMorning(),
                    money(BigDecimal.valueOf(volume) * BigDecimal("500")),
                    actualStages.last(),
                    if (!closed) {
                        "open"
                    } else if (win) {
                        "won"
                    } else {
                        "lost"
                    },
                    if (closed) closeDate.atMorning() else null,
                    if (closed && !win) "Условия не согласованы" else null,
                )
            data.deals += deal
            actualStages.forEachIndexed { index, stage ->
                data.stages +=
                    DealStageHistory(
                        deal,
                        stage,
                        WorkCalendar.add(createdDate, index * delay).atMorning(),
                        if (index == actualStages.lastIndex &&
                            !closed
                        ) {
                            null
                        } else {
                            WorkCalendar.add(createdDate, (index + 1) * delay).atMorning()
                        },
                        manager,
                    )
            }
            if (closed && win && random.nextDouble() > 0.04) {
                val order = data.deals.size.toLong()
                val items = b.assortment.take(random.nextInt(2, b.assortment.size + 1))
                repeat(2) { part ->
                    val shipment = WorkCalendar.add(closeDate, 2 + part * 4)
                    if (shipment <= config.cutoff) {
                        items.forEach { product ->
                            val price = BigDecimal.valueOf(350L + data.products.indexOf(product) * 13L).setScale(2)
                            val quantity =
                                BigDecimal
                                    .valueOf(
                                        volume / (items.size * 2),
                                    ).setScale(3, RoundingMode.HALF_UP)
                                    .max(BigDecimal("0.001"))
                            val gross = money(quantity * price)
                            val discountRate =
                                if (margin !=
                                    null
                                ) {
                                    (0.35 + 0.10 * margin.strength).coerceAtMost(0.80)
                                } else {
                                    0.04 + random.nextDouble() * 0.03
                                }
                            val discount = money(gross * BigDecimal.valueOf(discountRate))
                            data.sales +=
                                Sale(
                                    order * 2 + part,
                                    order,
                                    deal,
                                    b.client,
                                    closeDate,
                                    shipment,
                                    product,
                                    quantity,
                                    price,
                                    discount,
                                    gross - discount,
                                    money(gross * BigDecimal("0.72")),
                                )
                        }
                    }
                }
            }
            month = month.plusMonths(1)
        }
    }
}
