package ru.stroypartner.generator.service

import org.springframework.stereotype.Service
import ru.stroypartner.generator.calculation.AbcCalculator
import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.generation.ClientBehaviourGenerator
import ru.stroypartner.generator.generation.ContactTaskGenerator
import ru.stroypartner.generator.generation.CrmHistoryGenerator
import ru.stroypartner.generator.generation.ImplementationGenerator
import ru.stroypartner.generator.generation.PortfolioBalancer
import ru.stroypartner.generator.generation.PurchaseGenerator
import ru.stroypartner.generator.generation.ReferenceDataGenerator
import ru.stroypartner.generator.generation.TransferGenerator
import ru.stroypartner.generator.model.SyntheticDataset
import ru.stroypartner.generator.report.DatasetReport
import ru.stroypartner.generator.report.ScenarioReport
import ru.stroypartner.generator.validation.DatasetValidator
import kotlin.random.Random

@Service
class DatasetGeneratorService {
    fun generate(config: GeneratorProperties): SyntheticDataset {
        val random = Random(config.seed)
        val data = SyntheticDataset()
        ReferenceDataGenerator.populate(data, config, random)
        val behaviours = ClientBehaviourGenerator.generate(data, config, random)
        ImplementationGenerator.populate(data, config)
        behaviours.forEachIndexed { index, behaviour -> TransferGenerator.generate(data, config, random, index, behaviour) }
        PortfolioBalancer.rebalance(data, random)
        behaviours.forEach { ContactTaskGenerator.generate(data, config, random, it) }
        behaviours.forEach { PurchaseGenerator.generate(data, config, random, it) }
        AbcCalculator.populate(data, config)
        CrmHistoryGenerator.populate(data, config)
        DatasetValidator.validate(data, config)
        data.metrics = DatasetReport.calculate(data, config)
        data.scenarios.forEach { it.observed = ScenarioReport.calculate(data, it) }
        return data
    }
}
