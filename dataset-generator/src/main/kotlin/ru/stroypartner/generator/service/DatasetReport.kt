package ru.stroypartner.generator.service

import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.entity.Client
import ru.stroypartner.generator.model.Scenario
import ru.stroypartner.generator.model.SyntheticDataset
import java.math.BigDecimal
import java.time.LocalDate

object DatasetReport {
    fun calculate(
        data: SyntheticDataset,
        config: GeneratorProperties,
    ): Map<String, String> {
        val result = linkedMapOf<String, String>()
        val sales = data.sales.groupBy { it.client }

        fun amount(
            client: Client,
            from: LocalDate,
            to: LocalDate,
            profit: Boolean = false,
        ): BigDecimal =
            sales[client]
                .orEmpty()
                .filter { it.shipmentDate >= from && it.shipmentDate < to }
                .fold(BigDecimal.ZERO) { total, line -> total + if (profit) line.revenue - line.cost else line.revenue }
        val controls = data.clients.filter { c -> data.transfers.none { it.client === c } }
        result["control_clients"] = controls.size.toString()
        result["scenarios"] =
            data.scenarios
                .groupingBy { it.type }
                .eachCount()
                .toSortedMap()
                .toString()
        result["repeat_transfer_clients"] =
            data.transfers
                .groupingBy { it.client }
                .eachCount()
                .count { it.value > 1 }
                .toString()
        val eligible =
            data.transfers.filter { t ->
                val date = t.transferDate.toLocalDate()
                date.minusDays(60) >= config.start && date.plusDays(60) <= config.cutoff.plusDays(1) &&
                    date.minusDays(60) >= t.client.startDate &&
                    data.transfers.none { other ->
                        other !== t && other.client === t.client &&
                            other.transferDate.toLocalDate() in date.minusDays(60)..date.plusDays(60)
                    }
            }
        result["eligible_60d_transfers"] = eligible.size.toString()
        listOf("AS_IS", "TO_BE").forEach { version ->
            val transfers = data.transfers.filter { it.processVersion == version }
            result["${version}_transfers"] = transfers.size.toString()
            result["${version}_complete_share"] =
                if (transfers.isEmpty()) {
                    "NA"
                } else {
                    transfers
                        .count {
                            it.historyComplete == true && it.termsComplete == true && it.ordersChecked == true && it.nextActionSet == true
                        }.toDouble()
                        .div(transfers.size)
                        .toString()
                }
            val contacts =
                transfers.mapNotNull { t ->
                    data.tasks
                        .filter {
                            it.transfer === t
                        }.mapNotNull { it.contactAt }
                        .minOrNull()
                        ?.let { WorkCalendar.between(t.transferDate.toLocalDate(), it.toLocalDate()) }
                }
            result["${version}_contact_workdays_mean"] = if (contacts.isEmpty()) "NA" else contacts.average().toString()
            result["${version}_without_conversation"] = (transfers.size - contacts.size).toString()
            val tasks =
                data.tasks.filter {
                    it.transfer?.processVersion == version && it.status != "cancelled" &&
                        it.dueAt.toLocalDate() <= config.cutoff
                }
            result["${version}_overdue_share"] =
                if (tasks.isEmpty()) {
                    "NA"
                } else {
                    tasks
                        .count {
                            (it.completedAt ?: config.cutoff.atMorning().plusHours(13)) > it.dueAt
                        }.toDouble()
                        .div(tasks.size)
                        .toString()
                }
            val comparable = eligible.filter { it.processVersion == version }
            val repeatEligible =
                comparable.filter { t ->
                    amount(t.client, t.transferDate.toLocalDate().minusDays(60), t.transferDate.toLocalDate()).signum() > 0
                }
            result["${version}_repeat_purchase_denominator"] = repeatEligible.size.toString()
            result["${version}_repeat_purchase_60d"] =
                if (repeatEligible.isEmpty()) {
                    "NA"
                } else {
                    repeatEligible
                        .count { t ->
                            amount(t.client, t.transferDate.toLocalDate(), t.transferDate.toLocalDate().plusDays(60)).signum() >
                                0
                        }.toDouble()
                        .div(repeatEligible.size)
                        .toString()
                }
            var before = BigDecimal.ZERO
            var after = BigDecimal.ZERO
            var profitBefore = BigDecimal.ZERO
            var profitAfter = BigDecimal.ZERO
            var controlBefore = BigDecimal.ZERO
            var controlAfter = BigDecimal.ZERO
            var matched = 0
            comparable.forEach { t ->
                val date = t.transferDate.toLocalDate()
                val base = amount(t.client, date.minusDays(60), date)
                val control =
                    controls
                        .filter {
                            it.region == t.client.region && it.clientType == t.client.clientType &&
                                it.startDate <= date.minusDays(60)
                        }.minByOrNull { (amount(it, date.minusDays(60), date) - base).abs() }
                if (control != null) {
                    matched++
                    before += base
                    after += amount(t.client, date, date.plusDays(60))
                    profitBefore += amount(t.client, date.minusDays(60), date, true)
                    profitAfter += amount(t.client, date, date.plusDays(60), true)
                    controlBefore += amount(control, date.minusDays(60), date)
                    controlAfter += amount(control, date, date.plusDays(60))
                }
            }
            result["${version}_matched_transfers"] = matched.toString()
            result["${version}_matched_revenue_before_after"] = "$before / $after"
            result["${version}_matched_profit_before_after"] = "$profitBefore / $profitAfter"
            result["${version}_matched_control_revenue_before_after"] = "$controlBefore / $controlAfter"
        }
        result["crm_mismatches_at_cutoff"] =
            data.clients
                .count { c ->
                    data.abc.lastOrNull { it.client === c }?.abc != data.crm.lastOrNull { it.client === c }?.abc
                }.toString()
        result["revenue"] = data.sales.fold(BigDecimal.ZERO) { sum, sale -> sum + sale.revenue }.toString()
        result["gross_profit"] = data.sales.fold(BigDecimal.ZERO) { sum, sale -> sum + sale.revenue - sale.cost }.toString()
        return result
    }

    fun scenarioResult(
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
