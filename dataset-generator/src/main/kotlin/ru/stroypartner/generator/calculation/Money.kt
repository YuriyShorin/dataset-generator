package ru.stroypartner.generator.calculation

import java.math.BigDecimal
import java.math.RoundingMode

object Money {
    fun round(value: BigDecimal): BigDecimal = value.setScale(2, RoundingMode.HALF_UP)
}
