package ru.stroypartner.generator.generation

import ru.stroypartner.generator.calculation.Money
import ru.stroypartner.generator.calculation.ProductPriceCalculator
import ru.stroypartner.generator.calendar.BusinessTime
import ru.stroypartner.generator.calendar.WorkCalendar
import ru.stroypartner.generator.catalog.BusinessTexts
import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.constants.DealStatuses
import ru.stroypartner.generator.entity.Deal
import ru.stroypartner.generator.entity.DealStageHistory
import ru.stroypartner.generator.entity.Manager
import ru.stroypartner.generator.model.PurchasePlan
import ru.stroypartner.generator.model.SyntheticDataset
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.OffsetDateTime
import kotlin.random.Random

internal object DealGenerator {
    fun generate(
        data: SyntheticDataset,
        plan: PurchasePlan,
        config: GeneratorProperties,
        random: Random,
    ): Deal {
        fun responsibleAt(moment: OffsetDateTime): Manager =
            if (plan.manager.terminationDate?.let { moment.toLocalDate() >= it } == true) {
                data.assignments
                    .single {
                        it.client === plan.client && it.validFrom <= moment && (it.validTo == null || it.validTo!! > moment)
                    }.manager
            } else {
                plan.manager
            }

        val totalPrices =
            plan.assortment.fold(BigDecimal.ZERO) { total, product ->
                total + ProductPriceCalculator.quote(product, plan.createdDate, config.start).price
            }
        val averagePrice = totalPrices.divide(BigDecimal.valueOf(plan.assortment.size.toLong()), 2, RoundingMode.HALF_UP)
        val deal =
            Deal(
                plan.client,
                responsibleAt(plan.closedAt ?: BusinessTime.endOfDay(config.cutoff)),
                plan.createdAt,
                Money.round(BigDecimal.valueOf(plan.volume) * averagePrice),
                plan.stages.last(),
                if (!plan.closed) {
                    DealStatuses.OPEN
                } else if (plan.won) {
                    DealStatuses.WON
                } else {
                    DealStatuses.LOST
                },
                plan.closedAt,
                if (plan.closed && !plan.won) BusinessTexts.lossReasons.random(random) else null,
            )
        data.deals += deal
        val entered =
            plan.stages.mapIndexed { index, _ ->
                if (index == 0) {
                    plan.createdAt
                } else {
                    BusinessTime.eventAt(WorkCalendar.add(plan.createdDate, index * plan.stageDelay), random)
                }
            }
        plan.stages.forEachIndexed { index, stage ->
            data.stages +=
                DealStageHistory(
                    deal,
                    stage,
                    entered[index],
                    entered.getOrNull(index + 1) ?: plan.closedAt,
                    responsibleAt(entered[index]),
                )
        }
        return deal
    }
}
