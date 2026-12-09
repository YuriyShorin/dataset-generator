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
@Table(name = "managers")
class Manager(
    @Column(name = "manager_name", nullable = false, columnDefinition = "text")
    var managerName: String,
    @Column(name = "sales_group", nullable = false, columnDefinition = "text")
    var salesGroup: String,
    @Column(name = "hire_date", nullable = false)
    var hireDate: LocalDate,
    @Column(name = "termination_date", nullable = true)
    var terminationDate: LocalDate?,
    @Id
    @SequenceGenerator(name = "managers_ids", sequenceName = "stroypartner.managers_manager_id_seq", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "managers_ids")
    @Column(name = "manager_id")
    var id: Long? = null,
)
