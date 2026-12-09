package ru.stroypartner.generator.repository

import org.springframework.data.jpa.repository.JpaRepository
import ru.stroypartner.generator.entity.ClientAbcHistory
import ru.stroypartner.generator.entity.ClientAbcHistoryId

interface ClientAbcHistoryRepository : JpaRepository<ClientAbcHistory, ClientAbcHistoryId>
