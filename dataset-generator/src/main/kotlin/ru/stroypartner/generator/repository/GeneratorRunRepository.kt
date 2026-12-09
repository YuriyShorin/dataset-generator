package ru.stroypartner.generator.repository

import org.springframework.data.jpa.repository.JpaRepository
import ru.stroypartner.generator.entity.GeneratorRun

interface GeneratorRunRepository : JpaRepository<GeneratorRun, Long>
