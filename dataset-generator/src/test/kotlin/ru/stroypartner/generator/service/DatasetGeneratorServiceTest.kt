package ru.stroypartner.generator.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import ru.stroypartner.generator.calendar.atMorning
import ru.stroypartner.generator.config.AnomalyRule
import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.constants.ClientTypes
import ru.stroypartner.generator.constants.DealStatuses
import ru.stroypartner.generator.constants.ProductCategories
import ru.stroypartner.generator.constants.ProductUnits
import ru.stroypartner.generator.constants.ScenarioTypes
import ru.stroypartner.generator.constants.TaskStatuses
import ru.stroypartner.generator.validation.DatasetValidator
import java.time.LocalDate

class DatasetGeneratorServiceTest {
    private val generator = DatasetGeneratorService()
    private val testConfig = GeneratorProperties(clients = 120, managers = 6, products = 30)

    @Test
    fun `seed reproduces all derived history and another seed changes it`() {
        val first = generator.generate(testConfig)
        val second = generator.generate(testConfig)
        assertEquals(first.summary(), second.summary())
        assertEquals(first.clients.map { it.clientName }, second.clients.map { it.clientName })
        assertEquals(
            first.sales.map {
                listOf(it.shipmentId, it.shipmentDate, it.quantity, it.unitPriceBeforeDiscount, it.discountAmount, it.revenue, it.cost)
            },
            second.sales.map {
                listOf(it.shipmentId, it.shipmentDate, it.quantity, it.unitPriceBeforeDiscount, it.discountAmount, it.revenue, it.cost)
            },
        )
        assertEquals(first.abc.map { Triple(it.date, it.revenue, it.abc) }, second.abc.map { Triple(it.date, it.revenue, it.abc) })
        assertEquals(first.crm.map { it.recordedAt to it.abc }, second.crm.map { it.recordedAt to it.abc })
        assertNotEquals(first.sales.map { it.revenue }, generator.generate(testConfig.copy(seed = 43)).sales.map { it.revenue })
        assertThrows(IllegalArgumentException::class.java) { testConfig.copy(clients = 0) }
        assertThrows(IllegalArgumentException::class.java) { testConfig.copy(start = LocalDate.of(2023, 1, 1)) }
    }

    @Test
    fun `dataset represents scenarios control cases and temporal invariants`() {
        val data = generator.generate(testConfig)
        DatasetValidator.validate(data, testConfig)
        assertEquals(
            testConfig.clients,
            data.clients
                .map { it.clientName }
                .distinct()
                .size,
        )
        assertTrue(data.clients.filter { it.clientType == ClientTypes.STORE }.all { it.clientName.startsWith("ИП ") })
        assertTrue(data.clients.filter { it.clientType != ClientTypes.STORE }.all { it.clientName.startsWith("ООО «") })
        assertEquals(ProductCategories.ALL.toSet(), data.products.map { it.category }.toSet())
        assertEquals(ProductUnits.ALL.toSet(), data.products.map { it.unit }.toSet())
        assertTrue(data.products.all { it.productName.endsWith(" кг") })
        assertEquals(
            testConfig.products,
            data.products
                .map { it.productName }
                .distinct()
                .size,
        )
        assertEquals(ScenarioTypes.ALL.toSet(), data.scenarios.map { it.type }.toSet())
        assertTrue(data.clients.any { c -> data.transfers.none { it.client === c } })
        assertEquals(setOf("AS_IS", "TO_BE"), data.transfers.map { it.processVersion }.toSet())
        assertTrue(data.transfers.any { t -> t.nextActionSet == false && data.tasks.none { it.transfer === t } })
        assertTrue(data.tasks.any { it.status == TaskStatuses.COMPLETED && it.contactAt == null && it.result!!.contains("Не удалось") })
        assertTrue(data.tasks.any { it.contactAt != null && it.contactAt!! > it.dueAt })
        assertTrue(data.transfers.any { it.historyComplete == false })
        assertTrue(data.deals.any { d -> d.status == DealStatuses.WON && data.sales.none { it.deal === d } })
        assertTrue(data.deals.any { it.status == DealStatuses.LOST })
        assertTrue(data.sales.any { it.cost > it.revenue })
        assertTrue(
            data.sales.groupBy { it.orderId }.any {
                it.value
                    .map { line -> line.shipmentId }
                    .distinct()
                    .size == 2
            },
        )
        assertTrue(data.metrics.getValue("eligible_60d_transfers").toInt() > 0)
        assertTrue(data.metrics.getValue("crm_mismatches_at_cutoff").toInt() > 0)
        val declineTransfers = data.scenarios.filter { it.type == ScenarioTypes.DECLINE_WITH_SLA }.mapNotNull { it.transfer }
        assertTrue(
            declineTransfers.all { transfer ->
                data.tasks.any {
                    it.transfer === transfer && it.contactAt != null &&
                        it.contactAt!! <= it.dueAt
                }
            },
        )
        val overloaded = data.scenarios.first { it.type == ScenarioTypes.OVERLOAD }
        val load =
            data.assignments.count {
                it.manager === overloaded.manager && it.validFrom <= overloaded.from.atMorning() &&
                    (it.validTo == null || it.validTo!! > overloaded.from.atMorning())
            }
        assertTrue(load > testConfig.clients / testConfig.managers)
    }

    @Test
    fun `fixed large sample shows discount margin effect and shared seasonality`() {
        val config = GeneratorProperties()
        val data = generator.generate(config)
        val cohort =
            data.scenarios
                .filter { it.type == ScenarioTypes.DISCOUNT_MARGIN }
                .map { it.client }
                .toSet()
        val base = data.sales.filter { it.client in cohort && it.shipmentDate.year == 2024 }
        val after = data.sales.filter { it.client in cohort && it.shipmentDate.year == 2025 }
        assertTrue(after.sumOf { it.revenue } > base.sumOf { it.revenue })
        assertTrue(after.sumOf { it.revenue - it.cost } < base.sumOf { it.revenue - it.cost })
        val controls = data.clients.filter { c -> data.transfers.none { it.client === c } }.toSet()
        val winter = data.sales.filter { it.client in controls && it.shipmentDate.monthValue in listOf(1, 2, 12) }.sumOf { it.quantity }
        val summer = data.sales.filter { it.client in controls && it.shipmentDate.monthValue in 6..8 }.sumOf { it.quantity }
        assertTrue(summer > winter)
        assertTrue(
            data.metrics.getValue("TO_BE_contact_workdays_mean").toDouble() <
                data.metrics.getValue("AS_IS_contact_workdays_mean").toDouble(),
        )
    }

    @Test
    fun `disabled anomaly rules do not leave assigned scenarios`() {
        val rules = ScenarioTypes.ALL.associateWith { AnomalyRule(frequency = 0.0) }
        assertTrue(generator.generate(testConfig.copy(anomalies = rules)).scenarios.isEmpty())
    }
}
