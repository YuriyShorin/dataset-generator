package ru.stroypartner.generator.catalog

import ru.stroypartner.generator.constants.ClientTypes

/** Synthetic legal names; client type and sales channel remain separate attributes. */
internal object ClientNames {
    private val companies =
        listOf(
            "СтройАльянс",
            "ДомКомплект",
            "СтройРесурс",
            "МастерДом",
            "Основа",
            "СтройМаркет",
            "ДомСтрой",
            "СтройБаза",
            "МастерСнаб",
            "Крепкий дом",
            "СтройОпт",
            "ДомМастер",
            "СтройЛиния",
            "Фундамент",
            "СтройСфера",
            "Новый дом",
            "СтройПрофиль",
            "МастерСервис",
            "СтройПоставка",
            "ДомРесурс",
            "СтройФормат",
            "МастерКомплект",
            "СтройПоток",
            "ДомСнаб",
            "СтройВектор",
        )
    private val branches =
        listOf(
            "Центр",
            "Волга",
            "Урал",
            "Сибирь",
            "Юг",
            "Север",
            "Восток",
            "Запад",
            "Регион",
            "Профи",
            "Эксперт",
            "Плюс",
            "Премьер",
            "Гарант",
            "Прогресс",
            "Союз",
            "Развитие",
            "Перспектива",
            "Партнёр",
            "Резерв",
            "Индустрия",
            "Лидер",
            "Стандарт",
            "Практик",
        )

    fun legalName(
        index: Int,
        clientType: String,
    ): String {
        if (clientType == ClientTypes.STORE) return "ИП ${PersonNames.fullName(index)}"
        val companyIndex = index
        val company = companies[companyIndex % companies.size]
        val branch = branches[(companyIndex / companies.size) % branches.size]
        return "ООО «$company $branch»"
    }
}
