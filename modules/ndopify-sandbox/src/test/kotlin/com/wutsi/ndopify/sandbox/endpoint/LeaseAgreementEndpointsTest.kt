package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.contract.dto.ContractPartyRole
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.ContractType
import com.wutsi.ndopify.contract.dto.CreateLeaseAgreementRequest
import com.wutsi.ndopify.contract.dto.CreateLeaseAgreementResponse
import com.wutsi.ndopify.contract.dto.GetContractResponse
import com.wutsi.ndopify.contract.dto.GetLeaseAgreementResponse
import com.wutsi.ndopify.contract.dto.LeaseChargeBearer
import com.wutsi.ndopify.contract.dto.ProofOfIdentityType
import com.wutsi.ndopify.contract.dto.SignContractRequest
import com.wutsi.ndopify.contract.dto.UpdateLeaseAgreementRequest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.sandbox.SandboxTest
import com.wutsi.ndopify.sandbox.world.Personas
import com.wutsi.ndopify.sandbox.world.SandboxLeaseAgreements
import com.wutsi.ndopify.sandbox.world.SandboxMandates
import com.wutsi.ndopify.sandbox.world.SandboxVisitsAndOffers
import com.wutsi.ndopify.sandbox.world.SandboxWorld
import org.springframework.beans.factory.annotation.Autowired
import java.security.MessageDigest
import java.time.ZoneId
import java.util.HexFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The Lease agreement routes of the sandbox: the busy agent's two rental listing mandates Under offer (3013 empty,
 * 3014 with the draft `ctr-lease-3014`), the source facts, the draft update and creation answering the fixture draft,
 * and the server's refusals for another persona and an ineligible mandate.
 */
class LeaseAgreementEndpointsTest : SandboxTest() {
    @Autowired
    private lateinit var sandboxWorld: SandboxWorld

    private val year: Int
        get() = sandboxWorld.startedAt.atZone(ZoneId.of("Africa/Douala")).year

    @Test
    fun `AC8 - the empty Lease agreement's mandate read returns the source facts and no Contract`() {
        val token = signIn(Personas.BUSY_AGENT)

        val response = get(
            "/v1/mandates/${SandboxMandates.LEASE_EMPTY_MANDATE}/lease-agreement",
            token,
            GetLeaseAgreementResponse::class.java,
        )

        assertEquals(200, response.statusCode.value())
        assertNull(response.body!!.contract)
        val source = response.body!!.source
        assertEquals(SandboxMandates.LEASE_EMPTY_MANDATE, source.mandateId)
        assertEquals(SandboxVisitsAndOffers.LEASE_EMPTY_OFFER, source.offerId)
        assertEquals("OFF-$year-000003", source.offerNumber)
        assertEquals("Nadine Bailleur (démo)", source.owner.name)
        assertEquals("nadine.bailleur@demo.invalid", source.owner.email)
        assertEquals("+237699000007", source.owner.phoneNumber)
        assertEquals("Marc Locataire (démo)", source.renter.name)
        assertEquals("marc.locataire@demo.invalid", source.renter.email)
        assertEquals("+237699000006", source.renter.phoneNumber)
        assertEquals("Brigitte Occupée (démo)", source.agent.name)
        assertEquals("brigitte.occupee@demo.invalid", source.agent.email)
        assertEquals("+237699000003", source.agent.phoneNumber)
        assertEquals(SandboxMandates.LEASE_RENT, source.rent.amount)
        assertEquals("XAF", source.rent.currency)
        assertEquals(PeriodicityType.MONTHLY, source.rent.periodicity)
        assertEquals(2, source.advanceRent)
        assertEquals(3, source.securityDeposit)
        assertEquals(12, source.leaseTerm)
    }

    @Test
    fun `AC8 - the draft Lease agreement's mandate read returns the draft Contract and its source`() {
        val token = signIn(Personas.BUSY_AGENT)

        val response = get(
            "/v1/mandates/${SandboxMandates.LEASE_DRAFT_MANDATE}/lease-agreement",
            token,
            GetLeaseAgreementResponse::class.java,
        )

        assertEquals(200, response.statusCode.value())
        val contract = response.body!!.contract!!
        assertEquals("ctr-lease-3014", contract.id)
        assertEquals("BAIL-$year-000001", contract.number)
        assertEquals(ContractType.LEASE_AGREEMENT, contract.type)
        assertEquals(ContractStatus.DRAFT, contract.status)
        assertEquals(12, contract.durationMonths)
        assertFalse(contract.autoRenewal)
        assertEquals(SandboxMandates.LEASE_DRAFT_MANDATE, contract.mandateId)
        assertEquals(SandboxVisitsAndOffers.LEASE_DRAFT_OFFER, contract.offerId)
        assertEquals(0L, contract.version)

        val parties = contract.parties.associateBy { it.role }
        assertEquals(setOf(ContractPartyRole.OWNER, ContractPartyRole.RENTER, ContractPartyRole.AGENT), parties.keys)
        assertEquals(2004L, parties.getValue(ContractPartyRole.OWNER).partyId)
        assertTrue(parties.getValue(ContractPartyRole.OWNER).signatureRequired)
        assertFalse(parties.getValue(ContractPartyRole.OWNER).signed)
        assertEquals(2003L, parties.getValue(ContractPartyRole.RENTER).partyId)
        assertTrue(parties.getValue(ContractPartyRole.RENTER).signatureRequired)
        assertEquals(1003L, parties.getValue(ContractPartyRole.AGENT).partyId)
        assertFalse(parties.getValue(ContractPartyRole.AGENT).signatureRequired)

        val lease = contract.leaseAgreement!!
        assertEquals(
            sandboxWorld.startedAt.atZone(ZoneId.of("Africa/Douala")).toLocalDate().plusDays(SandboxMandates.LEASE_START_DAYS),
            lease.leaseStartDate,
        )
        assertEquals(ProofOfIdentityType.NATIONAL_ID, lease.ownerIdType)
        assertEquals("FICTIF-000001", lease.ownerIdNumber)
        assertEquals(ProofOfIdentityType.PASSPORT, lease.renterIdType)
        assertEquals("FICTIF-000002", lease.renterIdNumber)
        assertEquals("Habitation principale", lease.permittedUse)
        assertEquals("Aucun commerce ni activité professionnelle dans le bien.", lease.restrictions)
        assertEquals(LeaseChargeBearer.RENTER, lease.taxesBearer)
        assertEquals(LeaseChargeBearer.RENTER, lease.upkeepBearer)
        assertEquals(LeaseChargeBearer.OWNER, lease.structureBearer)
        assertEquals(LeaseChargeBearer.RENTER, lease.alterationsBearer)
        assertEquals(LeaseChargeBearer.RENTER, lease.utilitiesBearer)
        assertNotNull(lease.specialConditions)

        val source = response.body!!.source
        assertEquals(SandboxMandates.LEASE_DRAFT_MANDATE, source.mandateId)
        assertEquals(SandboxVisitsAndOffers.LEASE_DRAFT_OFFER, source.offerId)
        assertEquals("OFF-$year-000004", source.offerNumber)
        assertEquals("Marc Locataire (démo)", source.renter.name)
    }

    @Test
    fun `AC8 - the Lease agreement by id returns the draft Contract and its source`() {
        val token = signIn(Personas.BUSY_AGENT)

        val response = get(
            "/v1/lease-agreements/${SandboxLeaseAgreements.LEASE_CONTRACT}",
            token,
            GetLeaseAgreementResponse::class.java,
        )

        assertEquals(200, response.statusCode.value())
        assertEquals("ctr-lease-3014", response.body!!.contract!!.id)
        assertEquals(SandboxMandates.LEASE_DRAFT_MANDATE, response.body!!.source.mandateId)
        assertEquals("OFF-$year-000004", response.body!!.source.offerNumber)
    }

    @Test
    fun `AC8 - unknown and non-lease contract ids are not found`() {
        val token = signIn(Personas.BUSY_AGENT)

        listOf("ctr-unknown", "ctr-3013", "ctr-3014").forEach { id ->
            val response = get("/v1/lease-agreements/$id", token, ErrorResponse::class.java)
            assertEquals(404, response.statusCode.value(), id)
            assertEquals(ErrorCode.LEASE_AGREEMENT_NOT_FOUND, response.body!!.error.code, id)
        }
    }

    @Test
    fun `AC8 - another persona and the Renter are denied`() {
        listOf(Personas.NEW_AGENT, Personas.CONTRACT_PARTY).forEach { persona ->
            val token = signIn(persona)
            val mandateRead = get(
                "/v1/mandates/${SandboxMandates.LEASE_DRAFT_MANDATE}/lease-agreement",
                token,
                ErrorResponse::class.java,
            )
            assertEquals(403, mandateRead.statusCode.value(), persona)
            assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, mandateRead.body!!.error.code, persona)

            val leaseRead = get("/v1/lease-agreements/ctr-lease-3014", token, ErrorResponse::class.java)
            assertEquals(403, leaseRead.statusCode.value(), persona)
            assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, leaseRead.body!!.error.code, persona)

            val create = post(
                "/v1/mandates/${SandboxMandates.LEASE_EMPTY_MANDATE}/lease-agreement",
                token,
                CreateLeaseAgreementRequest(),
                ErrorResponse::class.java,
            )
            assertEquals(403, create.statusCode.value(), persona)
            assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, create.body!!.error.code, persona)

            val update = post(
                "/v1/lease-agreements/ctr-lease-3014",
                token,
                UpdateLeaseAgreementRequest(version = 0),
                ErrorResponse::class.java,
            )
            assertEquals(403, update.statusCode.value(), persona)
            assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, update.body!!.error.code, persona)
        }
    }

    @Test
    fun `AC8 - ineligible mandates answer the server's codes`() {
        val token = signIn(Personas.BUSY_AGENT)

        val sale = get("/v1/mandates/3002/lease-agreement", token, ErrorResponse::class.java)
        assertEquals(409, sale.statusCode.value())
        assertEquals(ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED, sale.body!!.error.code)

        val search = get("/v1/mandates/3003/lease-agreement", token, ErrorResponse::class.java)
        assertEquals(400, search.statusCode.value())
        assertEquals(ErrorCode.MANDATE_NOT_LISTING, search.body!!.error.code)

        val approved = get("/v1/mandates/3004/lease-agreement", token, ErrorResponse::class.java)
        assertEquals(409, approved.statusCode.value())
        assertEquals(ErrorCode.MANDATE_NOT_UNDER_OFFER, approved.body!!.error.code)

        val otherAgent = get("/v1/mandates/3101/lease-agreement", token, ErrorResponse::class.java)
        assertEquals(403, otherAgent.statusCode.value())
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, otherAgent.body!!.error.code)

        val unknown = get("/v1/mandates/9999/lease-agreement", token, ErrorResponse::class.java)
        assertEquals(404, unknown.statusCode.value())
        assertEquals(ErrorCode.MANDATE_NOT_FOUND, unknown.body!!.error.code)

        assertEquals(401, get("/v1/mandates/3013/lease-agreement", null, String::class.java).statusCode.value())
    }

    @Test
    fun `AC8 - the create answers the fixture draft and changes nothing, and a second create on the draft is refused`() {
        val token = signIn(Personas.BUSY_AGENT)

        val created = post(
            "/v1/mandates/${SandboxMandates.LEASE_EMPTY_MANDATE}/lease-agreement",
            token,
            CreateLeaseAgreementRequest(),
            CreateLeaseAgreementResponse::class.java,
        )
        assertEquals(200, created.statusCode.value())
        assertEquals(SandboxLeaseAgreements.LEASE_CONTRACT, created.body!!.leaseAgreementId)

        val after = get(
            "/v1/mandates/${SandboxMandates.LEASE_EMPTY_MANDATE}/lease-agreement",
            token,
            GetLeaseAgreementResponse::class.java,
        )
        assertNull(after.body!!.contract)

        val second = post(
            "/v1/mandates/${SandboxMandates.LEASE_DRAFT_MANDATE}/lease-agreement",
            token,
            CreateLeaseAgreementRequest(),
            ErrorResponse::class.java,
        )
        assertEquals(409, second.statusCode.value())
        assertEquals(ErrorCode.LEASE_AGREEMENT_ALREADY_EXISTS, second.body!!.error.code)
    }

    @Test
    fun `AC8 - the draft update answers success and changes nothing`() {
        val token = signIn(Personas.BUSY_AGENT)
        val before = get("/v1/lease-agreements/ctr-lease-3014", token, GetLeaseAgreementResponse::class.java).body

        val response = post(
            "/v1/lease-agreements/ctr-lease-3014",
            token,
            UpdateLeaseAgreementRequest(restrictions = "Autre restriction (démo)", autoRenewal = true, version = 0),
            String::class.java,
        )

        assertEquals(200, response.statusCode.value())
        val after = get("/v1/lease-agreements/ctr-lease-3014", token, GetLeaseAgreementResponse::class.java).body
        assertEquals(before, after)

        val stale = post(
            "/v1/lease-agreements/ctr-lease-3014",
            token,
            UpdateLeaseAgreementRequest(version = 5),
            ErrorResponse::class.java,
        )
        assertEquals(409, stale.statusCode.value())
        assertEquals(ErrorCode.CONTRACT_VERSION_CONFLICT, stale.body!!.error.code)
    }

    @Test
    fun `AC8 - the busy agent reads the draft Lease Contract through the Contract read`() {
        val token = signIn(Personas.BUSY_AGENT)

        val contract = get("/v1/contracts/ctr-lease-3014", token, GetContractResponse::class.java).body!!.contract

        assertEquals(ContractType.LEASE_AGREEMENT, contract.type)
        assertEquals(ContractStatus.DRAFT, contract.status)
        assertEquals(SandboxMandates.LEASE_DRAFT_MANDATE, contract.mandateId)
        assertEquals(SandboxVisitsAndOffers.LEASE_DRAFT_OFFER, contract.offerId)
        assertEquals("FICTIF-000001", contract.leaseAgreement!!.ownerIdNumber)
        assertEquals("FICTIF-000002", contract.leaseAgreement!!.renterIdNumber)

        val denied = get("/v1/contracts/ctr-lease-3014", signIn(Personas.NEW_AGENT), ErrorResponse::class.java)
        assertEquals(403, denied.statusCode.value())
        assertEquals(ErrorCode.CONTRACT_ACCESS_DENIED, denied.body!!.error.code)
    }

    @Test
    fun `AC9 - the four lease states read with their statuses, numbers, parties and stored text URL`() {
        val token = signIn(Personas.BUSY_AGENT)

        listOf(
            Triple(SandboxMandates.LEASE_AWAITING_MANDATE, SandboxLeaseAgreements.LEASE_AWAITING_CONTRACT, ContractStatus.PENDING_SIGNATURE),
            Triple(SandboxMandates.LEASE_ONE_SIGNED_MANDATE, SandboxLeaseAgreements.LEASE_ONE_SIGNED_CONTRACT, ContractStatus.PENDING_SIGNATURE),
            Triple(SandboxMandates.LEASE_SIGNED_MANDATE, SandboxLeaseAgreements.LEASE_SIGNED_CONTRACT, ContractStatus.SIGNED),
            Triple(SandboxMandates.LEASE_EXPIRED_MANDATE, SandboxLeaseAgreements.LEASE_EXPIRED_CONTRACT, ContractStatus.EXPIRED),
        ).forEachIndexed { index, (mandateId, leaseId, status) ->
            val mandateRead = get("/v1/mandates/$mandateId/lease-agreement", token, GetLeaseAgreementResponse::class.java)
            assertEquals(200, mandateRead.statusCode.value(), leaseId)
            val contract = mandateRead.body!!.contract!!
            assertEquals(leaseId, contract.id)
            assertEquals("BAIL-$year-00000${index + 2}", contract.number)
            assertEquals(ContractType.LEASE_AGREEMENT, contract.type)
            assertEquals(status, contract.status)
            assertEquals(mandateId, contract.mandateId)
            assertEquals(9005L + index, contract.offerId)
            assertEquals(12, contract.durationMonths)
            assertEquals("http://127.0.0.1:8090/sandbox/contracts/ctr-lease-${3017 + index}.html", contract.contentUrl)
            assertEquals(SandboxMandates.LEASE_RENT, mandateRead.body!!.source.rent.amount)
            assertEquals("OFF-$year-00000${index + 5}", mandateRead.body!!.source.offerNumber)
            assertEquals("Nadine Bailleur (démo)", mandateRead.body!!.source.owner.name)
            assertEquals("Marc Locataire (démo)", mandateRead.body!!.source.renter.name)

            val parties = contract.parties.associateBy { it.role }
            assertEquals(setOf(ContractPartyRole.OWNER, ContractPartyRole.RENTER, ContractPartyRole.AGENT), parties.keys)
            assertTrue(parties.getValue(ContractPartyRole.OWNER).signatureRequired)
            assertTrue(parties.getValue(ContractPartyRole.RENTER).signatureRequired)
            assertFalse(parties.getValue(ContractPartyRole.AGENT).signatureRequired)
            assertEquals(1003L, parties.getValue(ContractPartyRole.AGENT).partyId)

            val byId = get("/v1/lease-agreements/$leaseId", token, GetLeaseAgreementResponse::class.java)
            assertEquals(200, byId.statusCode.value(), leaseId)
            assertEquals(contract, byId.body!!.contract)
            assertEquals(ProofOfIdentityType.NATIONAL_ID, contract.leaseAgreement!!.ownerIdType)
            assertEquals(ProofOfIdentityType.PASSPORT, contract.leaseAgreement!!.renterIdType)
            assertTrue(contract.leaseAgreement!!.ownerIdNumber!!.startsWith("FICTIF-"))
            assertTrue(contract.leaseAgreement!!.renterIdNumber!!.startsWith("FICTIF-"))
        }

        val oneSigned = get(
            "/v1/lease-agreements/${SandboxLeaseAgreements.LEASE_ONE_SIGNED_CONTRACT}",
            token,
            GetLeaseAgreementResponse::class.java,
        ).body!!.contract!!
        assertTrue(oneSigned.autoRenewal)
        assertTrue(oneSigned.parties.single { it.role == ContractPartyRole.OWNER }.signed)
        assertFalse(oneSigned.parties.single { it.role == ContractPartyRole.RENTER }.signed)

        val signed = get(
            "/v1/lease-agreements/${SandboxLeaseAgreements.LEASE_SIGNED_CONTRACT}",
            token,
            GetLeaseAgreementResponse::class.java,
        ).body!!.contract!!
        assertTrue(signed.autoRenewal)
        assertNotNull(signed.signedAt)
        assertNotNull(signed.validFrom)
        assertNotNull(signed.validUntil)
        assertTrue(signed.validUntil!!.toInstant().isAfter(sandboxWorld.startedAt))
        assertEquals(
            "http://127.0.0.1:8090/sandbox/contracts/ctr-lease-3019-signed.pdf",
            signed.signedContentUrl,
        )
        assertTrue(signed.parties.filter { it.signatureRequired }.all { it.signed })

        val expired = get(
            "/v1/lease-agreements/${SandboxLeaseAgreements.LEASE_EXPIRED_CONTRACT}",
            token,
            GetLeaseAgreementResponse::class.java,
        ).body!!.contract!!
        assertFalse(expired.autoRenewal)
        assertTrue(expired.signatureDeadline!!.toInstant().isBefore(sandboxWorld.startedAt))
        assertTrue(expired.parties.none { it.signed })
    }

    @Test
    fun `AC9 - send and edit answer success on the awaiting lease and change nothing`() {
        val token = signIn(Personas.BUSY_AGENT)
        val before = get(
            "/v1/lease-agreements/ctr-lease-3017",
            token,
            GetLeaseAgreementResponse::class.java,
        ).body

        val sent = post("/v1/lease-agreements/ctr-lease-3017/send", token, null, String::class.java)
        assertEquals(200, sent.statusCode.value())
        val edited = post(
            "/v1/lease-agreements/ctr-lease-3017",
            token,
            UpdateLeaseAgreementRequest(restrictions = "Autre restriction (démo)", version = 0),
            String::class.java,
        )
        assertEquals(200, edited.statusCode.value())
        val after = get(
            "/v1/lease-agreements/ctr-lease-3017",
            token,
            GetLeaseAgreementResponse::class.java,
        ).body
        assertEquals(before, after)
    }

    @Test
    fun `AC9 - send and edit refuse the one-signed, signed and expired leases`() {
        val token = signIn(Personas.BUSY_AGENT)

        listOf(
            "ctr-lease-3018" to ErrorCode.LEASE_AGREEMENT_NOT_EDITABLE,
            "ctr-lease-3019" to ErrorCode.CONTRACT_ALREADY_SIGNED,
            "ctr-lease-3020" to ErrorCode.CONTRACT_EXPIRED,
        ).forEach { (leaseId, code) ->
            val send = post("/v1/lease-agreements/$leaseId/send", token, null, ErrorResponse::class.java)
            assertEquals(409, send.statusCode.value(), leaseId)
            assertEquals(code, send.body!!.error.code, leaseId)

            val edit = post(
                "/v1/lease-agreements/$leaseId",
                token,
                UpdateLeaseAgreementRequest(version = 0),
                ErrorResponse::class.java,
            )
            assertEquals(409, edit.statusCode.value(), leaseId)
            assertEquals(code, edit.body!!.error.code, leaseId)
        }
    }

    @Test
    fun `AC7 - the cancelled Lease agreement reads with its fixture and the contract party reads it`() {
        val token = signIn(Personas.BUSY_AGENT)
        val mandateId = SandboxMandates.LEASE_CANCELLED_MANDATE
        val leaseId = SandboxLeaseAgreements.LEASE_CANCELLED_CONTRACT

        val mandateRead = get(
            "/v1/mandates/$mandateId/lease-agreement",
            token,
            GetLeaseAgreementResponse::class.java,
        )
        assertEquals(200, mandateRead.statusCode.value())
        val contract = mandateRead.body!!.contract!!
        assertEquals(leaseId, contract.id)
        assertEquals("BAIL-$year-000006", contract.number)
        assertEquals(ContractType.LEASE_AGREEMENT, contract.type)
        assertEquals(ContractStatus.CANCELLED, contract.status)
        assertEquals(mandateId, contract.mandateId)
        assertEquals(SandboxVisitsAndOffers.LEASE_CANCELLED_OFFER, contract.offerId)
        assertEquals(12, contract.durationMonths)
        assertFalse(contract.autoRenewal)
        assertNull(contract.contentUrl)
        val parties = contract.parties.associateBy { it.role }
        assertEquals(setOf(ContractPartyRole.OWNER, ContractPartyRole.RENTER, ContractPartyRole.AGENT), parties.keys)
        assertTrue(parties.getValue(ContractPartyRole.OWNER).signatureRequired)
        assertTrue(parties.getValue(ContractPartyRole.RENTER).signatureRequired)
        assertFalse(parties.getValue(ContractPartyRole.AGENT).signatureRequired)
        assertEquals("ctr-lease-3025-owner", parties.getValue(ContractPartyRole.OWNER).id)
        assertEquals("ctr-lease-3025-renter", parties.getValue(ContractPartyRole.RENTER).id)
        assertEquals("ctr-lease-3025-agent", parties.getValue(ContractPartyRole.AGENT).id)
        assertEquals(2004L, parties.getValue(ContractPartyRole.OWNER).partyId)
        assertEquals(2003L, parties.getValue(ContractPartyRole.RENTER).partyId)
        assertEquals(1003L, parties.getValue(ContractPartyRole.AGENT).partyId)
        assertTrue(contract.parties.none { it.signed })
        val lease = contract.leaseAgreement!!
        assertEquals(ProofOfIdentityType.NATIONAL_ID, lease.ownerIdType)
        assertEquals("FICTIF-000201", lease.ownerIdNumber)
        assertEquals(ProofOfIdentityType.PASSPORT, lease.renterIdType)
        assertEquals("FICTIF-000202", lease.renterIdNumber)
        assertEquals("Habitation principale", lease.permittedUse)
        assertEquals(LeaseChargeBearer.RENTER, lease.taxesBearer)
        assertNotNull(lease.specialConditions)
        val source = mandateRead.body!!.source
        assertEquals(mandateId, source.mandateId)
        assertEquals(SandboxVisitsAndOffers.LEASE_CANCELLED_OFFER, source.offerId)
        assertEquals("OFF-$year-000009", source.offerNumber)
        assertEquals("Nadine Bailleur (démo)", source.owner.name)
        assertEquals("Marc Locataire (démo)", source.renter.name)

        val byId = get("/v1/lease-agreements/$leaseId", token, GetLeaseAgreementResponse::class.java)
        assertEquals(200, byId.statusCode.value())
        assertEquals(contract, byId.body!!.contract)

        listOf(Personas.CONTRACT_PARTY, Personas.NEW_AGENT).forEach { persona ->
            val denied = get("/v1/mandates/$mandateId/lease-agreement", signIn(persona), ErrorResponse::class.java)
            assertEquals(403, denied.statusCode.value(), persona)
            assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, denied.body!!.error.code, persona)
            val deniedById = get("/v1/lease-agreements/$leaseId", signIn(persona), ErrorResponse::class.java)
            assertEquals(403, deniedById.statusCode.value(), persona)
            assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, deniedById.body!!.error.code, persona)
        }
    }

    @Test
    fun `AC7 - cancel answers the server's checks and changes nothing`() {
        val token = signIn(Personas.BUSY_AGENT)

        listOf("ctr-lease-3014", "ctr-lease-3017", "ctr-lease-3018").forEach { leaseId ->
            val before = get("/v1/lease-agreements/$leaseId", token, GetLeaseAgreementResponse::class.java).body
            val response = post("/v1/lease-agreements/$leaseId/cancel", token, null, String::class.java)
            assertEquals(200, response.statusCode.value(), leaseId)
            val after = get("/v1/lease-agreements/$leaseId", token, GetLeaseAgreementResponse::class.java).body
            assertEquals(before, after, leaseId)
        }

        listOf(
            "ctr-lease-3019" to ErrorCode.CONTRACT_ALREADY_SIGNED,
            "ctr-lease-3020" to ErrorCode.CONTRACT_EXPIRED,
            "ctr-lease-3025" to ErrorCode.CONTRACT_CANCELLED,
        ).forEach { (leaseId, code) ->
            val response = post("/v1/lease-agreements/$leaseId/cancel", token, null, ErrorResponse::class.java)
            assertEquals(409, response.statusCode.value(), leaseId)
            assertEquals(code, response.body!!.error.code, leaseId)
        }

        val unknown = post("/v1/lease-agreements/ctr-unknown/cancel", token, null, ErrorResponse::class.java)
        assertEquals(404, unknown.statusCode.value())
        assertEquals(ErrorCode.LEASE_AGREEMENT_NOT_FOUND, unknown.body!!.error.code)

        listOf(Personas.CONTRACT_PARTY, Personas.NEW_AGENT).forEach { persona ->
            val denied = post(
                "/v1/lease-agreements/ctr-lease-3014/cancel",
                signIn(persona),
                null,
                ErrorResponse::class.java,
            )
            assertEquals(403, denied.statusCode.value(), persona)
            assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, denied.body!!.error.code, persona)
        }
        assertEquals(
            401,
            post("/v1/lease-agreements/ctr-lease-3014/cancel", null, null, String::class.java).statusCode.value(),
        )
    }

    @Test
    fun `AC9 - another persona is denied the lease routes`() {
        listOf(Personas.NEW_AGENT, Personas.CONTRACT_PARTY).forEach { persona ->
            val token = signIn(persona)

            assertEquals(
                403,
                post("/v1/lease-agreements/ctr-lease-3017/send", token, null, ErrorResponse::class.java).statusCode.value(),
                persona,
            )
            val edit = post(
                "/v1/lease-agreements/ctr-lease-3017",
                token,
                UpdateLeaseAgreementRequest(version = 0),
                ErrorResponse::class.java,
            )
            assertEquals(403, edit.statusCode.value(), persona)
            assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, edit.body!!.error.code, persona)
            val read = get(
                "/v1/lease-agreements/ctr-lease-3017",
                token,
                ErrorResponse::class.java,
            )
            assertEquals(403, read.statusCode.value(), persona)
            assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, read.body!!.error.code, persona)
        }
        assertEquals(
            404,
            post("/v1/lease-agreements/ctr-unknown/send", signIn(Personas.BUSY_AGENT), null, ErrorResponse::class.java)
                .statusCode.value(),
        )
    }

    @Test
    fun `AC9 - the contract party reads its lease and content and signs it without changing the world`() {
        val token = signIn(Personas.CONTRACT_PARTY)

        val content = rest.getForEntity("/sandbox/contracts/ctr-lease-3017.html", ByteArray::class.java)
        assertEquals(200, content.statusCode.value())
        assertTrue(content.headers.contentType!!.toString().startsWith("text/html"))
        val bytes = content.body!!
        assertTrue(String(bytes, Charsets.UTF_8).contains("Contrat de bail"))

        val contract = get(
            "/v1/contracts/ctr-lease-3017",
            token,
            GetContractResponse::class.java,
        ).body!!.contract
        assertEquals(ContractStatus.PENDING_SIGNATURE, contract.status)
        assertEquals("ctr-lease-3017-renter", contract.parties.single { it.role == ContractPartyRole.RENTER }.id)

        val hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))
        val signed = post(
            "/v1/contracts/ctr-lease-3017/sign",
            token,
            SignContractRequest("ctr-lease-3017-renter", "127.0.0.1", "test", hash),
            String::class.java,
        )
        assertEquals(200, signed.statusCode.value())
        val after = get(
            "/v1/contracts/ctr-lease-3017",
            token,
            GetContractResponse::class.java,
        ).body!!.contract
        assertEquals(ContractStatus.PENDING_SIGNATURE, after.status)
        assertTrue(after.parties.none { it.signed })
    }
}
