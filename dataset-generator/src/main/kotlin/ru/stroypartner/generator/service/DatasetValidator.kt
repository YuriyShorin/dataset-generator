package ru.stroypartner.generator.service

import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.model.SyntheticDataset

object DatasetValidator {
    fun validate(
        data: SyntheticDataset,
        config: GeneratorProperties,
    ) {
        val cutoff =
            config.cutoff
                .plusDays(1)
                .atStartOfDay(java.time.ZoneId.of("Europe/Moscow"))
                .toOffsetDateTime()
        val assignments = data.assignments.groupBy { it.client }
        data.clients.forEach { client ->
            val periods = assignments.getValue(client).sortedBy { it.validFrom }
            check(periods.first().validFrom == client.startDate.atMorning())
            check(periods.last().validTo == null)
            periods.zipWithNext().forEach { (a, b) -> check(a.validTo == b.validFrom) }
            periods.forEach { check(it.manager.hireDate <= it.validFrom.toLocalDate() && it.manager.terminationDate == null) }
        }
        data.transfers.forEach { t ->
            val periods = assignments.getValue(t.client)
            check(periods.any { it.manager === t.oldManager && it.validTo == t.transferDate })
            check(periods.any { it.manager === t.newManager && it.validFrom == t.transferDate })
            check(t.transferDate < cutoff && (t.acceptedAt == null || t.acceptedAt!! in t.transferDate..cutoff))
        }
        data.tasks.forEach { t ->
            check(t.createdAt >= t.client.startDate.atMorning() && t.createdAt < cutoff && t.dueAt >= t.createdAt)
            check(t.transfer == null || t.transfer!!.client === t.client)
            check((t.status == "completed") == (t.completedAt != null))
            t.completedAt?.let { check(it >= t.createdAt && it < cutoff) }
            t.contactAt?.let { check(t.completedAt != null && it >= t.createdAt && it <= t.completedAt!!) }
        }
        val histories = data.stages.groupBy { it.deal }
        data.deals.forEach { deal ->
            check(deal.createdAt >= deal.client.startDate.atMorning() && deal.createdAt < cutoff)
            check((deal.status == "open") == (deal.closedAt == null))
            deal.closedAt?.let { check(it >= deal.createdAt && it < cutoff) }
            val stages = histories.getValue(deal).sortedBy { it.enteredAt }
            check(stages.first().enteredAt == deal.createdAt && stages.last().stage == deal.currentStage)
            check(stages.last().exitedAt == deal.closedAt)
            stages.zipWithNext().forEach { (a, b) -> check(a.exitedAt == b.enteredAt) }
            stages.forEach {
                check(
                    it.enteredAt < cutoff && (it.exitedAt == null || it.exitedAt!! > it.enteredAt && it.exitedAt!! < cutoff),
                )
            }
        }
        data.sales.forEach { s ->
            check(s.client === s.deal.client && s.deal.status == "won")
            check(s.orderDate >= s.deal.closedAt!!.toLocalDate() && s.shipmentDate in s.orderDate..config.cutoff)
            check(s.revenue == money(s.quantity * s.unitPriceBeforeDiscount) - s.discountAmount)
            check(s.quantity.signum() > 0 && s.cost.signum() >= 0 && s.discountAmount.signum() >= 0)
        }
        data.sales.groupBy { it.orderId }.values.forEach { lines ->
            check(lines.map { Triple(it.client, it.deal, it.orderDate) }.distinct().size == 1)
        }
        data.sales.groupBy { it.shipmentId }.values.forEach { lines ->
            check(lines.map { Triple(it.orderId, it.client, it.shipmentDate) }.distinct().size == 1)
        }
        check(data.abc.all { it.date <= config.cutoff && it.date >= it.client.startDate })
        check(data.crm.all { it.recordedAt < cutoff && it.recordedAt >= it.client.startDate.atMorning() })
    }
}
