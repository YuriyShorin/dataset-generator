package ru.stroypartner.generator.generation

import ru.stroypartner.generator.calendar.BusinessTime
import ru.stroypartner.generator.calendar.WorkCalendar
import ru.stroypartner.generator.calendar.atMorning
import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.constants.DealStages
import ru.stroypartner.generator.constants.ScenarioTypes
import ru.stroypartner.generator.model.ClientBehaviour
import ru.stroypartner.generator.model.ClientLifecycle
import ru.stroypartner.generator.model.PurchasePlan
import ru.stroypartner.generator.model.SyntheticDataset
import kotlin.math.cos
import kotlin.random.Random

internal object PurchaseGenerator {
    fun generate(
        data: SyntheticDataset,
        config: GeneratorProperties,
        random: Random,
        behaviour: ClientBehaviour,
    ) {
        var month = maxOf(behaviour.client.startDate, config.start).withDayOfMonth(1)
        while (month <= config.cutoff) {
            val sampledDate = month.plusDays(random.nextInt(month.lengthOfMonth()).toLong())
            val createdDate = WorkCalendar.onOrAfter(maxOf(sampledDate, behaviour.client.startDate, config.start))
            if (createdDate > config.cutoff) break
            val createdAt = maxOf(BusinessTime.eventAt(createdDate, random), behaviour.client.startDate.atMorning())
            val latest = data.transfers.lastOrNull { it.client === behaviour.client && it.transferDate <= createdAt }
            val recent = latest?.takeIf { it.transferDate.toLocalDate().plusDays(90) >= createdDate }
            val incomplete = recent?.let { it.historyComplete != true || it.termsComplete != true } == true
            val contact =
                recent?.let { t ->
                    data.tasks
                        .filter { it.transfer === t }
                        .mapNotNull { it.contactAt }
                        .minOrNull()
                }
            val contactDeadline = recent?.let { BusinessTime.endOfDay(WorkCalendar.add(it.transferDate.toLocalDate(), 2)) }
            val unattended =
                contactDeadline != null && createdAt > contactDeadline &&
                    (contact == null || contact > contactDeadline)
            val scenarios =
                data.scenarios
                    .filter {
                        it.client === behaviour.client && createdDate in it.from..it.to
                    }.associateBy { it.type }
            val stale = scenarios[ScenarioTypes.STALE_CRM]
            val margin = scenarios[ScenarioTypes.DISCOUNT_MARGIN]
            val decline = scenarios[ScenarioTypes.DECLINE_WITH_SLA]
            val seasonal = 1.0 + config.seasonality * cos((createdDate.monthValue - 7) * Math.PI / 6)
            val stopped = behaviour.lifecycle == ClientLifecycle.STOPPED && createdDate >= config.start.plusMonths(15)
            var chance = behaviour.frequency * (0.85 + 0.15 * seasonal)
            if (unattended) {
                val contactStrength =
                    scenarios[ScenarioTypes.LATE_CONTACT]?.strength
                        ?: scenarios[ScenarioTypes.MISSING_ACTION]?.strength ?: 1.0
                chance *=
                    (
                        1.0 -
                            0.35 *
                            contactStrength
                    ).coerceAtLeast(0.05)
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
                        it.client === behaviour.client && it.validFrom <= createdAt &&
                            (it.validTo == null || it.validTo!! > createdAt)
                    }.manager
            val load =
                data.assignments.count {
                    it.manager === manager && it.validFrom <= createdAt &&
                        (it.validTo == null || it.validTo!! > createdAt)
                }
            val incompleteDelay =
                if (incomplete) {
                    (3 * (scenarios[ScenarioTypes.INCOMPLETE]?.strength ?: 1.0)).toInt().coerceAtLeast(
                        1,
                    )
                } else {
                    0
                }
            val overloadDelay =
                if (load >
                    config.clients.toDouble() / config.managers * 1.6
                ) {
                    (2 * (scenarios[ScenarioTypes.OVERLOAD]?.strength ?: 1.0)).toInt()
                } else {
                    0
                }
            val delay = 1 + incompleteDelay + overloadDelay
            val win =
                random.nextDouble() <
                    (0.90 - if (incomplete) 0.23 * (scenarios[ScenarioTypes.INCOMPLETE]?.strength ?: 1.0) else 0.0).coerceIn(0.05, 0.98)
            val stageNames =
                if (win) {
                    listOf(
                        DealStages.REQUEST,
                        DealStages.PROPOSAL,
                        DealStages.NEGOTIATION,
                        DealStages.CONFIRMED_ORDER,
                    )
                } else {
                    listOf(DealStages.REQUEST, DealStages.PROPOSAL, DealStages.NEGOTIATION)
                }
            val closeDate = WorkCalendar.add(createdDate, stageNames.size * delay)
            val closed = closeDate <= config.cutoff
            val actualStages = stageNames.filterIndexed { index, _ -> WorkCalendar.add(createdDate, index * delay) <= config.cutoff }
            val volume =
                behaviour.size * seasonal * (1.0 + (random.nextDouble() * 2 - 1) * config.noise) *
                    (
                        if (stale !=
                            null
                        ) {
                            (1.0 - 0.95 * stale.strength).coerceAtLeast(0.02)
                        } else if (ScenarioTypes.STALE_CRM in behaviour.scenarios) {
                            6.0
                        } else {
                            1.0
                        }
                    ) *
                    (if (margin != null) 1.0 + 1.5 * margin.strength else 1.0) *
                    (if (decline != null) (1.0 - 0.45 * decline.strength).coerceAtLeast(0.05) else 1.0)
            val plan =
                PurchasePlan(
                    client = behaviour.client,
                    manager = manager,
                    createdAt = createdAt,
                    closeDate = closeDate,
                    stages = actualStages,
                    closedAt = if (closed) BusinessTime.eventAt(closeDate, random) else null,
                    won = win,
                    stageDelay = delay,
                    volume = volume,
                    assortment = behaviour.assortment,
                    marginScenario = margin,
                )
            val deal = DealGenerator.generate(data, plan, config, random)
            if (closed && win && random.nextDouble() > 0.04) {
                ShipmentGenerator.generate(data, config, random, plan, deal)
            }
            month = month.plusMonths(1)
        }
    }
}
