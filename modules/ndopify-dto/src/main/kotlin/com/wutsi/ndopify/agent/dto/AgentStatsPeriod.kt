package com.wutsi.ndopify.agent.dto

/** The window an agent's stats are read over. */
enum class AgentStatsPeriod {
    UNKNOWN,

    /**
     * The trailing 12-month start-event cohort: assignments answered and mandates taken on whose answer/acceptance
     * timestamp is within the last 12 months, and visits created within the last 12 months, each reported in its
     * current state as of today. The API's default.
     */
    LAST_12_MONTHS,

    /** Every assignment, mandate and visit of the agent, with no cutoff. */
    ALL_TIME,
}
