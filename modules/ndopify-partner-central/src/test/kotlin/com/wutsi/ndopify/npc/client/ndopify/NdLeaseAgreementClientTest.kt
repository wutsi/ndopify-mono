package com.wutsi.ndopify.npc.client.ndopify

import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.ContractType
import com.wutsi.ndopify.contract.dto.CreateLeaseAgreementRequest
import com.wutsi.ndopify.contract.dto.CreateLeaseAgreementResponse
import com.wutsi.ndopify.contract.dto.GetLeaseAgreementResponse
import com.wutsi.ndopify.contract.dto.LeaseAgreement
import com.wutsi.ndopify.contract.dto.LeaseAgreementSource
import com.wutsi.ndopify.contract.dto.LeaseChargeBearer
import com.wutsi.ndopify.contract.dto.LeaseParty
import com.wutsi.ndopify.contract.dto.ProofOfIdentityType
import com.wutsi.ndopify.contract.dto.UpdateLeaseAgreementRequest
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.content
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClient
import tools.jackson.databind.json.JsonMapper
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class NdLeaseAgreementClientTest {
    private lateinit var server: MockRestServiceServer
    private lateinit var client: NdLeaseAgreementClient

    @BeforeEach
    fun setUp() {
        val builder = RestClient.builder()
        server = MockRestServiceServer.bindTo(builder).build()
        client = NdLeaseAgreementClient("http://localhost:8080", builder)
    }

    private val source = LeaseAgreementSource(
        mandateId = 3014,
        offerId = 9004,
        offerNumber = "OFF-2026-008010",
        owner = LeaseParty("Emmanuel Tchoua", "emmanuel@demo.invalid", "+237677001122"),
        renter = LeaseParty("Ariane Tchouta", "ariane@demo.invalid", "+237655002233"),
        agent = LeaseParty("Serge Ngono", "serge@demo.invalid", "+237699887766"),
        rent = Money(295_000, "XAF", PeriodicityType.MONTHLY),
        advanceRent = 2,
        securityDeposit = 3,
        leaseTerm = 12,
    )

    private val contract = Contract(
        id = "ctr-lease-3014",
        number = "BAIL-2026-000001",
        type = ContractType.LEASE_AGREEMENT,
        status = ContractStatus.DRAFT,
        mandateId = 3014,
        offerId = 9004,
        durationMonths = 12,
        autoRenewal = false,
        version = 3,
        leaseAgreement = LeaseAgreement(
            leaseStartDate = LocalDate.of(2027, 1, 1),
            ownerIdType = ProofOfIdentityType.NATIONAL_ID,
            ownerIdNumber = "FICTIF-000001",
            renterIdType = ProofOfIdentityType.PASSPORT,
            renterIdNumber = "FICTIF-000002",
            permittedUse = "Habitation principale",
            restrictions = "Aucun commerce.",
            taxesBearer = LeaseChargeBearer.RENTER,
            upkeepBearer = LeaseChargeBearer.RENTER,
            structureBearer = LeaseChargeBearer.OWNER,
            alterationsBearer = LeaseChargeBearer.RENTER,
            utilitiesBearer = LeaseChargeBearer.RENTER,
            specialConditions = "Climatiseur à la charge du locataire.",
        ),
    )

    @Test
    fun `get for mandate reads the source and the draft when there is one`() {
        server.expect(requestTo("http://localhost:8080/v1/mandates/3014/lease-agreement"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    json(GetLeaseAgreementResponse(contract = contract, source = source)),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val response = client.getForMandate(3014)

        server.verify()
        assertEquals(3014L, response.source.mandateId)
        assertEquals("OFF-2026-008010", response.source.offerNumber)
        assertEquals(295_000L, response.source.rent.amount)
        assertEquals("ctr-lease-3014", response.contract?.id)
        assertEquals("BAIL-2026-000001", response.contract?.number)
        assertEquals(LocalDate.of(2027, 1, 1), response.contract?.leaseAgreement?.leaseStartDate)
        assertEquals(ProofOfIdentityType.NATIONAL_ID, response.contract?.leaseAgreement?.ownerIdType)
        assertEquals("FICTIF-000002", response.contract?.leaseAgreement?.renterIdNumber)
        assertEquals(3L, response.contract?.version)
    }

    @Test
    fun `get for mandate without a draft has no contract`() {
        server.expect(requestTo("http://localhost:8080/v1/mandates/3013/lease-agreement"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    json(GetLeaseAgreementResponse(contract = null, source = source.copy(mandateId = 3013))),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val response = client.getForMandate(3013)

        server.verify()
        assertNull(response.contract)
        assertEquals(3013L, response.source.mandateId)
    }

    @Test
    fun `get reads one lease agreement`() {
        server.expect(requestTo("http://localhost:8080/v1/lease-agreements/ctr-lease-3014"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    json(GetLeaseAgreementResponse(contract = contract, source = source)),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val response = client.get("ctr-lease-3014")

        server.verify()
        assertEquals("ctr-lease-3014", response.contract?.id)
        assertEquals("Emmanuel Tchoua", response.source.owner.name)
        assertEquals(12, response.source.leaseTerm)
    }

    @Test
    fun `create posts the entered fields and returns the new id`() {
        server.expect(requestTo("http://localhost:8080/v1/mandates/3013/lease-agreement"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(
                content().json(
                    """
                    {
                      "leaseStartDate": "2027-01-01",
                      "ownerIdType": "NATIONAL_ID",
                      "ownerIdNumber": "FICTIF-000001",
                      "renterIdType": "PASSPORT",
                      "renterIdNumber": "FICTIF-000002",
                      "permittedUse": "Habitation principale",
                      "restrictions": null,
                      "taxesBearer": "RENTER",
                      "upkeepBearer": "RENTER",
                      "structureBearer": "OWNER",
                      "alterationsBearer": "RENTER",
                      "utilitiesBearer": "RENTER",
                      "specialConditions": null,
                      "autoRenewal": true
                    }
                    """,
                ),
            )
            .andRespond(withSuccess(json(CreateLeaseAgreementResponse("ctr-lease-3013")), MediaType.APPLICATION_JSON))

        val id = client.create(
            3013,
            CreateLeaseAgreementRequest(
                leaseStartDate = LocalDate.of(2027, 1, 1),
                ownerIdType = ProofOfIdentityType.NATIONAL_ID,
                ownerIdNumber = "FICTIF-000001",
                renterIdType = ProofOfIdentityType.PASSPORT,
                renterIdNumber = "FICTIF-000002",
                permittedUse = "Habitation principale",
                restrictions = null,
                taxesBearer = LeaseChargeBearer.RENTER,
                upkeepBearer = LeaseChargeBearer.RENTER,
                structureBearer = LeaseChargeBearer.OWNER,
                alterationsBearer = LeaseChargeBearer.RENTER,
                utilitiesBearer = LeaseChargeBearer.RENTER,
                specialConditions = null,
                autoRenewal = true,
            ),
        )

        server.verify()
        assertEquals("ctr-lease-3013", id)
    }

    @Test
    fun `update posts every field with the version`() {
        server.expect(requestTo("http://localhost:8080/v1/lease-agreements/ctr-lease-3014"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(
                content().json(
                    """
                    {
                      "version": 3,
                      "leaseStartDate": "2027-02-01",
                      "ownerIdType": "PASSPORT",
                      "ownerIdNumber": "AB-123",
                      "renterIdType": "NATIONAL_ID",
                      "renterIdNumber": "CD-456",
                      "permittedUse": "Bureau",
                      "restrictions": "",
                      "taxesBearer": "OWNER",
                      "upkeepBearer": "OWNER",
                      "structureBearer": "RENTER",
                      "alterationsBearer": "OWNER",
                      "utilitiesBearer": "OWNER",
                      "specialConditions": "Conditions revues.",
                      "autoRenewal": false
                    }
                    """,
                ),
            )
            .andRespond(withSuccess())

        client.update(
            "ctr-lease-3014",
            UpdateLeaseAgreementRequest(
                version = 3,
                leaseStartDate = LocalDate.of(2027, 2, 1),
                ownerIdType = ProofOfIdentityType.PASSPORT,
                ownerIdNumber = "AB-123",
                renterIdType = ProofOfIdentityType.NATIONAL_ID,
                renterIdNumber = "CD-456",
                permittedUse = "Bureau",
                restrictions = "",
                taxesBearer = LeaseChargeBearer.OWNER,
                upkeepBearer = LeaseChargeBearer.OWNER,
                structureBearer = LeaseChargeBearer.RENTER,
                alterationsBearer = LeaseChargeBearer.OWNER,
                utilitiesBearer = LeaseChargeBearer.OWNER,
                specialConditions = "Conditions revues.",
                autoRenewal = false,
            ),
        )

        server.verify()
    }

    @Test
    fun `a refused create throws the server error`() {
        server.expect(requestTo("http://localhost:8080/v1/mandates/3013/lease-agreement"))
            .andRespond(withStatus(HttpStatus.CONFLICT))

        assertFailsWith<HttpClientErrorException> {
            client.create(3013, CreateLeaseAgreementRequest())
        }
    }

    @Test
    fun `a refused update throws the server error`() {
        server.expect(requestTo("http://localhost:8080/v1/lease-agreements/ctr-lease-3014"))
            .andRespond(withStatus(HttpStatus.CONFLICT))

        assertFailsWith<HttpClientErrorException> {
            client.update("ctr-lease-3014", UpdateLeaseAgreementRequest(version = 1))
        }
    }

    @Test
    fun `an absent body for a mandate parses as an empty response`() {
        server.expect(requestTo("http://localhost:8080/v1/mandates/3013/lease-agreement"))
            .andRespond(withSuccess("", MediaType.APPLICATION_JSON))

        val response = client.getForMandate(3013)

        server.verify()
        assertNull(response.contract)
        assertEquals(LeaseAgreementSource(), response.source)
    }

    private fun json(value: Any): String = JsonMapper.builder().build().writeValueAsString(value)

    @Test
    fun `send posts the lease id and expects a bodiless response`() {
        server.expect(requestTo("http://localhost:8080/v1/lease-agreements/ctr-lease-3014/send"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withSuccess())

        client.send("ctr-lease-3014")

        server.verify()
    }

    @Test
    fun `a refused send throws the server error`() {
        server.expect(requestTo("http://localhost:8080/v1/lease-agreements/ctr-lease-3014/send"))
            .andRespond(withStatus(HttpStatus.CONFLICT))

        assertFailsWith<HttpClientErrorException> {
            client.send("ctr-lease-3014")
        }
    }

    @Test
    fun `cancel posts the lease id and expects a bodiless response`() {
        server.expect(requestTo("http://localhost:8080/v1/lease-agreements/ctr-lease-3014/cancel"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withSuccess())

        client.cancel("ctr-lease-3014")

        server.verify()
    }

    @Test
    fun `a refused cancel throws the server error`() {
        server.expect(requestTo("http://localhost:8080/v1/lease-agreements/ctr-lease-3014/cancel"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withStatus(HttpStatus.CONFLICT))

        assertFailsWith<HttpClientErrorException> {
            client.cancel("ctr-lease-3014")
        }
    }
}
