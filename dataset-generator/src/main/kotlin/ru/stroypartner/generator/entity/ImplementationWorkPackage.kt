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
@Table(name = "implementation_work_packages")
class ImplementationWorkPackage(
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    var project: ImplementationProject,
    @Column(name = "sequence_no", nullable = false)
    var sequenceNo: Int,
    @Column(name = "package_name", nullable = false, columnDefinition = "text")
    var packageName: String,
    @Column(name = "acceptance_criterion", nullable = false, columnDefinition = "text")
    var acceptanceCriterion: String,
    @Column(name = "planned_start", nullable = false)
    var plannedStart: LocalDate,
    @Column(name = "planned_end", nullable = false)
    var plannedEnd: LocalDate,
    @Column(name = "actual_start")
    var actualStart: LocalDate?,
    @Column(name = "actual_end")
    var actualEnd: LocalDate?,
    @Column(name = "budget", nullable = false, precision = 18, scale = 2)
    var budget: BigDecimal,
    @Id
    @SequenceGenerator(
        name = "implementation_work_packages_ids",
        sequenceName = "stroypartner.implementation_work_packages_package_id_seq",
        allocationSize = 1,
    )
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "implementation_work_packages_ids")
    @Column(name = "package_id")
    var id: Long? = null,
)
