package ru.stroypartner.generator.entity

import jakarta.persistence.Column
import jakarta.persistence.EmbeddedId
import jakarta.persistence.Entity
import jakarta.persistence.Table

@Entity
@Table(name = "client_crm_abc_history")
class ClientCrmAbcHistory(
    @EmbeddedId
    var key: ClientCrmAbcHistoryId,
    @Column(name = "abc_class", nullable = false, length = 1)
    var abc: String,
) : NewEntity<ClientCrmAbcHistoryId>() {
    override fun getId(): ClientCrmAbcHistoryId = key
}
