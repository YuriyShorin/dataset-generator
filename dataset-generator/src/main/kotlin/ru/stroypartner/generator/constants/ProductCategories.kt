package ru.stroypartner.generator.constants

object ProductCategories {
    const val ADHESIVE = "Плиточный клей"
    const val PLASTER = "Штукатурка"
    const val PUTTY = "Шпаклёвка"
    const val SELF_LEVELING_FLOOR = "Наливной пол"
    const val FLOOR_SCREED = "Стяжка пола"
    const val MASONRY_MIX = "Кладочная смесь"
    const val GROUT = "Затирка для швов"
    const val WATERPROOFING = "Гидроизоляция"
    const val REPAIR_MIX = "Ремонтная смесь"
    const val SAND_CONCRETE = "Пескобетон"

    val ALL =
        listOf(ADHESIVE, PLASTER, PUTTY, SELF_LEVELING_FLOOR, FLOOR_SCREED, MASONRY_MIX, GROUT, WATERPROOFING, REPAIR_MIX, SAND_CONCRETE)
}
