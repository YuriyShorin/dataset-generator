package ru.stroypartner.generator.repository

import org.springframework.data.jpa.repository.JpaRepository
import ru.stroypartner.generator.entity.Client

interface ClientRepository : JpaRepository<Client, Long>
