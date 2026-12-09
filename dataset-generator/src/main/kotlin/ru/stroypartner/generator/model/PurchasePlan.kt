package ru.stroypartner.generator.model

import ru.stroypartner.generator.entity.Client
import ru.stroypartner.generator.entity.Manager
import ru.stroypartner.generator.entity.Product
import java.time.LocalDate
import java.time.OffsetDateTime

internal data class PurchasePlan(
    val client: Client,
    val manager: Manager,
    val createdAt: OffsetDateTime,
    val closeDate: LocalDate,
    val stages: List<String>,
    val closedAt: OffsetDateTime?,
    val won: Boolean,
    val stageDelay: Int,
    val volume: Double,
    val assortment: List<Product>,
    val marginScenario: Scenario?,
) {
    val createdDate: LocalDate get() = createdAt.toLocalDate()
    val closed: Boolean get() = closedAt != null
}
