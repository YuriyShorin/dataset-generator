package ru.stroypartner.generator.repository

import org.springframework.data.jpa.repository.JpaRepository
import ru.stroypartner.generator.entity.ImplementationProgress

interface ImplementationProgressRepository : JpaRepository<ImplementationProgress, Long>
