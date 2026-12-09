package ru.stroypartner.generator.repository

import org.springframework.data.jpa.repository.JpaRepository
import ru.stroypartner.generator.entity.ClientCrmAbcHistory
import ru.stroypartner.generator.entity.ClientCrmAbcHistoryId

interface ClientCrmAbcHistoryRepository : JpaRepository<ClientCrmAbcHistory, ClientCrmAbcHistoryId>
