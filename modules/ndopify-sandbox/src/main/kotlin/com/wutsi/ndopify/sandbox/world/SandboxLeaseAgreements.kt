package com.wutsi.ndopify.sandbox.world

import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.ContractType
import com.wutsi.ndopify.contract.dto.LeaseAgreementSource
import com.wutsi.ndopify.contract.dto.LeaseParty
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.offer.dto.Offer
import org.springframework.stereotype.Component

/**
 * The Lease agreement fixtures of the busy agent's book: the accepted Offer [SandboxMandates.LEASE_EMPTY_MANDATE] has
 * no Lease agreement yet, [SandboxMandates.LEASE_DRAFT_MANDATE]'s accepted Offer has the draft
 * [SandboxMandates.LEASE_CONTRACT], the four [SandboxMandates.LEASE_SIGNING_MANDATES] hold the awaiting, one-signed,
 * signed and expired agreements ([SandboxMandates.LEASE_AWAITING_CONTRACT] to
 * [SandboxMandates.LEASE_EXPIRED_CONTRACT]), and [SandboxMandates.LEASE_CANCELLED_MANDATE] holds the cancelled one
 * ([SandboxMandates.LEASE_CANCELLED_CONTRACT]). Holds the source facts builder and the lookups by mandate and by
 * lease Contract; no write changes the world.
 */
@Component
class SandboxLeaseAgreements(
    private val mandates: SandboxMandates,
    private val listings: SandboxListings,
    private val personas: Personas,
) {
    companion object {
        const val LEASE_EMPTY_MANDATE = SandboxMandates.LEASE_EMPTY_MANDATE
        const val LEASE_DRAFT_MANDATE = SandboxMandates.LEASE_DRAFT_MANDATE
        const val LEASE_CONTRACT = SandboxMandates.LEASE_CONTRACT
        const val LEASE_AWAITING_CONTRACT = SandboxMandates.LEASE_AWAITING_CONTRACT
        const val LEASE_ONE_SIGNED_CONTRACT = SandboxMandates.LEASE_ONE_SIGNED_CONTRACT
        const val LEASE_SIGNED_CONTRACT = SandboxMandates.LEASE_SIGNED_CONTRACT
        const val LEASE_EXPIRED_CONTRACT = SandboxMandates.LEASE_EXPIRED_CONTRACT
        const val LEASE_CANCELLED_CONTRACT = SandboxMandates.LEASE_CANCELLED_CONTRACT
        val LEASE_CONTRACT_IDS = setOf(
            SandboxMandates.LEASE_CONTRACT,
            SandboxMandates.LEASE_AWAITING_CONTRACT,
            SandboxMandates.LEASE_ONE_SIGNED_CONTRACT,
            SandboxMandates.LEASE_SIGNED_CONTRACT,
            SandboxMandates.LEASE_EXPIRED_CONTRACT,
            SandboxMandates.LEASE_CANCELLED_CONTRACT,
        )

        /** The static contract files served under `/sandbox/contracts/` (new lease texts and the signed copy). */
        val CONTENT_FILES = SandboxMandates.LEASE_CONTENT_FILES

        /** The statuses of an active Lease agreement: a draft, awaiting signature or signed one. */
        val ACTIVE_STATUSES = setOf(ContractStatus.DRAFT, ContractStatus.PENDING_SIGNATURE, ContractStatus.SIGNED)
    }

    /** The Lease agreement Contracts of the world. */
    fun leaseContracts(): List<Contract> = mandates.contracts.filter { it.type == ContractType.LEASE_AGREEMENT && it.id in LEASE_CONTRACT_IDS }

    /** The Lease agreement Contract [id], or null when the world holds no lease row for it. */
    fun contract(id: String): Contract? =
        mandates.contracts.firstOrNull { it.id == id && it.type == ContractType.LEASE_AGREEMENT && it.id in LEASE_CONTRACT_IDS }

    /** The Lease agreement Contract of [offerId] (newest first), or null when the accepted Offer has none. */
    fun contractForOffer(offerId: Long): Contract? =
        leaseContracts().filter { it.offerId == offerId }.maxByOrNull { it.createdAt.time }

    /** True when [offerId] has an active Lease agreement (draft, awaiting signature or signed). */
    fun hasActiveLeaseAgreementForOffer(offerId: Long): Boolean =
        leaseContracts().any { it.offerId == offerId && it.status in ACTIVE_STATUSES }

    /** The read-only source facts a Lease agreement's form and page show, from the mandate and its accepted Offer. */
    fun source(mandate: Mandate, offer: Offer): LeaseAgreementSource {
        val owner = mandates.customers.single { it.id == mandate.customerId }
        val searchMandate = mandates.mandates.single { it.id == offer.mandateId }
        val renter = mandates.customers.single { it.id == searchMandate.customerId }
        val agent = personas.all().firstOrNull { it.agent?.id == mandate.agentId }?.agent
            ?: listings.otherAgent.takeIf { it.id == mandate.agentId }
        return LeaseAgreementSource(
            mandateId = mandate.id,
            offerId = offer.id,
            offerNumber = offer.number,
            owner = LeaseParty(
                name = "${owner.party.firstName} ${owner.party.lastName}",
                email = owner.party.email,
                phoneNumber = owner.whatsappNumber,
            ),
            renter = LeaseParty(
                name = "${renter.party.firstName} ${renter.party.lastName}",
                email = renter.party.email,
                phoneNumber = renter.whatsappNumber,
            ),
            agent = LeaseParty(
                name = agent?.let { "${it.party.firstName} ${it.party.lastName}" } ?: "",
                email = agent?.party?.email ?: "",
                phoneNumber = agent?.whatsappNumber,
            ),
            rent = offer.price,
            advanceRent = offer.advanceRent,
            securityDeposit = offer.securityDeposit,
            leaseTerm = offer.leaseTerm,
        )
    }
}
