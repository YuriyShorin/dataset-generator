package ru.stroypartner.generator.model

import java.math.BigDecimal

internal data class ProductEconomics(
    val price: BigDecimal,
    val cost: BigDecimal,
)
