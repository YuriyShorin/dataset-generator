package ru.stroypartner.generator.model

import ru.stroypartner.generator.entity.Client
import java.time.OffsetDateTime

data class CrmRow(
    val client: Client,
    val recordedAt: OffsetDateTime,
    val abc: String,
)
