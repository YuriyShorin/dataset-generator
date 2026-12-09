package ru.stroypartner.generator.calculation

import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.model.AbcRow
import ru.stroypartner.generator.model.SyntheticDataset
import java.math.BigDecimal

object AbcCalculator {
    fun populate(
        data: SyntheticDataset,
        config: GeneratorProperties,
    ) {
        val sales = data.sales.groupBy { it.client }
        var date = config.start.withDayOfMonth(1)
        while (date <= config.cutoff) {
            if (date >= config.start) {
                val snapshotDate = date
                val amounts =
                    data.clients
                        .filter { it.startDate <= snapshotDate }
                        .map { client ->
                            client to
                                (
                                    sales[client]
                                        .orEmpty()
                                        .filter {
                                            it.shipmentDate >=
                                                snapshotDate.minusMonths(
                                                    12,
                                                ) && it.shipmentDate < snapshotDate
                                        }.fold(BigDecimal.ZERO) { total, sale -> total + sale.revenue }
                                )
                        }.sortedWith(
                            compareByDescending<Pair<ru.stroypartner.generator.entity.Client, BigDecimal>> {
                                it.second
                            }.thenBy { data.clients.indexOf(it.first) },
                        )
                val total = amounts.fold(BigDecimal.ZERO) { sum, pair -> sum + pair.second }
                var cumulative = BigDecimal.ZERO
                amounts.forEach { (client, amount) ->
                    val abc =
                        when {
                            amount.signum() == 0 -> "N"
                            cumulative < total * BigDecimal("0.80") -> "A"
                            cumulative < total * BigDecimal("0.95") -> "B"
                            else -> "C"
                        }
                    data.abc += AbcRow(client, snapshotDate, Money.round(amount), abc)
                    cumulative += amount
                }
            }
            date = date.plusMonths(1)
        }
    }
}
