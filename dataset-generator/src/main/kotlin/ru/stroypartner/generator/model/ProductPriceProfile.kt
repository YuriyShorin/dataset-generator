package ru.stroypartner.generator.model

import java.math.BigDecimal

internal data class ProductPriceProfile(
    val pricePerKg: BigDecimal,
    val baseCostShare: BigDecimal,
)
