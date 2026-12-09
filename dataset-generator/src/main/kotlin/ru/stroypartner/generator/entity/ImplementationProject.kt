package ru.stroypartner.generator.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.SequenceGenerator
import jakarta.persistence.Table
import java.time.LocalDate

@Entity
@Table(name = "implementation_projects")
class ImplementationProject(
    @Column(name = "project_name", nullable = false, columnDefinition = "text")
    var projectName: String,
    @Column(name = "planned_start", nullable = false)
    var plannedStart: LocalDate,
    @Column(name = "planned_end", nullable = false)
    var plannedEnd: LocalDate,
    @Column(name = "actual_start")
    var actualStart: LocalDate?,
    @Column(name = "actual_end")
    var actualEnd: LocalDate?,
    @Column(name = "pilot_region", nullable = false, columnDefinition = "text")
    var pilotRegion: String,
    @Id
    @SequenceGenerator(
        name = "implementation_projects_ids",
        sequenceName = "stroypartner.implementation_projects_project_id_seq",
        allocationSize = 1,
    )
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "implementation_projects_ids")
    @Column(name = "project_id")
    var id: Long? = null,
)
