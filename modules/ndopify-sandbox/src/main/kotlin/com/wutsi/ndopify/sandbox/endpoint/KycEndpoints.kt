package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.party.dto.CreateKycCaseRequest
import com.wutsi.ndopify.party.dto.CreateKycCaseResponse
import com.wutsi.ndopify.party.dto.GetKycCaseResponse
import com.wutsi.ndopify.party.dto.KycCase
import com.wutsi.ndopify.party.dto.KycCaseSummary
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.party.dto.SearchKycCaseResponse
import com.wutsi.ndopify.sandbox.world.Persona
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/**
 * The identity-check routes of Partner Central's `/kyc` page, for the signed-in persona's party only.
 *
 * Starting a new case answers the id `kyc-<partyId>-new` and stores nothing: the search still returns the persona's
 * current case. That id reads as an empty case awaiting its documents, so the upload page opens; an upload and a
 * submit are accepted and dropped. Presign and attach are not served: their `501` makes the page post the file.
 */
@RestController
@RequestMapping("/v1/kyc/cases")
class KycEndpoints(private val current: CurrentPersona) {
    @GetMapping
    fun search(@RequestParam partyId: Long, @RequestParam(required = false) limit: Int?): SearchKycCaseResponse {
        val agentPartyId = current.agent().party.id
        val cases = listOfNotNull(current.get().kycCase)
            .filter { agentPartyId == partyId && it.partyId == partyId }
            .map { it.toSummary() }
            .take(limit ?: Int.MAX_VALUE)
        return SearchKycCaseResponse(cases = cases)
    }

    @GetMapping("/{id}")
    fun get(@PathVariable id: String): GetKycCaseResponse = GetKycCaseResponse(case = case(current.get(), id))

    @PostMapping
    fun create(@RequestBody request: CreateKycCaseRequest): CreateKycCaseResponse {
        val party = current.agent().party
        if (party.id != request.partyId) {
            throw NotFoundException(ErrorCode.PARTY_NOT_FOUND)
        }
        return CreateKycCaseResponse(caseId = newCaseId(party.id))
    }

    @PostMapping("/{id}/images/upload")
    fun upload(@PathVariable id: String) {
        case(current.get(), id)
    }

    @PostMapping("/{id}/submit")
    fun submit(@PathVariable id: String) {
        case(current.get(), id)
    }

    private fun case(persona: Persona, id: String): KycCase {
        val partyId = current.agent().party.id
        return when (id) {
            persona.kycCase?.id -> persona.kycCase
            newCaseId(partyId) -> KycCase(
                id = id,
                partyId = partyId,
                identificationType = persona.kycCase?.identificationType ?: KycCase().identificationType,
                status = KycStatus.PENDING_VERIFICATION,
            )
            else -> throw NotFoundException(ErrorCode.KYC_CASE_NOT_FOUND)
        }
    }

    private fun newCaseId(partyId: Long) = "kyc-$partyId-new"

    private fun KycCase.toSummary() = KycCaseSummary(
        id = id,
        partyId = partyId,
        score = score,
        status = status,
        errorCode = errorCode,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
}
