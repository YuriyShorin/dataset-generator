package ru.stroypartner.generator.constants

object ScenarioTypes {
    const val LATE_CONTACT = "late_contact"
    const val INCOMPLETE = "incomplete"
    const val OVERLOAD = "overload"
    const val MISSING_ACTION = "missing_action"
    const val DECLINE_WITH_SLA = "decline_with_sla"
    const val REPEATED_TRANSFER = "repeated_transfer"
    const val STALE_CRM = "stale_crm"
    const val DISCOUNT_MARGIN = "discount_margin"
    const val FAILED_ATTEMPT = "failed_attempt"

    val ALL =
        listOf(
            LATE_CONTACT,
            INCOMPLETE,
            OVERLOAD,
            MISSING_ACTION,
            DECLINE_WITH_SLA,
            REPEATED_TRANSFER,
            STALE_CRM,
            DISCOUNT_MARGIN,
            FAILED_ATTEMPT,
        )
}
