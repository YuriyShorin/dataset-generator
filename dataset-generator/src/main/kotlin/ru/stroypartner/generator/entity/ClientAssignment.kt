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
import org.hibernate.annotations.TimeZoneStorage
import org.hibernate.annotations.TimeZoneStorageType
import java.time.OffsetDateTime

@Entity
@Table(name = "client_assignments")
class ClientAssignment(
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    var client: Client,
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "manager_id", nullable = false)
    var manager: Manager,
    @TimeZoneStorage(TimeZoneStorageType.NATIVE)
    @Column(name = "valid_from", nullable = false)
    var validFrom: OffsetDateTime,
    @TimeZoneStorage(TimeZoneStorageType.NATIVE)
    @Column(name = "valid_to", nullable = true)
    var validTo: OffsetDateTime?,
    @Id
    @SequenceGenerator(
        name = "client_assignments_ids",
        sequenceName = "stroypartner.client_assignments_assignment_id_seq",
        allocationSize = 1,
    )
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "client_assignments_ids")
    @Column(name = "assignment_id")
    var id: Long? = null,
)
