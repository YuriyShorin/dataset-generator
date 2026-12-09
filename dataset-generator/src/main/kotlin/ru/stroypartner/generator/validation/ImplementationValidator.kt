package ru.stroypartner.generator.validation

import ru.stroypartner.generator.catalog.SalesTerritories
import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.model.ImplementationSchedule
import ru.stroypartner.generator.model.SyntheticDataset
import java.math.BigDecimal

object ImplementationValidator {
    fun validate(
        data: SyntheticDataset,
        config: GeneratorProperties,
    ) {
        val project = data.implementationProjects.single()
        val schedule = ImplementationSchedule(config.implementationStart)
        check(project.plannedStart == schedule.start && project.plannedEnd == schedule.plannedEnd)
        check(project.actualStart == schedule.start.takeIf { it <= config.cutoff })
        check(project.actualEnd == schedule.actualEnd.takeIf { it <= config.cutoff })
        check(data.implementationPackages.size == 5)
        check(data.implementationProgress.map { it.reportDate } == data.implementationProgress.map { it.reportDate }.sorted())
        data.implementationProgress.chunked(data.implementationPackages.size).forEach { report ->
            check(report.map { it.reportDate }.distinct().size == 1)
            check(report.map { it.workPackage } == data.implementationPackages)
        }
        data.implementationPackages.forEach { workPackage ->
            check(workPackage.project === project && workPackage.budget.signum() > 0)
            check(workPackage.plannedStart >= project.plannedStart && workPackage.plannedEnd <= project.plannedEnd)
            check(workPackage.actualStart == null || workPackage.actualStart!! <= config.cutoff)
            check(workPackage.actualEnd == null || workPackage.actualEnd!! <= config.cutoff)
            val rows = data.implementationProgress.filter { it.workPackage === workPackage }.sortedBy { it.reportDate }
            check(rows.map { it.reportDate }.distinct().size == rows.size)
            rows.forEach {
                check(it.reportDate in config.start..config.cutoff)
                check(it.plannedFraction in BigDecimal.ZERO..BigDecimal.ONE)
                check(it.completedFraction in BigDecimal.ZERO..BigDecimal.ONE)
                check(it.actualCost.signum() >= 0)
                if (workPackage.actualStart == null || it.reportDate < workPackage.actualStart) {
                    check(it.completedFraction.signum() == 0 && it.actualCost.signum() == 0)
                }
                if (workPackage.actualEnd != null && it.reportDate >= workPackage.actualEnd) {
                    check(it.completedFraction.compareTo(BigDecimal.ONE) == 0)
                }
            }
            rows.zipWithNext().forEach { (a, b) ->
                check(b.plannedFraction >= a.plannedFraction && b.completedFraction >= a.completedFraction && b.actualCost >= a.actualCost)
            }
        }
        check(
            data.implementationProgress
                .groupBy { it.reportDate }
                .values
                .all { rows -> rows.size == data.implementationPackages.size },
        )
        data.transfers.forEach {
            val date = it.transferDate.toLocalDate()
            check(it.implementationProject === project && it.implementationPhase == schedule.phase(date))
            val expected = schedule.adoption(date, SalesTerritories.regions.indexOf(it.client.region), config.regions)
            check(kotlin.math.abs(it.adoptionProbability.toDouble() - expected) <= 0.000001)
            if (expected == 0.0) check(it.processVersion == "AS_IS")
            if (expected == 1.0) check(it.processVersion == "TO_BE")
        }
    }
}
