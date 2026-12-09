package ru.stroypartner.generator.generation

import ru.stroypartner.generator.calculation.Money
import ru.stroypartner.generator.calculation.ProductPriceCalculator
import ru.stroypartner.generator.calendar.WorkCalendar
import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.entity.Deal
import ru.stroypartner.generator.entity.Sale
import ru.stroypartner.generator.model.PurchasePlan
import ru.stroypartner.generator.model.SyntheticDataset
import java.math.BigDecimal
import kotlin.math.roundToInt
import kotlin.random.Random

internal object ShipmentGenerator {
    fun generate(
        data: SyntheticDataset,
        config: GeneratorProperties,
        random: Random,
        plan: PurchasePlan,
        deal: Deal,
    ) {
        val order = data.deals.size.toLong()
        val items = plan.assortment.take(random.nextInt(1, plan.assortment.size + 1))
        val remaining =
            items
                .associateWith {
                    (plan.volume / items.size * random.nextDouble(0.7, 1.3)).roundToInt().coerceAtLeast(1)
                }.toMutableMap()
        val choice = random.nextDouble()
        val parts =
            (
                if (choice < 0.70) {
                    1
                } else if (choice < 0.93) {
                    2
                } else {
                    3
                }
            ).coerceAtMost(remaining.values.min())
        var shipmentDate = WorkCalendar.add(plan.closeDate, random.nextInt(1, 5))
        repeat(parts) { part ->
            if (shipmentDate > config.cutoff) return
            val shipment = (data.sales.lastOrNull()?.shipmentId ?: 0L) + 1
            items.forEach { product ->
                val left = remaining.getValue(product)
                val amount = if (part == parts - 1) left else random.nextInt(1, left - (parts - part - 1) + 1)
                remaining[product] = left - amount
                val quantity = BigDecimal.valueOf(amount.toLong()).setScale(3)
                val price = ProductPriceCalculator.quote(product, plan.createdDate, config.start).price
                val unitCost = ProductPriceCalculator.quote(product, shipmentDate, config.start).cost
                val gross = Money.round(quantity * price)
                val discountRate =
                    if (plan.marginScenario != null) {
                        (0.35 + 0.10 * plan.marginScenario.strength).coerceAtMost(0.80)
                    } else {
                        random.nextDouble(0.02, 0.08)
                    }
                val discount = Money.round(gross * BigDecimal.valueOf(discountRate))
                data.sales +=
                    Sale(
                        shipment,
                        order,
                        deal,
                        plan.client,
                        plan.closeDate,
                        shipmentDate,
                        product,
                        quantity,
                        price,
                        discount,
                        gross - discount,
                        Money.round(quantity * unitCost),
                    )
            }
            if (part < parts - 1) shipmentDate = WorkCalendar.add(shipmentDate, random.nextInt(1, 6))
        }
    }
}
