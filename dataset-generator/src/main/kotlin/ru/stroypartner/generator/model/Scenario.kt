package ru.stroypartner.generator.model

import ru.stroypartner.generator.entity.Client
import ru.stroypartner.generator.entity.ClientTransfer
import ru.stroypartner.generator.entity.Manager
import java.time.LocalDate

data class Scenario(
    val type: String,
    val client: Client,
    val transfer: ClientTransfer?,
    var manager: Manager?,
    val from: LocalDate,
    val to: LocalDate,
    val strength: Double,
    val parameters: String,
    var observed: String = "",
)
