package ru.stroypartner.generator.report

import ru.stroypartner.generator.model.Scenario
import ru.stroypartner.generator.model.SyntheticDataset
import java.math.BigDecimal

object ScenarioReport {
    fun calculate(
        data: SyntheticDataset,
        scenario: Scenario,
    ): String {
        val before =
            data.sales.filter {
                it.client === scenario.client && it.shipmentDate >= scenario.from.minusYears(1) &&
                    it.shipmentDate < scenario.to.plusDays(1).minusYears(1)
            }
        val after = data.sales.filter { it.client === scenario.client && it.shipmentDate in scenario.from..scenario.to }
        val beforeRevenue = before.fold(BigDecimal.ZERO) { sum, s -> sum + s.revenue }
        val afterRevenue = after.fold(BigDecimal.ZERO) { sum, s -> sum + s.revenue }
        val beforeProfit = before.fold(BigDecimal.ZERO) { sum, s -> sum + s.revenue - s.cost }
        val afterProfit = after.fold(BigDecimal.ZERO) { sum, s -> sum + s.revenue - s.cost }
        return "revenue_before=$beforeRevenue; revenue_after=$afterRevenue; profit_before=$beforeProfit; profit_after=$afterProfit; " +
            "margin_effect=${afterRevenue > beforeRevenue && afterProfit < beforeProfit}; " +
            "conversations=${data.tasks.count {
                it.client === scenario.client && it.contactAt?.toLocalDate()?.let { date -> date in scenario.from..scenario.to } == true
            }}"
    }
}
