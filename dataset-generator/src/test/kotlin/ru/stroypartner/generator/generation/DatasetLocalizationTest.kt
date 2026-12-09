package ru.stroypartner.generator.generation

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import ru.stroypartner.generator.catalog.PersonNames
import ru.stroypartner.generator.catalog.ProductCatalog
import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.constants.ProductCategories
import ru.stroypartner.generator.constants.ProductUnits
import ru.stroypartner.generator.service.DatasetGeneratorService
import java.math.BigDecimal

class DatasetLocalizationTest {
    @Test
    fun `business data uses Russian labels and plausible names without placeholders`() {
        val data = DatasetGeneratorService().generate(GeneratorProperties())
        val names =
            data.managers.map { it.managerName } +
                data.clients.filter { it.clientName.startsWith("ИП ") }.map { it.clientName.removePrefix("ИП ") }
        val fullName = Regex("[А-ЯЁ][а-яё]+ [А-ЯЁ][а-яё]+ [А-ЯЁ][а-яё]+")
        assertTrue(names.all(fullName::matches))
        names.forEach { name ->
            val parts = name.split(' ')
            val female = parts.last().endsWith("вна")
            assertTrue(if (female) parts.first().endsWith("а") else parts.last().endsWith("вич"), name)
        }
        assertEquals(
            18,
            data.managers
                .map { it.managerName }
                .distinct()
                .size,
        )
        assertEquals(
            18,
            data.managers
                .map { it.managerName.substringBefore(' ').removeSuffix("а") }
                .distinct()
                .size,
        )
        assertEquals(
            600,
            data.clients
                .map { it.clientName }
                .distinct()
                .size,
        )
        assertTrue(data.clients.all { it.clientName.startsWith("ИП ") || Regex("ООО «[А-ЯЁа-яё ]+»").matches(it.clientName) })
        val labels =
            data.clients.flatMap { listOf(it.clientName, it.clientType, it.salesChannel, it.region) } +
                data.managers.flatMap { listOf(it.managerName, it.salesGroup) } +
                data.products.flatMap { listOf(it.productName, it.category, it.unit) } +
                data.transfers.flatMap { listOf(it.transferReason, it.transferStatus) } +
                data.tasks.flatMap { listOfNotNull(it.taskType, it.status, it.result) } +
                data.deals.flatMap { listOfNotNull(it.currentStage, it.status, it.lossReason) }
        val latin = Regex("[A-Za-z]")
        val placeholder = Regex("(?i)(клиент|менеджер|товар|регион)\\s*№?\\s*\\d+")
        assertTrue(labels.all { it.any { character -> character in 'А'..'я' || character == 'ё' || character == 'Ё' } })
        assertTrue(labels.none(latin::containsMatchIn))
        assertTrue(labels.none(placeholder::containsMatchIn))
        assertEquals(
            6,
            data.clients
                .map { it.region }
                .distinct()
                .size,
        )
        println("Примеры ФИО: ${data.managers.take(4).map { it.managerName }}")
        println("Примеры клиентов: ${data.clients.take(8).map { it.clientName }}")
        println("Примеры товаров: ${data.products.take(10).map { it.productName }}")
        println("Регионы: ${data.clients.map { it.region }.distinct().sorted()}")
        println(
            "Цены упаковки до скидки: ${data.sales.minOf {
                it.unitPriceBeforeDiscount
            }}–${data.sales.maxOf { it.unitPriceBeforeDiscount }} руб.",
        )
        assertTrue(data.sales.all { it.unitPriceBeforeDiscount > BigDecimal.ZERO && it.cost > BigDecimal.ZERO })
    }

    @Test
    fun `full supported catalog has unique SKUs and rejects silent wrapping`() {
        val products = (0 until ProductCatalog.capacity).map(ProductCatalog::product)
        assertEquals(80, products.size)
        assertEquals(products.size, products.map { it.productName }.distinct().size)
        assertEquals(ProductCategories.ALL.toSet(), products.map { it.category }.toSet())
        assertEquals(ProductUnits.ALL.toSet(), products.map { it.unit }.toSet())
        assertTrue(products.all { Regex(".+, (2|5|20|25|30|40) кг").matches(it.productName) })
        assertThrows(IllegalArgumentException::class.java) { GeneratorProperties(products = 81) }
        assertThrows(IllegalArgumentException::class.java) { ProductCatalog.product(80) }
        assertTrue((0 until 600).map(PersonNames::fullName).all { it.split(' ').size == 3 })
    }
}
