package com.wutsi.ndopify.onboarding.server.service

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.onboarding.server.conversation.ChatButton
import com.wutsi.ndopify.onboarding.server.conversation.ChatReply
import com.wutsi.ndopify.onboarding.server.conversation.MandateListRules
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingActions
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service

/**
 * The channel-neutral open-mandates flow of one linked agent: `/mandates` (or the bot-menu action) lists the
 * agent's own open mandates in the linked tenant — Search and Listing, rent and sale, newest first — five per page,
 * each button labelled through [MandateListLabels] and opening `{partnerCentralUrl}/mandates/{id}`; a page tap
 * re-reads the current open mandates and clamps a vanished page to the current last page (or replies with the empty
 * copy when none remains), returning one `inPlace` reply while `/mandates` sends a new message. An unverified party
 * gets the KYC reply on `/mandates` and null on a page action; a tenant with a blank or null `partnerCentralUrl` gets
 * the dedicated refusal on both, with no mandate and no label lookup. The candidate's tenant is read in the caller's
 * [TenantContext]; the service reads no onboarding draft, photo selection or position selection and imports no
 * Telegram type.
 */
@Service
class MandateListService(
    private val mandateDao: MandateRepository,
    private val agentService: AgentService,
    private val tenantService: TenantService,
    private val labels: MandateListLabels,
) {
    /**
     * Starts the open-mandates list for [agentId]: refuses an unverified party with
     * [OnboardingCopy.unverified], refuses a tenant without Partner Central URL with
     * [OnboardingCopy.mandatesUnavailable], otherwise returns page 1 as a normal reply ([ChatReply.inPlace] false),
     * or the empty reply with *Ajouter un bien* when the agent has no open mandate.
     */
    fun start(agentId: Long): ChatReply {
        val (agent, tenant) = load(agentId)
        if (agent.party.kycStatus != KycStatus.VERIFIED) return OnboardingCopy.unverified(tenant.partnerCentralUrl)
        if (!hasPartnerCentral(tenant)) return OnboardingCopy.mandatesUnavailable()
        return pageReply(agentId, tenant, page = 1, inPlace = false)
    }

    /**
     * Handles an open-mandates button action for [agentId]: null for a non-mandates or malformed/non-positive page
     * action, an unverified agent or a missing tenant; otherwise the requested page re-read (clamped to the current
     * last page, or the empty reply when none remains) as an in-place reply, or the no-URL refusal in place.
     */
    fun onAction(agentId: Long, action: String): ChatReply? {
        if (!OnboardingActions.isMandates(action)) return null
        val page = OnboardingActions.parseMandatesPage(action) ?: return null
        val (agent, tenant) = load(agentId)
        if (agent.party.kycStatus != KycStatus.VERIFIED) return null
        if (!hasPartnerCentral(tenant)) return OnboardingCopy.mandatesUnavailable().copy(inPlace = true)
        return pageReply(agentId, tenant, page, inPlace = true)
    }

    private fun pageReply(agentId: Long, tenant: TenantEntity, page: Int, inPlace: Boolean): ChatReply {
        val mandates = mandateDao.findOpenByAgentId(agentId, MandateListRules.ACTIVE)
        if (mandates.isEmpty()) return inPlace(OnboardingCopy.mandatesEmpty(), inPlace)
        val pageCount = MandateListRules.pageCount(mandates.size)
        val current = MandateListRules.clampPage(page, mandates.size)
        val base = tenant.partnerCentralUrl!!.trim().trimEnd('/')
        val rows = mandates.drop((current - 1) * MandateListRules.PAGE_SIZE)
            .take(MandateListRules.PAGE_SIZE)
            .map { ChatButton(labels.of(it, tenant), url = "$base/mandates/${it.id}") }
        val buttons = rows +
            (
                if (current > 1) {
                    listOf(
                        ChatButton(
                            OnboardingCopy.MANDATES_PREVIOUS,
                            OnboardingActions.mandatesPage(current - 1),
                        ),
                    )
                } else {
                    emptyList()
                }
                ) +
            (
                if (current < pageCount) {
                    listOf(
                        ChatButton(
                            OnboardingCopy.MANDATES_NEXT,
                            OnboardingActions.mandatesPage(current + 1),
                        ),
                    )
                } else {
                    emptyList()
                }
                )
        return inPlace(OnboardingCopy.mandatesList(mandates.size, current, pageCount, buttons), inPlace)
    }

    private fun inPlace(reply: ChatReply, inPlace: Boolean): ChatReply =
        if (inPlace) reply.copy(inPlace = true) else reply

    private fun hasPartnerCentral(tenant: TenantEntity): Boolean = !tenant.partnerCentralUrl.isNullOrBlank()

    private fun load(agentId: Long): Pair<AgentEntity, TenantEntity> {
        val tenantId = TenantContext.get() ?: throw IllegalStateException("No tenant in context")
        return agentService.findWithNeighborhoodsById(agentId) to tenantService.findById(tenantId)
    }
}
