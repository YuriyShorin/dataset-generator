package ru.stroypartner.generator.generation

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import ru.stroypartner.generator.calendar.WorkCalendar
import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.constants.ClientTypes
import ru.stroypartner.generator.constants.DealStages
import ru.stroypartner.generator.constants.DealStatuses
import ru.stroypartner.generator.constants.SalesChannels
import ru.stroypartner.generator.constants.TaskStatuses
import ru.stroypartner.generator.constants.TransferReasons
import ru.stroypartner.generator.service.DatasetGeneratorService
import java.math.RoundingMode

class DatasetRealismTest {
    @Test
    fun `business labels dates staff prices and shipments are coherent`() {
        val config = GeneratorProperties()
        val data = DatasetGeneratorService().generate(config)
        assertEquals(ClientTypes.ALL.toSet(), data.clients.map { it.clientType }.toSet())
        assertEquals(setOf(SalesChannels.DIRECT, SalesChannels.DEALER), data.clients.map { it.salesChannel }.toSet())
        assertTrue(data.clients.none { it.region.startsWith("Регион ") })
        assertTrue(data.managers.all { it.salesGroup.startsWith("Отдел продаж — ") })
        assertTrue(
            data.clients
                .map { it.startDate }
                .distinct()
                .size > 30,
        )
        assertTrue(data.clients.any { it.startDate < config.start })
        assertTrue(data.clients.any { it.startDate > config.start })
        assertEquals(
            config.clients,
            data.clients
                .map { it.clientName }
                .distinct()
                .size,
        )
        assertTrue(
            data.managers
                .map { it.hireDate }
                .distinct()
                .size > 1,
        )
        val departed = data.managers.filter { it.terminationDate != null }
        assertTrue(departed.isNotEmpty())
        departed.forEach { manager ->
            val assignments = data.assignments.filter { it.manager === manager }
            assertTrue(assignments.isNotEmpty())
            assertTrue(assignments.all { it.validTo != null && it.validTo!!.toLocalDate() <= manager.terminationDate })
        }
        assertEquals(
            setOf(TransferReasons.DISMISSAL, TransferReasons.VACATION, TransferReasons.INTERNAL_TRANSFER, TransferReasons.REDISTRIBUTION),
            data.transfers.map { it.transferReason }.toSet(),
        )
        assertTrue(
            data.transfers.filter { it.transferReason == TransferReasons.DISMISSAL }.all {
                it.oldManager.terminationDate == it.transferDate.toLocalDate()
            },
        )
        assertTrue(data.deals.all { it.currentStage in DealStages.ALL })
        assertTrue(
            data.deals
                .filter { it.status == DealStatuses.LOST }
                .map { it.lossReason }
                .distinct()
                .size >= 4,
        )
        assertTrue(
            data.tasks
                .mapNotNull { it.result }
                .distinct()
                .size >= 6,
        )
        data.tasks.filter { it.status == TaskStatuses.OPEN }.forEach { task ->
            assertTrue(
                data.transfers.none {
                    it.client === task.client && it.transferDate > requireNotNull(task.transfer).transferDate &&
                        it.transferDate.toLocalDate() <= config.cutoff
                },
            )
        }
        val moments =
            data.transfers.map { it.transferDate } + data.deals.map { it.createdAt } +
                data.stages.map { it.enteredAt } + data.tasks.mapNotNull { it.completedAt }
        assertTrue(moments.all { WorkCalendar.isWorkday(it.toLocalDate()) && it.hour in 9..18 })
        assertTrue(moments.map { it.toLocalTime() }.distinct().size > 30)
        assertTrue(data.sales.all { it.quantity.stripTrailingZeros().scale() <= 0 })
        assertEquals(
            setOf(1, 2, 3),
            data.sales
                .groupBy { it.orderId }
                .values
                .map {
                    it.map { line -> line.shipmentId }.distinct().size
                }.toSet(),
        )
        assertTrue(
            data.sales.groupBy { it.product }.values.any { lines ->
                lines.map { it.unitPriceBeforeDiscount }.distinct().size > 5
            },
        )
        val costShares =
            data.sales
                .take(2000)
                .map {
                    it.cost.divide(it.quantity * it.unitPriceBeforeDiscount, 3, RoundingMode.HALF_UP)
                }.distinct()
        assertTrue(costShares.size > 10)
    }
}
