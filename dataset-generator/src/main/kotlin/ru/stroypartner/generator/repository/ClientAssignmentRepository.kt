package ru.stroypartner.generator.repository

import org.springframework.data.jpa.repository.JpaRepository
import ru.stroypartner.generator.entity.ClientAssignment

interface ClientAssignmentRepository : JpaRepository<ClientAssignment, Long>
