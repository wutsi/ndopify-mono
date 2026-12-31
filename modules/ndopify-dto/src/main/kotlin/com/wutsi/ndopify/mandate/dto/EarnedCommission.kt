package com.wutsi.ndopify.mandate.dto

import com.wutsi.ndopify.refdata.dto.Money

/**
 * The Earned commission a Mandate recorded at its Closing (#941, PRD-009 §5.1), read on a closed Mandate (#942): the
 * Mandate contract's Commission [rate], the Mandate's own rounded [commission] on the Deal's [base], the Deal's
 * [leaseTerm] on a rental, the Deal's [coBrokerageRate] and the listing Mandate's [coBrokerageShare] when two Agents
 * shared the Deal, and the Agent's [earned] commission (its own [commission] less the share it owes, or plus the share
 * it receives). Returned to the Mandate's Agent only (and an admin): never to its Customer nor to the Agent it is only
 * offered to.
 */
data class EarnedCommission(
    /** The Mandate contract's Commission rate, in %, as the contract states it (e.g. 8.33). */
    val rate: Double = 0.0,
    /** The Mandate's own Commission, rounded half-up to the nearest 1 000, in the Mandate's currency. */
    val commission: Money = Money(),
    /** The Deal's base: the accepted Offer's final sale price, or on a rental its rent × its lease term. */
    val base: Money = Money(),
    /** The Deal's lease term in months on a rental; null on a sale. */
    val leaseTerm: Int? = null,
    /** The Deal's Co-brokerage rate, in %, when two Agents shared the Deal; null otherwise. */
    val coBrokerageRate: Int? = null,
    /** The Co-brokerage share the listing Mandate's Agent owes, when one was recorded; null otherwise. */
    val coBrokerageShare: Money? = null,
    /** The Agent's Earned commission: its own Commission less the share it owes, or plus the share it receives. */
    val earned: Money = Money(),
)
