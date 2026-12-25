package com.wutsi.ndopify.esignature.ui.contract

/**
 * What `contract.html` shows (model attribute `view`), dates already in the tenant's format. The [STEP_UNAVAILABLE]
 * step carries nothing of the contract.
 */
data class ContractView(
    val step: String,
    val contractType: String? = null,
    val contractNumber: String? = null,
    val signedAt: String? = null,
    val renewalActive: Boolean = false,
    val renewalEnded: Boolean = false,
    val validUntil: String? = null,
    val renewalHistory: String? = null,
    val stopAvailable: Boolean = false,
    val stop: String? = null,
    val maskedEmail: String? = null,
    val codeExpiresAt: String? = null,
) {
    companion object {
        const val STEP_INTRO = "intro"
        const val STEP_CODE = "code"
        const val STEP_CONTRACT = "contract"
        const val STEP_UNAVAILABLE = "unavailable"

        const val STOP_CONFIRM = "confirm"
        const val STOP_DONE = "done"
        const val STOP_FAILED = "failed"
    }
}
