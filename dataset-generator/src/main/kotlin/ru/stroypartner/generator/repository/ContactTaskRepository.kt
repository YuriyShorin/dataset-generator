package ru.stroypartner.generator.repository

import org.springframework.data.jpa.repository.JpaRepository
import ru.stroypartner.generator.entity.ContactTask

interface ContactTaskRepository : JpaRepository<ContactTask, Long>
