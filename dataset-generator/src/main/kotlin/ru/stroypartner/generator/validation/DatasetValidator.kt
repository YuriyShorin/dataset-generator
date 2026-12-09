package ru.stroypartner.generator.validation

import ru.stroypartner.generator.calculation.Money
import ru.stroypartner.generator.calendar.BusinessTime
import ru.stroypartner.generator.calendar.atMorning
import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.constants.DealStatuses
import ru.stroypartner.generator.constants.TaskStatuses
import ru.stroypartner.generator.constants.TransferReasons
import ru.stroypartner.generator.model.SyntheticDataset

object DatasetValidator {
    fun validate(
        data: SyntheticDataset,
        config: GeneratorProperties,
    ) {
        ImplementationValidator.validate(data, config)
        val cutoff =
            config.cutoff
                .plusDays(1)
                .atStartOfDay(BusinessTime.zone)
                .toOffsetDateTime()
        val assignments = data.assignments.groupBy { it.client }
        data.clients.forEach { client ->
            val periods = assignments.getValue(client).sortedBy { it.validFrom }
            check(periods.first().validFrom == client.startDate.atMorning())
            check(periods.last().validTo == null)
            periods.zipWithNext().forEach { (a, b) -> check(a.validTo == b.validFrom) }
            periods.forEach {
                check(it.manager.hireDate <= it.validFrom.toLocalDate())
                it.manager.terminationDate?.let { departure ->
                    check(it.validFrom.toLocalDate() < departure && it.validTo != null && it.validTo!!.toLocalDate() <= departure)
                }
            }
        }
        data.transfers.forEach { t ->
            val periods = assignments.getValue(t.client)
            check(periods.any { it.manager === t.oldManager && it.validTo == t.transferDate })
            check(periods.any { it.manager === t.newManager && it.validFrom == t.transferDate })
            check(t.transferDate < cutoff && (t.acceptedAt == null || t.acceptedAt!! in t.transferDate..cutoff))
            check(
                t.transferReason != TransferReasons.DISMISSAL ||
                    t.oldManager.terminationDate == t.transferDate.toLocalDate(),
            )
        }
        data.tasks.forEach { t ->
            check(t.createdAt >= t.client.startDate.atMorning() && t.createdAt < cutoff && t.dueAt >= t.createdAt)
            check(t.transfer == null || t.transfer!!.client === t.client)
            check((t.status == TaskStatuses.COMPLETED) == (t.completedAt != null))
            t.completedAt?.let { check(it >= t.createdAt && it < cutoff) }
            t.contactAt?.let { check(t.completedAt != null && it >= t.createdAt && it <= t.completedAt!!) }
        }
        val histories = data.stages.groupBy { it.deal }
        data.deals.forEach { deal ->
            check(deal.createdAt >= deal.client.startDate.atMorning() && deal.createdAt < cutoff)
            check((deal.status == DealStatuses.OPEN) == (deal.closedAt == null))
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
            check(s.client === s.deal.client && s.deal.status == DealStatuses.WON)
            check(s.orderDate >= s.deal.closedAt!!.toLocalDate() && s.shipmentDate in s.orderDate..config.cutoff)
            check(s.revenue == Money.round(s.quantity * s.unitPriceBeforeDiscount) - s.discountAmount)
            check(s.quantity.signum() > 0 && s.cost.signum() >= 0 && s.discountAmount.signum() >= 0)
            check(s.quantity.stripTrailingZeros().scale() <= 0)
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
