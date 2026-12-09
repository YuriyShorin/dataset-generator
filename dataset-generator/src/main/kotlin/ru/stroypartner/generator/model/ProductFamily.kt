package ru.stroypartner.generator.model

internal data class ProductFamily(
    val category: String,
    val names: List<String>,
    val packaging: List<ProductPackaging>,
)
