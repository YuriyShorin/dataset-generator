package ru.stroypartner.generator.generation

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.service.DatasetGeneratorService
import java.math.BigDecimal
import java.security.MessageDigest
import java.time.temporal.TemporalAccessor
import java.util.IdentityHashMap
import kotlin.reflect.full.memberProperties

class DatasetRegressionTest {
    @Test
    fun `seed matches the reference dataset snapshot`() {
        val data = DatasetGeneratorService().generate(GeneratorProperties(clients = 40, managers = 6, products = 30))
        val references = IdentityHashMap<Any, String>()
        val properties = data::class.memberProperties.sortedBy { it.name }
        properties.forEach { property ->
            val rows = property.getter.call(data)
            if (rows is List<*>) {
                rows.forEachIndexed { index, row ->
                    if (row != null) references[row] = "${property.name}:$index"
                }
            }
        }

        fun record(value: Any): String =
            value::class.memberProperties.sortedBy { it.name }.joinToString("|") { property ->
                val field = property.getter.call(value)
                val text = references[field] ?: field.toString()
                "${property.name}:${text.length}:$text"
            }

        val snapshot =
            properties.joinToString("\n") { property ->
                val value = property.getter.call(data)
                val text =
                    when (value) {
                        is List<*> -> value.joinToString("\n") { record(requireNotNull(it)) }
                        is Map<*, *> -> value.entries.joinToString("\n") { "${it.key}:${it.value}" }
                        is String, is Number, is BigDecimal, is TemporalAccessor -> value.toString()
                        else -> error("Unsupported dataset property ${property.name}")
                    }
                "${property.name}:$text"
            }
        val fingerprint = MessageDigest.getInstance("SHA-256").digest(snapshot.toByteArray()).toHexString()
        // Reference includes chronological EVM reports: every package on one date before the next date.
        assertEquals("0ea10e5c865ad3291bc8368fcbfaf589ee9427dad24cbc7034cd7bd7091b6e47", fingerprint)
    }
}
