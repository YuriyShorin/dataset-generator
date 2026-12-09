package ru.stroypartner.generator.entity

import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import org.hibernate.annotations.TimeZoneStorage
import org.hibernate.annotations.TimeZoneStorageType
import java.io.Serializable
import java.time.OffsetDateTime

@Embeddable
data class ClientCrmAbcHistoryId(
    @Column(name = "client_id")
    var clientId: Long = 0,
    @TimeZoneStorage(TimeZoneStorageType.NATIVE)
    @Column(name = "recorded_at")
    var date: OffsetDateTime = OffsetDateTime.MIN,
) : Serializable
