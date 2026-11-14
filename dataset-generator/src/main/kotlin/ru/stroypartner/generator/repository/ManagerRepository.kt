package ru.stroypartner.generator.repository

import org.springframework.data.jpa.repository.JpaRepository
import ru.stroypartner.generator.entity.Manager

interface ManagerRepository : JpaRepository<Manager, Long>
