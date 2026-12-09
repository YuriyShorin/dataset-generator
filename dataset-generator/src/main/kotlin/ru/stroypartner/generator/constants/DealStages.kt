package ru.stroypartner.generator.constants

object DealStages {
    const val REQUEST = "Заявка"
    const val PROPOSAL = "Коммерческое предложение"
    const val NEGOTIATION = "Переговоры"
    const val CONFIRMED_ORDER = "Подтверждённый заказ"
    val ALL = listOf(REQUEST, PROPOSAL, NEGOTIATION, CONFIRMED_ORDER)
}
