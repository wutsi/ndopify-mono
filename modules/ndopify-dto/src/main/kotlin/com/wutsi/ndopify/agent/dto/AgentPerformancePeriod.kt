package com.wutsi.ndopify.agent.dto

/** The window an agent's performance is read over. */
enum class AgentPerformancePeriod {
    UNKNOWN,

    /**
     * The trailing 12-month start-event cohort: offers answered and mandates took on whose answer/acceptance
     * timestamp is within the last 12 months, and visits created within the last 12 months, each reported in its
     * current state as of today. The API's default.
     */
    LAST_12_MONTHS,

    /** Every offer, mandate and visit of the agent, with no cutoff. */
    ALL_TIME,
}
