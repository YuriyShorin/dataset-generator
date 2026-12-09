package ru.stroypartner.generator.catalog

import ru.stroypartner.generator.constants.ProductCategories
import ru.stroypartner.generator.model.ProductPriceProfile
import java.math.BigDecimal

/** Modeling assumptions, not market quotations. Prices are per kg before packaging and SKU modifiers. */
internal object ProductPriceProfiles {
    val byCategory =
        mapOf(
            ProductCategories.ADHESIVE to ProductPriceProfile(BigDecimal("19"), BigDecimal("0.64")),
            ProductCategories.PLASTER to ProductPriceProfile(BigDecimal("12"), BigDecimal("0.68")),
            ProductCategories.PUTTY to ProductPriceProfile(BigDecimal("32"), BigDecimal("0.62")),
            ProductCategories.SELF_LEVELING_FLOOR to ProductPriceProfile(BigDecimal("24"), BigDecimal("0.69")),
            ProductCategories.FLOOR_SCREED to ProductPriceProfile(BigDecimal("9"), BigDecimal("0.73")),
            ProductCategories.MASONRY_MIX to ProductPriceProfile(BigDecimal("14"), BigDecimal("0.71")),
            ProductCategories.GROUT to ProductPriceProfile(BigDecimal("180"), BigDecimal("0.58")),
            ProductCategories.WATERPROOFING to ProductPriceProfile(BigDecimal("110"), BigDecimal("0.61")),
            ProductCategories.REPAIR_MIX to ProductPriceProfile(BigDecimal("140"), BigDecimal("0.63")),
            ProductCategories.SAND_CONCRETE to ProductPriceProfile(BigDecimal("6"), BigDecimal("0.76")),
        )
}
