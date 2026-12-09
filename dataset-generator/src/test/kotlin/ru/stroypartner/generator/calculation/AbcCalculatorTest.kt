package ru.stroypartner.generator.calculation

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import ru.stroypartner.generator.calculation.Money
import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.constants.ScenarioTypes
import ru.stroypartner.generator.service.DatasetGeneratorService
import java.math.BigDecimal

class AbcCalculatorTest {
    private val generator = DatasetGeneratorService()
    private val testConfig = GeneratorProperties(clients = 120, managers = 6, products = 30)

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
            assertEquals(Money.round(expected), row.revenue)
        }
        assertTrue(data.abc.filter { it.date == testConfig.start }.all { it.abc == "N" })
        assertTrue(
            data.scenarios.filter { it.type == ScenarioTypes.STALE_CRM }.any { s ->
                data.abc
                    .filter { it.client === s.client }
                    .map { it.abc }
                    .distinct()
                    .size >
                    1
            },
        )
    }
}
