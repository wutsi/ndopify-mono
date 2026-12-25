package com.wutsi.ndopify.contract.server.service

/**
 * What a contract's renewal needs from the mandate that owns it. Declared by the contract domain and implemented by
 * the mandate one ([com.wutsi.ndopify.mandate.server.service.MandateContractStatusProvider]), so that the contract
 * never depends on the mandate. A contract with no mandate — a lease agreement — has no mandate id and never ended.
 */
interface MandateStatusProvider {
    /** True when the mandate linked to [contractId] is CLOSED or CANCELLED; false when none is linked. */
    fun isEnded(contractId: String): Boolean

    /** The id of the mandate linked to [contractId], or null when none is linked. */
    fun mandateId(contractId: String): Long?

    /** True when [partyId] is the agent of the mandate linked to [contractId]; false when none is linked or another. */
    fun isAgent(contractId: String, partyId: Long): Boolean
}
