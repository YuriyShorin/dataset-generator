package ru.stroypartner.generator.calculation

import ru.stroypartner.generator.catalog.ProductPriceProfiles
import ru.stroypartner.generator.entity.Product
import ru.stroypartner.generator.model.ProductEconomics
import java.math.BigDecimal
import java.time.LocalDate
import java.time.temporal.ChronoUnit

internal object ProductPriceCalculator {
    private val weightPattern = Regex(", (\\d+) кг$")

    fun quote(
        product: Product,
        date: LocalDate,
        periodStart: LocalDate,
    ): ProductEconomics {
        val profile = ProductPriceProfiles.byCategory.getValue(product.category)
        val weight = BigDecimal(requireNotNull(weightPattern.find(product.productName)).groupValues[1])
        val sku = Math.floorMod(product.productName.hashCode(), 41)
        val quality = BigDecimal.ONE + BigDecimal.valueOf(sku.toLong(), 2)
        val months = ChronoUnit.MONTHS.between(periodStart.withDayOfMonth(1), date.withDayOfMonth(1)).coerceAtLeast(0)
        val priceGrowth = BigDecimal.ONE + BigDecimal("0.005") * BigDecimal.valueOf(months)
        val costGrowth = BigDecimal.ONE + BigDecimal("0.004") * BigDecimal.valueOf(months)
        val base = profile.pricePerKg * weight * quality
        val costShare = profile.baseCostShare + BigDecimal.valueOf((sku % 9).toLong(), 2)
        return ProductEconomics(Money.round(base * priceGrowth), Money.round(base * costShare * costGrowth))
    }
}
