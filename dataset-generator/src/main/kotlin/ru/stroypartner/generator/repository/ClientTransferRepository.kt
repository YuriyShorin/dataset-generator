package ru.stroypartner.generator.repository

import org.springframework.data.jpa.repository.JpaRepository
import ru.stroypartner.generator.entity.ClientTransfer

interface ClientTransferRepository : JpaRepository<ClientTransfer, Long>
