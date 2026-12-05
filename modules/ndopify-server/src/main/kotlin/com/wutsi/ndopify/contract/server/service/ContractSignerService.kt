package com.wutsi.ndopify.contract.server.service

import com.wutsi.ndopify.contract.server.domain.ContractPartyEntity
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.party.server.service.PartyService
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.security.server.service.MembershipService
import com.wutsi.ndopify.security.server.service.UserService
import org.springframework.stereotype.Service

/**
 * Gives the parties asked to sign a contract what they need to sign in to the e-signature portal: a membership of the
 * tenant, as their party, with `e-signature` access. Created here, when a signature is requested, rather than when an
 * agent or a customer is: only the people actually asked to sign get an account. Runs in the caller's transaction.
 */
@Service
class ContractSignerService(
    private val userService: UserService,
    private val membershipService: MembershipService,
    private val partyService: PartyService,
) {
    fun grantAccess(parties: List<ContractPartyEntity>) {
        parties
            .filter { party -> party.signatureRequired && !party.signed }
            .forEach { party -> grantAccess(party.partyId, party.legalEmail) }
    }

    /**
     * Gives the party a membership of the tenant with `e-signature` access, so that it can sign in to the portal by
     * code: its own membership (an agent), else the one of the user of [email] (created if needed). 409
     * [ErrorCode.CONTRACT_PARTY_MEMBERSHIP_CONFLICT] when that address is already a member's as another party: that
     * member could never sign as this one. Idempotent. Also used by an offer's send, for its buyer.
     */
    fun grantAccess(partyId: Long, email: String) {
        val membership = membershipService.findByPartyIdOrNull(partyId)
            ?: membershipService.findOrCreate(
                user = userService.findByEmailOrCreate(email),
                party = partyService.findById(partyId),
            )

        if (membership.party?.id != partyId) {
            throw ConflictException(
                error = Error(
                    code = ErrorCode.CONTRACT_PARTY_MEMBERSHIP_CONFLICT,
                    message = "The address is a member as another party", // Never the address itself (SEC-4)
                )
            )
        }
        membershipService.grantAccess(membership, ApplicationCode.E_SIGNATURE)
    }
}
