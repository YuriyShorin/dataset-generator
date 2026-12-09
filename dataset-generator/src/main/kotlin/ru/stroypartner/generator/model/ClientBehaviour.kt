package ru.stroypartner.generator.model

import ru.stroypartner.generator.entity.Client
import ru.stroypartner.generator.entity.Product

internal data class ClientBehaviour(
    val client: Client,
    val size: Double,
    val frequency: Double,
    val lifecycle: ClientLifecycle,
    val assortment: List<Product>,
    val scenarios: Set<String>,
)
