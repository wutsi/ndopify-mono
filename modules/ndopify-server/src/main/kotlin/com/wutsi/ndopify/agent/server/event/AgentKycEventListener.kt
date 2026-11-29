package com.wutsi.ndopify.agent.server.event

import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.party.server.event.KycCaseCompletedEvent
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component

@Component
class AgentKycEventListener(
    private val service: AgentService,
) {
    /**
     * Synchronous, inside the KYC transaction: a VERIFIED event sets `joinedAt`, committing (or rolling back) with it.
     * Lets the party domain stay unaware of agents. Since #356 `KycService` resolves KYC cases REJECTED and emits no
     * VERIFIED case event, KYC no longer sets `joinedAt`.
     */
    @EventListener
    fun onKycCaseCompleted(event: KycCaseCompletedEvent) {
        if (event.status == KycStatus.VERIFIED) {
            service.onKycVerified(event.partyId)
        }
    }
}
