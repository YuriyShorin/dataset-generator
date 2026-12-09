package ru.stroypartner.generator.service

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.model.GenerationSummary
import ru.stroypartner.generator.persistence.HibernateDatasetWriter
import ru.stroypartner.generator.repository.DatabaseStateRepository

@Service
class DatasetLoadService(
    private val generator: DatasetGeneratorService,
    private val state: DatabaseStateRepository,
    private val writer: HibernateDatasetWriter,
) {
    @Transactional
    fun load(properties: GeneratorProperties): GenerationSummary {
        state.lockAndReplace()
        val data = generator.generate(properties)
        writer.write(data, properties)
        return data.summary()
    }
}
