package ru.stroypartner.generator.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import ru.stroypartner.generator.config.AnomalyRule
import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.config.scenarioTypes
import java.math.BigDecimal
import java.time.LocalDate

class DatasetGeneratorServiceTest {
    private val generator = DatasetGeneratorService()
    private val testConfig = GeneratorProperties(clients = 120, managers = 6, products = 30)

    @Test
    fun `seed reproduces all derived history and another seed changes it`() {
        val first = generator.generate(testConfig)
        val second = generator.generate(testConfig)
        assertEquals(first.summary(), second.summary())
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
        assertEquals(scenarioTypes.toSet(), data.scenarios.map { it.type }.toSet())
        assertTrue(data.clients.any { c -> data.transfers.none { it.client === c } })
        assertEquals(setOf("AS_IS", "TO_BE"), data.transfers.map { it.processVersion }.toSet())
        assertTrue(data.transfers.any { t -> t.nextActionSet == false && data.tasks.none { it.transfer === t } })
        assertTrue(data.tasks.any { it.status == "completed" && it.contactAt == null && it.result!!.contains("Не удалось") })
        assertTrue(data.tasks.any { it.contactAt != null && it.contactAt!! > it.dueAt })
        assertTrue(data.transfers.any { it.historyComplete == false })
        assertTrue(data.deals.any { d -> d.status == "won" && data.sales.none { it.deal === d } })
        assertTrue(data.deals.any { it.status == "lost" })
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
        val declineTransfers = data.scenarios.filter { it.type == "decline_with_sla" }.mapNotNull { it.transfer }
        assertTrue(
            declineTransfers.all { transfer ->
                data.tasks.any {
                    it.transfer === transfer && it.contactAt != null &&
                        it.contactAt!! <= it.dueAt
                }
            },
        )
        val overloaded = data.scenarios.first { it.type == "overload" }
        val load =
            data.assignments.count {
                it.manager === overloaded.manager && it.validFrom <= overloaded.from.atMorning() &&
                    (it.validTo == null || it.validTo!! > overloaded.from.atMorning())
            }
        assertTrue(load > testConfig.clients / testConfig.managers)
    }

    @Test
    fun `calendar includes transferred weekends and federal holidays`() {
        assertTrue(WorkCalendar.isWorkday(LocalDate.parse("2024-04-27")))
        assertFalse(WorkCalendar.isWorkday(LocalDate.parse("2024-04-29")))
        assertTrue(WorkCalendar.isWorkday(LocalDate.parse("2025-11-01")))
        assertFalse(WorkCalendar.isWorkday(LocalDate.parse("2025-11-03")))
        assertEquals(LocalDate.parse("2025-01-10"), WorkCalendar.add(LocalDate.parse("2024-12-28"), 2))
    }

    @Test
    fun `monthly ABC uses past shipments and cumulative revenue boundaries`() {
        val data = generator.generate(testConfig)
        data.abc.forEach { row ->
            val expected =
                data.sales
                    .filter {
                        it.client === row.client && it.shipmentDate >= row.date.minusMonths(12) &&
                            it.shipmentDate < row.date
                    }.fold(BigDecimal.ZERO) { sum, sale -> sum + sale.revenue }
            assertEquals(money(expected), row.revenue)
        }
        assertTrue(data.abc.filter { it.date == testConfig.start }.all { it.abc == "N" })
        assertTrue(
            data.scenarios.filter { it.type == "stale_crm" }.any { s ->
                data.abc
                    .filter { it.client === s.client }
                    .map { it.abc }
                    .distinct()
                    .size >
                    1
            },
        )
    }

    @Test
    fun `fixed large sample shows discount margin effect and shared seasonality`() {
        val config = GeneratorProperties()
        val data = generator.generate(config)
        val cohort =
            data.scenarios
                .filter { it.type == "discount_margin" }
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
        val rules = scenarioTypes.associateWith { AnomalyRule(frequency = 0.0) }
        assertTrue(generator.generate(testConfig.copy(anomalies = rules)).scenarios.isEmpty())
    }
}
