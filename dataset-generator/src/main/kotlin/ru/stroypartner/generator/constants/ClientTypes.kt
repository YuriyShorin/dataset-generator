package ru.stroypartner.generator.constants

object ClientTypes {
    const val FEDERAL_CHAIN = "Федеральная сеть"
    const val REGIONAL_CHAIN = "Региональная сеть"
    const val STORE = "Магазин"
    const val DEALER = "Дилер"
    val ALL = listOf(FEDERAL_CHAIN, REGIONAL_CHAIN, STORE, DEALER)
}
