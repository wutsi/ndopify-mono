package com.wutsi.ndopify.esignature.ui.contract

import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.esignature.ui.ContractTypeLabels
import com.wutsi.ndopify.esignature.ui.sign.SignViews
import com.wutsi.ndopify.esignature.ui.signin.PendingSignIn
import com.wutsi.ndopify.web.core.service.TenantContext
import com.wutsi.ndopify.web.core.service.TenantFormatter
import org.springframework.stereotype.Service
import java.time.Clock
import java.util.Date

/** Builds the [ContractView] of a contract party's contract page: which step or unavailable state, and what it shows. */
@Service
class ContractViews(
    private val tenantContext: TenantContext,
    private val clock: Clock,
) {
    fun intro(): ContractView = ContractView(step = ContractView.STEP_INTRO)

    fun code(pending: PendingSignIn): ContractView =
        ContractView(
            step = ContractView.STEP_CODE,
            maskedEmail = SignViews.maskEmail(pending.email),
            codeExpiresAt = formatter().time(Date(pending.expiresAt)),
        )

    /**
     * Signed in. [contract] is the one the link's contract party belongs to, as found by a search restricted to the
     * signer's party: null when the link is someone else's. A contract not yet signed has no contract page.
     */
    fun build(contract: Contract?, stop: String? = null): ContractView {
        contract ?: return ContractView(step = ContractView.STEP_UNAVAILABLE)
        if (contract.signedAt == null) {
            return ContractView(step = ContractView.STEP_UNAVAILABLE)
        }
        val formatter = formatter()
        return ContractView(
            step = ContractView.STEP_CONTRACT,
            contractType = ContractTypeLabels.of(contract.type),
            contractNumber = contract.number,
            signedAt = contract.signedAt?.let(formatter::date),
            renewalActive = contract.autoRenewal && !contract.renewalEnded,
            renewalEnded = contract.renewalEnded,
            validUntil = contract.validUntil?.let(formatter::date),
            renewalHistory = contract.renewalHistory.takeIf { renewals -> renewals.isNotEmpty() }?.joinToString("\n") { renewal ->
                "Renouvelé le ${formatter.date(renewal.renewedAt)} jusqu'au ${formatter.date(renewal.validUntil)}"
            },
            stopAvailable = contract.autoRenewal && !contract.renewalEnded &&
                contract.validUntil?.after(Date(clock.millis())) == true,
            stop = stop?.takeIf { it in STOP_STATES },
        )
    }

    private fun formatter(): TenantFormatter = TenantFormatter(tenantContext.getTenant())

    private companion object {
        val STOP_STATES = setOf(ContractView.STOP_CONFIRM, ContractView.STOP_DONE, ContractView.STOP_FAILED)
    }
}
