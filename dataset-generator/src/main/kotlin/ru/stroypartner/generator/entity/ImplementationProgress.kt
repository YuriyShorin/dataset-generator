package ru.stroypartner.generator.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.SequenceGenerator
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.LocalDate

@Entity
@Table(name = "implementation_progress")
class ImplementationProgress(
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "package_id", nullable = false)
    var workPackage: ImplementationWorkPackage,
    @Column(name = "report_date", nullable = false)
    var reportDate: LocalDate,
    @Column(name = "planned_fraction", nullable = false, precision = 9, scale = 6)
    var plannedFraction: BigDecimal,
    @Column(name = "completed_fraction", nullable = false, precision = 9, scale = 6)
    var completedFraction: BigDecimal,
    @Column(name = "actual_cost", nullable = false, precision = 18, scale = 2)
    var actualCost: BigDecimal,
    @Id
    @SequenceGenerator(
        name = "implementation_progress_ids",
        sequenceName = "stroypartner.implementation_progress_progress_id_seq",
        allocationSize = 1,
    )
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "implementation_progress_ids")
    @Column(name = "progress_id")
    var id: Long? = null,
)
