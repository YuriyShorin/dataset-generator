package ru.stroypartner.generator.generation

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import ru.stroypartner.generator.calculation.Money
import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.model.ImplementationSchedule
import ru.stroypartner.generator.service.DatasetGeneratorService
import java.math.BigDecimal
import java.time.LocalDate

class ImplementationTest {
    @Test
    fun `each report date contains all packages before the next report is generated`() {
        val data = DatasetGeneratorService().generate(GeneratorProperties(clients = 40, managers = 6, products = 30))
        val rows = data.implementationProgress
        assertEquals(260, rows.size)
        rows.zipWithNext().forEach { (a, b) -> assertTrue(a.reportDate <= b.reportDate) }
        rows.chunked(5).forEach { report ->
            assertEquals(1, report.map { it.reportDate }.distinct().size)
            assertEquals(listOf(1, 2, 3, 4, 5), report.map { it.workPackage.sequenceNo })
        }
        assertEquals(LocalDate.parse("2025-01-12"), rows[4].reportDate)
        assertEquals(LocalDate.parse("2025-01-19"), rows[5].reportDate)
        assertEquals(BigDecimal("2196471.65"), rows.takeLast(5).sumOf { it.actualCost })
    }

    @Test
    fun `baseline is 16 weeks and earned value exposes delay and overrun independently of spending`() {
        val data = DatasetGeneratorService().generate(GeneratorProperties(clients = 40, managers = 6, products = 30))
        val project = data.implementationProjects.single()
        assertEquals(LocalDate.parse("2025-01-13"), project.plannedStart)
        assertEquals(LocalDate.parse("2025-05-04"), project.plannedEnd)
        assertEquals(LocalDate.parse("2025-05-18"), project.actualEnd)
        val budget = data.implementationPackages.sumOf { it.budget }
        assertEquals(BigDecimal("2000000.00"), budget)
        val plannedFinish = data.implementationProgress.filter { it.reportDate == project.plannedEnd }
        val pv = plannedFinish.sumOf { Money.round(it.workPackage.budget * it.plannedFraction) }
        val ev = plannedFinish.sumOf { Money.round(it.workPackage.budget * it.completedFraction) }
        val ac = plannedFinish.sumOf { it.actualCost }
        assertEquals(budget, pv)
        assertTrue(ev < pv, "SPI < 1 at baseline finish: work remains")
        assertTrue(ac > ev, "CPI < 1: spending exceeds the budgeted value of accepted work")
        val actualFinish = data.implementationProgress.filter { it.reportDate == project.actualEnd }
        assertEquals(budget, actualFinish.sumOf { Money.round(it.workPackage.budget * it.completedFraction) })
        assertTrue(actualFinish.sumOf { it.actualCost } > budget)
        val closing = data.implementationProgress.filter { it.reportDate == LocalDate.parse("2025-12-31") }
        assertEquals(actualFinish.sumOf { it.actualCost }, closing.sumOf { it.actualCost })
        val zero = data.implementationProgress.filter { it.reportDate == project.plannedStart.minusDays(1) }
        assertEquals(5, zero.size)
        assertTrue(zero.all { it.plannedFraction.signum() == 0 && it.completedFraction.signum() == 0 && it.actualCost.signum() == 0 })
    }

    @Test
    fun `pilot rollout and stable operation create three cohorts without relabeling old transfers`() {
        val config = GeneratorProperties()
        val data = DatasetGeneratorService().generate(config)
        val schedule = ImplementationSchedule(config.implementationStart)
        val pilotRegion = data.implementationProjects.single().pilotRegion
        assertEquals(LocalDate.parse("2025-03-17"), schedule.pilotStart)
        assertEquals(LocalDate.parse("2025-04-21"), schedule.rolloutStart)
        assertEquals(LocalDate.parse("2025-05-19"), schedule.stableStart)
        assertEquals(setOf("AS_IS", "IMPLEMENTATION", "TO_BE"), data.transfers.map { it.implementationPhase }.toSet())
        val during = data.transfers.filter { it.implementationPhase == "IMPLEMENTATION" }
        assertEquals(setOf("AS_IS", "TO_BE"), during.map { it.processVersion }.toSet())
        assertTrue(data.transfers.filter { it.transferDate.toLocalDate() < schedule.pilotStart }.all { it.processVersion == "AS_IS" })
        val pilot = data.transfers.filter { it.transferDate.toLocalDate() in schedule.pilotStart..<schedule.rolloutStart }
        assertTrue(pilot.isNotEmpty())
        assertTrue(pilot.filter { it.processVersion == "TO_BE" }.all { it.client.region == pilotRegion })
        assertTrue(data.transfers.filter { it.transferDate.toLocalDate() >= schedule.stableStart }.all { it.processVersion == "TO_BE" })
        val before = data.transfers.filter { it.implementationPhase == "AS_IS" }
        assertTrue(before.all { it.processVersion == "AS_IS" && it.adoptionProbability.signum() == 0 })
    }

    @Test
    fun `partial cutoff has no future actuals or progress and a shifted start moves the deployment`() {
        val config = GeneratorProperties(clients = 40, managers = 6, products = 30, cutoff = LocalDate.parse("2025-03-19"))
        val data = DatasetGeneratorService().generate(config)
        assertEquals(null, data.implementationProjects.single().actualEnd)
        assertTrue(data.implementationProgress.all { it.reportDate <= config.cutoff })
        val finalRows = data.implementationProgress.filter { it.reportDate == config.cutoff }
        assertEquals(5, finalRows.size)
        assertTrue(data.implementationPackages.filter { it.sequenceNo >= 4 }.all { it.actualEnd == null })
        val scale = data.implementationPackages.single { it.sequenceNo == 5 }
        assertEquals(null, scale.actualStart)
        assertTrue(data.implementationProgress.filter { it.workPackage === scale }.all { it.actualCost.signum() == 0 })
        val shifted = config.copy(implementationStart = LocalDate.parse("2025-06-02"))
        val future = DatasetGeneratorService().generate(shifted)
        assertTrue(future.implementationProgress.isEmpty())
        assertEquals(null, future.implementationProjects.single().actualStart)
        assertTrue(future.transfers.all { it.implementationPhase == "AS_IS" && it.processVersion == "AS_IS" })
    }
}
