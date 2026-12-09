package ru.stroypartner.generator.catalog

import ru.stroypartner.generator.constants.ProductCategories
import ru.stroypartner.generator.constants.ProductUnits
import ru.stroypartner.generator.entity.Product
import ru.stroypartner.generator.model.ProductFamily
import ru.stroypartner.generator.model.ProductPackaging

/** Dry mixes; quantity and price refer to one package of the stated weight. */
internal object ProductCatalog {
    private val families =
        listOf(
            ProductFamily(
                ProductCategories.ADHESIVE,
                listOf(
                    "Клей плиточный базовый",
                    "Клей плиточный усиленный",
                    "Клей плиточный для керамогранита",
                    "Клей плиточный для тёплого пола",
                ),
                listOf(ProductPackaging(ProductUnits.BAG, 25), ProductPackaging(ProductUnits.BAG, 20)),
            ),
            ProductFamily(
                ProductCategories.PLASTER,
                listOf(
                    "Штукатурка гипсовая универсальная",
                    "Штукатурка цементная фасадная",
                    "Штукатурка гипсовая облегчённая",
                    "Штукатурка цементно-известковая",
                ),
                listOf(ProductPackaging(ProductUnits.BAG, 30), ProductPackaging(ProductUnits.BAG, 25)),
            ),
            ProductFamily(
                ProductCategories.PUTTY,
                listOf(
                    "Шпаклёвка гипсовая базовая",
                    "Шпаклёвка полимерная финишная",
                    "Шпаклёвка цементная влагостойкая",
                    "Шпаклёвка гипсовая для швов гипсокартона",
                ),
                listOf(ProductPackaging(ProductUnits.BAG, 20), ProductPackaging(ProductUnits.BAG, 5)),
            ),
            ProductFamily(
                ProductCategories.SELF_LEVELING_FLOOR,
                listOf(
                    "Наливной пол универсальный",
                    "Наливной пол быстротвердеющий",
                    "Наливной пол тонкослойный",
                    "Наливной пол для тёплого пола",
                ),
                listOf(ProductPackaging(ProductUnits.BAG, 20), ProductPackaging(ProductUnits.BAG, 25)),
            ),
            ProductFamily(
                ProductCategories.FLOOR_SCREED,
                listOf("Стяжка цементная базовая", "Стяжка цементная армированная", "Стяжка быстротвердеющая", "Стяжка для наружных работ"),
                listOf(ProductPackaging(ProductUnits.BAG, 25), ProductPackaging(ProductUnits.BAG, 40)),
            ),
            ProductFamily(
                ProductCategories.MASONRY_MIX,
                listOf(
                    "Смесь кладочная универсальная",
                    "Смесь кладочная для облицовочного кирпича",
                    "Смесь кладочная теплоизоляционная",
                    "Смесь кладочная зимняя",
                ),
                listOf(ProductPackaging(ProductUnits.BAG, 25), ProductPackaging(ProductUnits.BAG, 40)),
            ),
            ProductFamily(
                ProductCategories.GROUT,
                listOf("Затирка цементная белая", "Затирка цементная серая", "Затирка цементная бежевая", "Затирка цементная графитовая"),
                listOf(ProductPackaging(ProductUnits.PACKET, 2), ProductPackaging(ProductUnits.BUCKET, 5)),
            ),
            ProductFamily(
                ProductCategories.WATERPROOFING,
                listOf(
                    "Гидроизоляция цементная обмазочная",
                    "Гидроизоляция цементная проникающая",
                    "Гидроизоляция цементная для бассейнов",
                    "Гидроизоляция цементная для подвалов",
                ),
                listOf(ProductPackaging(ProductUnits.BUCKET, 5), ProductPackaging(ProductUnits.BAG, 20)),
            ),
            ProductFamily(
                ProductCategories.REPAIR_MIX,
                listOf(
                    "Смесь ремонтная для бетона",
                    "Смесь ремонтная быстротвердеющая",
                    "Смесь ремонтная для заделки трещин",
                    "Смесь ремонтная для выравнивания кромок",
                ),
                listOf(ProductPackaging(ProductUnits.BOX, 2), ProductPackaging(ProductUnits.BAG, 25)),
            ),
            ProductFamily(
                ProductCategories.SAND_CONCRETE,
                listOf("Пескобетон универсальный", "Пескобетон мелкозернистый", "Пескобетон для оснований", "Пескобетон высокопрочный"),
                listOf(ProductPackaging(ProductUnits.BAG, 40), ProductPackaging(ProductUnits.BAG, 25)),
            ),
        )

    val capacity: Int = families.sumOf { it.names.size * it.packaging.size }

    fun product(index: Int): Product {
        require(index in 0 until capacity) { "Каталог содержит $capacity уникальных SKU; расширьте справочник для большего масштаба" }
        val family = families[index % families.size]
        val variantIndex = index / families.size
        val name = family.names[variantIndex % family.names.size]
        val packaging = family.packaging[(variantIndex / family.names.size) % family.packaging.size]
        return Product("$name, ${packaging.weightKg} кг", family.category, packaging.unit)
    }
}
