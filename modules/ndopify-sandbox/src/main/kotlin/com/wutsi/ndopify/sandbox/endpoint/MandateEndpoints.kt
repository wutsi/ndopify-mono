package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.dto.CreateMandateRequest
import com.wutsi.ndopify.mandate.dto.CreateMandateResponse
import com.wutsi.ndopify.mandate.dto.GetMandateCoBrokerageResponse
import com.wutsi.ndopify.mandate.dto.GetMandateResponse
import com.wutsi.ndopify.mandate.dto.GetOwnershipVerificationResponse
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStats
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.dto.OwnershipVerification
import com.wutsi.ndopify.mandate.dto.OwnershipVerificationStatus
import com.wutsi.ndopify.mandate.dto.RequestMandateApprovalRequest
import com.wutsi.ndopify.mandate.dto.SearchMandateDocumentResponse
import com.wutsi.ndopify.mandate.dto.SearchMandateRequest
import com.wutsi.ndopify.mandate.dto.SearchMandateResponse
import com.wutsi.ndopify.mandate.dto.SearchMandateStatsRequest
import com.wutsi.ndopify.mandate.dto.SearchMandateStatsResponse
import com.wutsi.ndopify.mandate.dto.UpdateMandateVisitFeeRequest
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.sandbox.mail.ConfirmationToken
import com.wutsi.ndopify.sandbox.mail.MandateConfirmationMailet
import com.wutsi.ndopify.sandbox.world.SandboxListings
import com.wutsi.ndopify.sandbox.world.SandboxMandates
import com.wutsi.ndopify.sandbox.world.SandboxVisitsAndOffers
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.math.BigDecimal
import java.time.Clock

/**
 * The mandate reads of Partner Central's home (*Mandats proposés*, *Mes mandats*) and mandate page, for the signed-in
 * persona ([MandateAccess]).
 *
 * The search never trusts `agent-id`: without `offered-to` it starts from the persona's own mandates, and with it
 * from the mandates offered to the persona, only when `offered-to` is the persona's own agent id (any other answers
 * empty). It then applies the filters Partner Central sends: `id`, `status`, `closed-from` (which only narrows the
 * `CLOSED` and `CANCELLED` ones), `offset` and `limit`.
 *
 * The owner check and the co-brokerage share are a LISTING mandate's (`400 MANDATE_NOT_LISTING` for a SEARCH, after
 * the access check), and, with the documents, its agent's only: the agent it is only offered to gets a `403`, as on
 * the server. The stats are one per mandate asked that the persona may read (unknown or foreign ids are left out),
 * counting its matches as the server's `MandateStatsService` does: `properties` the matched pool (its
 * `MATCHED_STATUSES`), `interested` the ACCEPTED ones, `upcomingVisits` the open visits still in their window
 * ([SandboxVisitsAndOffers.isUpcoming]) and `offers` every offer of the mandate; the world has no completed visit. A LISTING
 * mandate the world gives no owner check or share answers the server's state without one: a
 * `PENDING` check (no document read yet) and the default share.
 *
 * The visit-fee write (`POST /v1/mandates/{id}/visit-fee`) answers 200 for the persona's own mandate, after
 * [MandateAccess.ownMandate] (403 otherwise), and changes nothing; it has no listing check, so a SEARCH mandate's fee
 * is accepted as on the server.
 *
 * The contract send (`POST /v1/mandates/{id}/request-approval`) answers an empty 200 and keeps nothing, after the checks
 * of the server's `MandateContractService.requestApproval`, in its order: `400 HTTP_INVALID_PARAMETER` for the commission
 * then the duration, [MandateAccess.ownMandate], then `409 MANDATE_CANNOT_BE_APPROVED` unless the mandate waits for a
 * first send or for its signature. The visit fee is accepted unchecked: no page sends one (#886).
 *
 * The creation (`POST /v1/mandates`) is the public forms': the listing's "Contacter l'agent" and Partner Central's
 * *Trouver un bien* and *Proposer un bien*, public on the server, so any caller, signed in or not. It always answers
 * what the server answers a first-time visitor: a mandate waiting for its e-mail confirmation
 * (`confirmationRequired`, the server's [CONFIRMATION_TTL_HOURS] window, the address masked as the server's
 * `EmailAddress.mask` does), under [CREATED_MANDATE_ID]. It sends the server's confirmation e-mail to the sandbox's
 * inbox first ([MandateConfirmationMailet]); an inbox that is down never fails the form. Nothing is kept and nothing
 * beyond Spring's binding is checked: the forms validate on the web side, and the server's rules (an existing customer,
 * the daily cap) are not simulated. The request holds a visitor's contact, so it is never logged.
 */
@RestController
@RequestMapping("/v1/mandates")
class MandateEndpoints(
    private val access: MandateAccess,
    private val world: SandboxMandates,
    private val listings: SandboxListings,
    private val visitsAndOffers: SandboxVisitsAndOffers,
    private val confirmationMailet: MandateConfirmationMailet,
    private val clock: Clock,
) {
    companion object {
        /** The id every creation answers: no mandate of the world has it, since nothing is kept. */
        const val CREATED_MANDATE_ID = 3999L

        /** The server's `ndopify.mandate.confirmation.ttl-hours` default. */
        const val CONFIRMATION_TTL_HOURS = 72

        private const val MASK = "•••"

        // CommissionRates and MandateContractService.requestApproval
        private val COMMISSION_RATES = BigDecimal("1")..BigDecimal("20")
        private const val COMMISSION_MAX_SCALE = 2
        private val DURATION_MONTHS = 1..36
        private val SENDABLE = setOf(MandateStatus.ASSIGNED, MandateStatus.PENDING_APPROVAL)

        private val ENDED = setOf(MandateStatus.CLOSED, MandateStatus.CANCELLED)

        // MandateStatsService.MATCHED_STATUSES
        private val MATCHED_STATUSES =
            setOf(MatchStatus.ACTIVE, MatchStatus.PROPOSED, MatchStatus.ACCEPTED, MatchStatus.EXPIRED)
    }

    @GetMapping
    fun search(@ModelAttribute request: SearchMandateRequest): SearchMandateResponse {
        val candidates = when (request.offeredTo) {
            null -> world.mandates.filter { access.isAgent(it) }
            access.agentId() -> world.mandates.filter { access.isOffered(it) }
            else -> emptyList()
        }
        val mandates = candidates
            .filter { request.ids.isEmpty() || it.id in request.ids }
            .filter { request.statuses.isEmpty() || it.status in request.statuses }
            .filter { ended(it, request) }
            .sortedByDescending { it.createdAt }
            .drop(request.offset)
            .take(request.limit)
        return SearchMandateResponse(mandates = mandates.map { world.summary(it) })
    }

    @PostMapping
    fun create(@RequestBody request: CreateMandateRequest): CreateMandateResponse {
        val maskedEmail = mask(request.email)
        confirmationMailet.send(request, ConfirmationToken.issue(request, maskedEmail))
        return CreateMandateResponse(
            mandateId = CREATED_MANDATE_ID,
            confirmationRequired = true,
            confirmationTtlHours = CONFIRMATION_TTL_HOURS,
            maskedEmail = maskedEmail,
        )
    }

    @GetMapping("/stats")
    fun stats(@ModelAttribute request: SearchMandateStatsRequest): SearchMandateStatsResponse =
        SearchMandateStatsResponse(
            stats = request.mandateIds.distinct()
                .filter { id -> world.mandates.any { it.id == id && access.isReadable(it) } }
                .map { stats(it) },
        )

    @GetMapping("/{id}")
    fun get(@PathVariable id: Long): GetMandateResponse = GetMandateResponse(access.readMandate(id))

    @GetMapping("/{id}/ownership")
    fun ownership(@PathVariable id: Long): GetOwnershipVerificationResponse {
        val mandate = listing(access.ownMandate(id))
        return GetOwnershipVerificationResponse(
            world.ownership(mandate.id) ?: OwnershipVerification(status = OwnershipVerificationStatus.PENDING),
        )
    }

    @GetMapping("/{id}/co-brokerage")
    fun coBrokerage(@PathVariable id: Long): GetMandateCoBrokerageResponse {
        val mandate = listing(access.ownMandate(id))
        return GetMandateCoBrokerageResponse(world.coBrokerage(mandate.id) ?: CoBrokerage())
    }

    @PostMapping("/{id}/visit-fee")
    fun updateVisitFee(@PathVariable id: Long, @RequestBody request: UpdateMandateVisitFeeRequest) {
        access.ownMandate(id)
    }

    @PostMapping("/{id}/request-approval")
    fun requestApproval(@PathVariable id: Long, @RequestBody(required = false) request: RequestMandateApprovalRequest?) {
        request?.commissionRate?.let { checkCommissionRate(BigDecimal.valueOf(it)) }
        request?.durationMonths?.let {
            if (it !in DURATION_MONTHS) throw BadRequestException(ErrorCode.HTTP_INVALID_PARAMETER)
        }
        val mandate = access.ownMandate(id)
        if (mandate.status !in SENDABLE) throw ConflictException(ErrorCode.MANDATE_CANNOT_BE_APPROVED)
    }

    @GetMapping("/{id}/documents")
    fun documents(@PathVariable id: Long): SearchMandateDocumentResponse {
        access.ownMandate(id)
        return SearchMandateDocumentResponse()
    }

    private fun checkCommissionRate(rate: BigDecimal) {
        if (rate !in COMMISSION_RATES || rate.scale() > COMMISSION_MAX_SCALE) {
            throw BadRequestException(ErrorCode.HTTP_INVALID_PARAMETER)
        }
    }

    private fun stats(mandateId: Long): MandateStats {
        val matches = listings.matches.filter { it.mandateId == mandateId }
        val now = clock.instant()
        return MandateStats(
            mandateId = mandateId,
            properties = matches.count { it.status in MATCHED_STATUSES },
            interested = matches.count { it.status == MatchStatus.ACCEPTED },
            upcomingVisits = visitsAndOffers.visits.count { it.mandateId == mandateId && visitsAndOffers.isUpcoming(it, now) },
            offers = visitsAndOffers.offers.count { it.mandateId == mandateId },
        )
    }

    /**
     * The server's `EmailAddress.mask`, copied: the normalized address's first characters, at most two and half the
     * local part's so that a short one is never shown whole, then [MASK] and the domain.
     */
    private fun mask(email: String): String {
        val normalized = email.trim().lowercase()
        val at = normalized.lastIndexOf('@')
        if (at < 0) return MASK
        val local = normalized.substring(0, at)
        return local.take((local.length / 2).coerceAtMost(2)) + MASK + normalized.substring(at)
    }

    private fun listing(mandate: Mandate): Mandate {
        if (mandate.mandateType != MandateType.LISTING) throw BadRequestException(ErrorCode.MANDATE_NOT_LISTING)
        return mandate
    }

    private fun ended(mandate: Mandate, request: SearchMandateRequest): Boolean {
        val from = request.closedFrom ?: return true
        if (mandate.status !in ENDED) return true
        return mandate.closedAt?.toInstant()?.let { !it.isBefore(from) } ?: false
    }
}
