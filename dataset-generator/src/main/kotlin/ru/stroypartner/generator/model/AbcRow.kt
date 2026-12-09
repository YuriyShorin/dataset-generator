package ru.stroypartner.generator.model

import ru.stroypartner.generator.entity.Client
import java.math.BigDecimal
import java.time.LocalDate

data class AbcRow(
    val client: Client,
    val date: LocalDate,
    val revenue: BigDecimal,
    val abc: String,
)
