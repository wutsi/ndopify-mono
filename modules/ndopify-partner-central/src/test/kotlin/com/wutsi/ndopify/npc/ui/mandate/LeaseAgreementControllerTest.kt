package com.wutsi.ndopify.npc.ui.mandate

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.contract.dto.ContractParty
import com.wutsi.ndopify.contract.dto.ContractPartyRole
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.CreateLeaseAgreementRequest
import com.wutsi.ndopify.contract.dto.LeaseAgreement
import com.wutsi.ndopify.contract.dto.LeaseChargeBearer
import com.wutsi.ndopify.contract.dto.ProofOfIdentityType
import com.wutsi.ndopify.contract.dto.UpdateLeaseAgreementRequest
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.error.dto.Parameter
import com.wutsi.ndopify.npc.client.ndopify.NdLeaseAgreementClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.layout.HttpClientErrorHandler
import com.wutsi.ndopify.npc.ui.mandate.LeaseAgreementViewsTest.Companion.CONTRACT
import com.wutsi.ndopify.npc.ui.mandate.LeaseAgreementViewsTest.Companion.DRAFT
import com.wutsi.ndopify.npc.ui.mandate.LeaseAgreementViewsTest.Companion.EMPTY
import com.wutsi.ndopify.npc.ui.mandate.LeaseAgreementViewsTest.Companion.MANDATE
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.AGENT
import com.wutsi.ndopify.web.core.service.TenantContext
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.anyLong
import org.springframework.http.HttpStatus
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.servlet.view.InternalResourceViewResolver
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LeaseAgreementControllerTest {
    private val currentAgent = mock<CurrentAgent>()
    private val mandateClient = mock<NdMandateClient>()
    private val leaseClient = mock<NdLeaseAgreementClient>()
    private val locationClient = mock<NdLocationClient>()
    private val tenantContext = mock<TenantContext>()
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setUp() {
        ProfileFixtures.mockLocations(locationClient, tenantContext)
        doReturn(AGENT).whenever(currentAgent).get()
        doReturn(MANDATE).whenever(mandateClient).get(3014)
        doReturn(DRAFT).whenever(leaseClient).get("ctr-lease-3014")

        val controller = LeaseAgreementController(
            currentAgent,
            mandateClient,
            leaseClient,
            locationClient,
            tenantContext,
        )
        mvc = MockMvcBuilders.standaloneSetup(controller)
            .setControllerAdvice(HttpClientErrorHandler(mock()))
            .setViewResolvers(InternalResourceViewResolver("/templates/", ".html"))
            .build()
    }

    private fun model(result: MvcResult) = result.modelAndView!!.model

    private fun view(result: MvcResult) = model(result)["view"] as LeaseAgreementFormView

    private fun agreement(result: MvcResult) = model(result)["view"] as LeaseAgreementView

    private fun outcome(result: MvcResult) = result.flashMap[MandateController.OUTCOME]

    private fun conflict(code: String? = null) =
        HttpClientErrorException(HttpStatus.CONFLICT).apply {
            setBodyConvertFunction { ErrorResponse(Error(code = code ?: ErrorCode.CONTRACT_VERSION_CONFLICT)) }
        }

    private fun clientError(status: HttpStatus, code: String? = null) =
        HttpClientErrorException(status).apply {
            setBodyConvertFunction { ErrorResponse(Error(code = code ?: "")) }
        }

    private fun invalidParameter(name: String) =
        HttpClientErrorException(HttpStatus.BAD_REQUEST).apply {
            setBodyConvertFunction {
                ErrorResponse(Error(code = ErrorCode.HTTP_INVALID_PARAMETER, parameter = Parameter(name = name)))
            }
        }

    private fun contractOf(
        status: ContractStatus,
        ownerSigned: Boolean = false,
        leaseAgreement: LeaseAgreement? = CONTRACT.leaseAgreement,
    ): Contract = CONTRACT.copy(
        status = status,
        leaseAgreement = leaseAgreement,
        parties = listOf(
            ContractParty(
                id = "cp-owner",
                role = ContractPartyRole.OWNER,
                signatureRequired = true,
                signed = ownerSigned,
            ),
            ContractParty(
                id = "cp-renter",
                role = ContractPartyRole.RENTER,
                signatureRequired = true,
                signed = false,
            ),
            ContractParty(
                id = "cp-agent",
                role = ContractPartyRole.AGENT,
                signatureRequired = false,
                signed = false,
            ),
        ),
    )

    private fun createForm(vararg extra: Pair<String, String>): MockHttpServletRequestBuilder {
        val builder = post("/mandates/3014/lease-agreement")
        val params = mapOf(
            "leaseStartDate" to "2027-01-01",
            "ownerIdType" to "NATIONAL_ID",
            "ownerIdNumber" to "AB-123",
            "renterIdType" to "PASSPORT",
            "renterIdNumber" to "CD-456",
            "permittedUse" to "Habitation principale",
            "restrictions" to "",
            "taxesBearer" to "OWNER",
            "upkeepBearer" to "RENTER",
            "structureBearer" to "OWNER",
            "alterationsBearer" to "RENTER",
            "utilitiesBearer" to "RENTER",
            "specialConditions" to "Climatiseur.",
            "autoRenewal" to "true",
        ) + extra.toMap()
        params.forEach { (name, value) -> builder.param(name, value) }
        return builder
    }

    private fun editForm(vararg extra: Pair<String, String>): MockHttpServletRequestBuilder {
        val builder = post("/mandates/3014/lease-agreement/ctr-lease-3014")
        val params = mapOf(
            "leaseStartDate" to "2027-02-01",
            "ownerIdType" to "PASSPORT",
            "ownerIdNumber" to "NEW-001",
            "renterIdType" to "NATIONAL_ID",
            "renterIdNumber" to "NEW-002",
            "permittedUse" to "Bureau",
            "restrictions" to "Aucun commerce.",
            "taxesBearer" to "RENTER",
            "upkeepBearer" to "OWNER",
            "structureBearer" to "OWNER",
            "alterationsBearer" to "RENTER",
            "utilitiesBearer" to "OWNER",
            "specialConditions" to "Conditions revues.",
            "autoRenewal" to "true",
            "version" to "2",
        ) + extra.toMap()
        params.forEach { (name, value) -> builder.param(name, value) }
        return builder
    }

    // Create form

    @Test
    fun `GET new renders the create form with the facts and defaults`() {
        doReturn(EMPTY).whenever(leaseClient).getForMandate(3014)

        val result = mvc.perform(get("/mandates/3014/lease-agreement/new")).andReturn()

        assertEquals("mandate/lease-agreement-form", result.modelAndView?.viewName)
        assertEquals("Créer le contrat de bail — Ndopify Partner Central", model(result)["pageTitle"])
        val view = view(result)
        assertEquals("Créer le contrat de bail", view.title)
        assertEquals("/mandates/3014", view.backUrl)
        assertEquals("RENTER", view.form.taxesBearer)
        assertEquals("OWNER", view.form.structureBearer)
        assertEquals("RENTER", view.form.upkeepBearer)
        assertEquals("RENTER", view.form.alterationsBearer)
        assertEquals("RENTER", view.form.utilitiesBearer)
        assertEquals(false, view.form.autoRenewal)
        assertEquals("Emmanuel Tchoua", view.facts.owner?.value)
        assertEquals("Ariane Tchouta", view.facts.renter?.value)
        assertEquals("Serge Ngono", view.agent.name)
        assertEquals("+237 6 99 88 77 66", view.agent.phone)
        assertEquals(false, model(result)["denied"])
        verify(leaseClient).getForMandate(3014)
        verify(mandateClient).get(3014)
    }

    @Test
    fun `GET new redirects to the agreement page when a draft exists`() {
        doReturn(DRAFT).whenever(leaseClient).getForMandate(3014)

        val result = mvc.perform(get("/mandates/3014/lease-agreement/new")).andReturn()

        assertEquals("redirect:/mandates/3014/lease-agreement/ctr-lease-3014", result.modelAndView?.viewName)
    }

    @Test
    fun `AC6 - GET new maps a refused read to denied and a failure to unavailable`() {
        for (status in listOf(HttpStatus.FORBIDDEN, HttpStatus.NOT_FOUND, HttpStatus.CONFLICT, HttpStatus.BAD_REQUEST)) {
            doThrow(clientError(status)).whenever(leaseClient).getForMandate(3014)

            val result = mvc.perform(get("/mandates/3014/lease-agreement/new")).andReturn()

            assertEquals("mandate/lease-agreement-form", result.modelAndView?.viewName, status.toString())
            assertEquals(true, model(result)["denied"], status.toString())
            assertEquals(false, model(result)["unavailable"], status.toString())
            assertEquals("Contrat de bail — Ndopify Partner Central", model(result)["pageTitle"])
            assertNull(model(result)["view"])
        }
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR))
            .whenever(leaseClient).getForMandate(3014)
        val server = mvc.perform(get("/mandates/3014/lease-agreement/new")).andReturn()
        assertEquals(true, model(server)["unavailable"])
        assertEquals(false, model(server)["denied"])

        doThrow(ResourceAccessException("down")).whenever(leaseClient).getForMandate(3014)
        val down = mvc.perform(get("/mandates/3014/lease-agreement/new")).andReturn()
        assertEquals(true, model(down)["unavailable"])
    }

    @Test
    fun `GET new with an unusable id goes home`() {
        assertEquals("redirect:/", mvc.perform(get("/mandates/abc/lease-agreement/new")).andReturn().modelAndView?.viewName)
    }

    // Create POST

    @Test
    fun `POST create maps the answers and redirects to the new draft with the saved flash`() {
        doReturn("ctr-lease-3014").whenever(leaseClient).create(any(), any())

        val result = mvc.perform(createForm()).andReturn()

        assertEquals("redirect:/mandates/3014/lease-agreement/ctr-lease-3014", result.modelAndView?.viewName)
        assertEquals(true, result.flashMap[LeaseAgreementController.SAVED])
        val captor = argumentCaptor<CreateLeaseAgreementRequest>()
        verify(leaseClient).create(any<Long>(), captor.capture())
        val request = captor.firstValue
        assertEquals(LocalDate.of(2027, 1, 1), request.leaseStartDate)
        assertEquals(ProofOfIdentityType.NATIONAL_ID, request.ownerIdType)
        assertEquals("AB-123", request.ownerIdNumber)
        assertEquals(ProofOfIdentityType.PASSPORT, request.renterIdType)
        assertEquals("CD-456", request.renterIdNumber)
        assertEquals("Habitation principale", request.permittedUse)
        assertNull(request.restrictions)
        assertEquals(LeaseChargeBearer.OWNER, request.taxesBearer)
        assertEquals(LeaseChargeBearer.RENTER, request.upkeepBearer)
        assertEquals(LeaseChargeBearer.OWNER, request.structureBearer)
        assertEquals(LeaseChargeBearer.RENTER, request.alterationsBearer)
        assertEquals(LeaseChargeBearer.RENTER, request.utilitiesBearer)
        assertEquals("Climatiseur.", request.specialConditions)
        assertEquals(true, request.autoRenewal)
    }

    @Test
    fun `POST create saves an incomplete draft with the approved defaults`() {
        doReturn("ctr-lease-3014").whenever(leaseClient).create(any(), any())

        val result = mvc.perform(
            post("/mandates/3014/lease-agreement")
                .param("leaseStartDate", "")
                .param("ownerIdType", "")
                .param("ownerIdNumber", "")
                .param("renterIdType", "")
                .param("renterIdNumber", "")
                .param("permittedUse", "")
                .param("restrictions", "")
                .param("taxesBearer", "")
                .param("upkeepBearer", "")
                .param("structureBearer", "")
                .param("alterationsBearer", "")
                .param("utilitiesBearer", "")
                .param("specialConditions", ""),
        ).andReturn()

        assertEquals("redirect:/mandates/3014/lease-agreement/ctr-lease-3014", result.modelAndView?.viewName)
        val captor = argumentCaptor<CreateLeaseAgreementRequest>()
        verify(leaseClient).create(any<Long>(), captor.capture())
        val request = captor.firstValue
        assertNull(request.leaseStartDate)
        assertNull(request.ownerIdType)
        assertNull(request.ownerIdNumber)
        assertNull(request.renterIdType)
        assertNull(request.renterIdNumber)
        assertNull(request.permittedUse)
        assertNull(request.restrictions)
        assertNull(request.specialConditions)
        assertEquals(LeaseChargeBearer.RENTER, request.taxesBearer)
        assertEquals(LeaseChargeBearer.RENTER, request.upkeepBearer)
        assertEquals(LeaseChargeBearer.OWNER, request.structureBearer)
        assertEquals(LeaseChargeBearer.RENTER, request.alterationsBearer)
        assertEquals(LeaseChargeBearer.RENTER, request.utilitiesBearer)
        assertEquals(false, request.autoRenewal)
    }

    @Test
    fun `AC5 - POST create with invalid answers re-renders the answers and field errors without creating`() {
        doReturn(EMPTY).whenever(leaseClient).getForMandate(3014)

        val result = mvc.perform(
            createForm("ownerIdNumber" to "AB 123", "leaseStartDate" to "2027-02-30", "taxesBearer" to "LANDLORD"),
        ).andReturn()

        assertEquals("mandate/lease-agreement-form", result.modelAndView?.viewName)
        val view = view(result)
        assertEquals("AB 123", view.form.ownerIdNumber)
        assertEquals("2027-02-30", view.form.leaseStartDate)
        assertEquals("LANDLORD", view.form.taxesBearer)
        assertEquals("Saisissez un numéro valide (lettres, chiffres et tirets).", view.errors["ownerIdNumber"])
        assertEquals("Indiquez une date valide.", view.errors["leaseStartDate"])
        assertEquals("Choisissez une option valide.", view.errors["taxesBearer"])
        assertEquals("Créer le contrat de bail", view.title)
        verify(leaseClient, never()).create(any(), any())
    }

    @Test
    fun `POST create refused by the server flashes changed to the mandate page`() {
        for (status in listOf(HttpStatus.FORBIDDEN, HttpStatus.NOT_FOUND, HttpStatus.CONFLICT)) {
            doThrow(clientError(status)).whenever(leaseClient).create(any(), any())

            val result = mvc.perform(createForm()).andReturn()

            assertEquals("redirect:/mandates/3014", result.modelAndView?.viewName, status.toString())
            assertEquals(MandateController.CHANGED, outcome(result), status.toString())
        }
    }

    @Test
    fun `POST create on a server failure keeps the answers with the failure message`() {
        doReturn(EMPTY).whenever(leaseClient).getForMandate(3014)
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(leaseClient).create(any(), any())

        val server = mvc.perform(createForm()).andReturn()

        assertEquals("mandate/lease-agreement-form", server.modelAndView?.viewName)
        val view = view(server)
        assertEquals("AB-123", view.form.ownerIdNumber)
        assertEquals(LeaseAgreementController.SAVE_FAILED, view.formError)
        assertEquals("error", view.formErrorStyle)
        assertNull(server.flashMap[MandateController.OUTCOME])

        doThrow(ResourceAccessException("down")).whenever(leaseClient).create(any(), any())
        val down = mvc.perform(createForm()).andReturn()
        assertEquals("mandate/lease-agreement-form", down.modelAndView?.viewName)
        assertEquals(LeaseAgreementController.SAVE_FAILED, view(down).formError)
    }

    @Test
    fun `POST create not signed in goes to login`() {
        doReturn(null).whenever(currentAgent).get()

        assertEquals(
            "redirect:/login",
            mvc.perform(createForm()).andReturn().modelAndView?.viewName,
        )
    }

    @Test
    fun `POST create with an unusable id goes home`() {
        assertEquals(
            "redirect:/",
            mvc.perform(post("/mandates/abc/lease-agreement")).andReturn().modelAndView?.viewName,
        )
    }

    // Agreement page

    @Test
    fun `GET show renders the draft agreement page`() {
        val result = mvc.perform(get("/mandates/3014/lease-agreement/ctr-lease-3014")).andReturn()

        assertEquals("mandate/lease-agreement", result.modelAndView?.viewName)
        assertEquals("Contrat de bail — Ndopify Partner Central", model(result)["pageTitle"])
        val view = agreement(result)
        assertEquals("ctr-lease-3014", view.leaseId)
        assertEquals("BAIL-2026-000001", view.number)
        assertEquals("OFF-2026-008010", view.offerNumber)
        assertEquals(LeaseAgreementViews.DRAFT_TAG, view.tag)
        assertEquals("Désactivé", view.renewal)
        assertEquals(false, model(result)["denied"])
        assertEquals(false, model(result)["unknown"])
        assertEquals(false, model(result)["unavailable"])
    }

    @Test
    fun `AC6 - GET show maps 403 and 409 to denied, 404 to unknown and 5xx to unavailable`() {
        for (status in listOf(HttpStatus.FORBIDDEN, HttpStatus.CONFLICT, HttpStatus.BAD_REQUEST)) {
            doThrow(clientError(status)).whenever(leaseClient).get("ctr-lease-3014")

            val result = mvc.perform(get("/mandates/3014/lease-agreement/ctr-lease-3014")).andReturn()

            assertEquals(true, model(result)["denied"], status.toString())
            assertEquals(false, model(result)["unknown"], status.toString())
            assertEquals("mandate/lease-agreement", result.modelAndView?.viewName)
        }
        doThrow(clientError(HttpStatus.NOT_FOUND)).whenever(leaseClient).get("ctr-lease-3014")
        val missing = mvc.perform(get("/mandates/3014/lease-agreement/ctr-lease-3014")).andReturn()
        assertEquals(true, model(missing)["unknown"])
        assertEquals(false, model(missing)["denied"])

        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(leaseClient).get("ctr-lease-3014")
        val down = mvc.perform(get("/mandates/3014/lease-agreement/ctr-lease-3014")).andReturn()
        assertEquals(true, model(down)["unavailable"])
        assertEquals(false, model(down)["unknown"])

        doThrow(ResourceAccessException("down")).whenever(leaseClient).get("ctr-lease-3014")
        val network = mvc.perform(get("/mandates/3014/lease-agreement/ctr-lease-3014")).andReturn()
        assertEquals(true, model(network)["unavailable"])
    }

    @Test
    fun `GET show uses the contract's mandate for the mandate read`() {
        val result = mvc.perform(get("/mandates/999/lease-agreement/ctr-lease-3014")).andReturn()

        assertEquals("mandate/lease-agreement", result.modelAndView?.viewName)
        verify(mandateClient).get(3014)
        assertEquals(3014L, agreement(result).mandateId)
    }

    @Test
    fun `GET show with an unusable id or blank lease id goes home`() {
        assertEquals(
            "redirect:/",
            mvc.perform(get("/mandates/abc/lease-agreement/ctr-lease-3014")).andReturn().modelAndView?.viewName,
        )
        assertEquals(
            "redirect:/",
            mvc.perform(get("/mandates/3014/lease-agreement/ ")).andReturn().modelAndView?.viewName,
        )
    }

    // Edit form

    @Test
    fun `GET edit renders the form prefilled from the draft`() {
        val result = mvc.perform(get("/mandates/3014/lease-agreement/ctr-lease-3014/edit")).andReturn()

        assertEquals("mandate/lease-agreement-form", result.modelAndView?.viewName)
        val view = view(result)
        assertEquals("Modifier le contrat de bail", view.title)
        assertEquals(true, view.edit)
        assertEquals("/mandates/3014/lease-agreement/ctr-lease-3014", view.actionUrl)
        assertEquals("← Contrat de bail", view.backLabel)
        assertEquals("2027-01-01", view.form.leaseStartDate)
        assertEquals("NATIONAL_ID", view.form.ownerIdType)
        assertEquals("FICTIF-000001", view.form.ownerIdNumber)
        assertEquals("PASSPORT", view.form.renterIdType)
        assertEquals("FICTIF-000002", view.form.renterIdNumber)
        assertEquals("Habitation principale", view.form.permittedUse)
        assertEquals("Aucun commerce ni activité professionnelle dans le bien.", view.form.restrictions)
        assertEquals("OWNER", view.form.structureBearer)
        assertEquals("RENTER", view.form.upkeepBearer)
        assertEquals("Le locataire pourra installer un climatiseur dans le séjour.", view.form.specialConditions)
        assertEquals("2", view.form.version)
        assertEquals(false, view.form.autoRenewal)
        verify(mandateClient).get(3014)
    }

    @Test
    fun `AC6 - GET edit maps 403 and 409 to denied, 404 to unknown and 5xx to unavailable`() {
        for (status in listOf(HttpStatus.FORBIDDEN, HttpStatus.CONFLICT, HttpStatus.BAD_REQUEST)) {
            doThrow(clientError(status)).whenever(leaseClient).get("ctr-lease-3014")

            val result = mvc.perform(get("/mandates/3014/lease-agreement/ctr-lease-3014/edit")).andReturn()

            assertEquals(true, model(result)["denied"], status.toString())
            assertEquals("mandate/lease-agreement-form", result.modelAndView?.viewName)
        }
        doThrow(clientError(HttpStatus.NOT_FOUND)).whenever(leaseClient).get("ctr-lease-3014")
        val missing = mvc.perform(get("/mandates/3014/lease-agreement/ctr-lease-3014/edit")).andReturn()
        assertEquals(true, model(missing)["unknown"])

        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(leaseClient).get("ctr-lease-3014")
        val down = mvc.perform(get("/mandates/3014/lease-agreement/ctr-lease-3014/edit")).andReturn()
        assertEquals(true, model(down)["unavailable"])
    }

    @Test
    fun `GET edit with an unusable path goes home`() {
        assertEquals(
            "redirect:/",
            mvc.perform(get("/mandates/abc/lease-agreement/ctr-lease-3014/edit")).andReturn().modelAndView?.viewName,
        )
        assertEquals(
            "redirect:/",
            mvc.perform(get("/mandates/3014/lease-agreement/ /edit")).andReturn().modelAndView?.viewName,
        )
    }

    // Update POST

    @Test
    fun `POST update maps the answers with the version and redirects with the updated flash`() {
        val result = mvc.perform(editForm()).andReturn()

        assertEquals("redirect:/mandates/3014/lease-agreement/ctr-lease-3014", result.modelAndView?.viewName)
        assertEquals(true, result.flashMap[LeaseAgreementController.UPDATED])
        val captor = argumentCaptor<UpdateLeaseAgreementRequest>()
        verify(leaseClient).update(any<String>(), captor.capture())
        val request = captor.firstValue
        assertEquals(2L, request.version)
        assertEquals(LocalDate.of(2027, 2, 1), request.leaseStartDate)
        assertEquals(ProofOfIdentityType.PASSPORT, request.ownerIdType)
        assertEquals("NEW-001", request.ownerIdNumber)
        assertEquals(ProofOfIdentityType.NATIONAL_ID, request.renterIdType)
        assertEquals("NEW-002", request.renterIdNumber)
        assertEquals("Bureau", request.permittedUse)
        assertEquals("Aucun commerce.", request.restrictions)
        assertEquals(LeaseChargeBearer.RENTER, request.taxesBearer)
        assertEquals(LeaseChargeBearer.OWNER, request.upkeepBearer)
        assertEquals(LeaseChargeBearer.OWNER, request.structureBearer)
        assertEquals(LeaseChargeBearer.RENTER, request.alterationsBearer)
        assertEquals(LeaseChargeBearer.OWNER, request.utilitiesBearer)
        assertEquals("Conditions revues.", request.specialConditions)
        assertEquals(true, request.autoRenewal)
    }

    @Test
    fun `AC5 - POST update with invalid answers re-renders the answers and field errors without updating`() {
        val result = mvc.perform(editForm("renterIdNumber" to "BAD 2")).andReturn()

        assertEquals("mandate/lease-agreement-form", result.modelAndView?.viewName)
        val view = view(result)
        assertEquals(true, view.edit)
        assertEquals("BAD 2", view.form.renterIdNumber)
        assertEquals("2", view.form.version)
        assertEquals(
            "Saisissez un numéro valide (lettres, chiffres et tirets).",
            view.errors["renterIdNumber"],
        )
        verify(leaseClient, never()).update(any(), any())
    }

    @Test
    fun `AC5 - POST update on a stale version re-reads and keeps the answers with the warning and the newer version`() {
        doThrow(conflict(ErrorCode.CONTRACT_VERSION_CONFLICT)).whenever(leaseClient).update(any(), any())
        doReturn(DRAFT.copy(contract = CONTRACT.copy(version = 5))).whenever(leaseClient).get("ctr-lease-3014")

        val result = mvc.perform(editForm()).andReturn()

        assertEquals("mandate/lease-agreement-form", result.modelAndView?.viewName)
        val view = view(result)
        assertEquals("NEW-001", view.form.ownerIdNumber)
        assertEquals("Bureau", view.form.permittedUse)
        assertEquals("Conditions revues.", view.form.specialConditions)
        assertEquals("5", view.form.version)
        assertEquals(LeaseAgreementController.VERSION_CONFLICT, view.formError)
        assertEquals("warning", view.formErrorStyle)
        assertEquals("Modifier le contrat de bail", view.title)
        assertNull(result.flashMap[MandateController.OUTCOME])
        verify(leaseClient).update(any(), any())
        verify(leaseClient).get("ctr-lease-3014")
        verify(mandateClient).get(3014)
    }

    @Test
    fun `POST update refused by the server flashes changed to the mandate page`() {
        val cases = listOf(
            clientError(HttpStatus.CONFLICT, ErrorCode.LEASE_AGREEMENT_NOT_EDITABLE),
            clientError(HttpStatus.CONFLICT, ErrorCode.MANDATE_NOT_UNDER_OFFER),
            clientError(HttpStatus.CONFLICT, ErrorCode.LEASE_AGREEMENT_ALREADY_EXISTS),
            clientError(HttpStatus.NOT_FOUND, ErrorCode.LEASE_AGREEMENT_NOT_FOUND),
            clientError(HttpStatus.FORBIDDEN, ErrorCode.MANDATE_ACCESS_DENIED),
        )
        for (ex in cases) {
            doThrow(ex).whenever(leaseClient).update(any(), any())

            val result = mvc.perform(editForm()).andReturn()

            assertEquals("redirect:/mandates/3014", result.modelAndView?.viewName, "${ex.statusCode}")
            assertEquals(MandateController.CHANGED, outcome(result), "${ex.statusCode} ${ex.responseBodyAsString}")
        }
    }

    @Test
    fun `POST update on a server failure keeps the answers with the failure message`() {
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(leaseClient).update(any(), any())

        val server = mvc.perform(editForm()).andReturn()

        assertEquals("mandate/lease-agreement-form", server.modelAndView?.viewName)
        val view = view(server)
        assertEquals(true, view.edit)
        assertEquals("NEW-001", view.form.ownerIdNumber)
        assertEquals("2", view.form.version)
        assertEquals(LeaseAgreementController.SAVE_FAILED, view.formError)
        assertEquals("error", view.formErrorStyle)

        doThrow(ResourceAccessException("down")).whenever(leaseClient).update(any(), any())
        val down = mvc.perform(editForm()).andReturn()
        assertEquals("mandate/lease-agreement-form", down.modelAndView?.viewName)
        assertEquals(LeaseAgreementController.SAVE_FAILED, view(down).formError)
    }

    @Test
    fun `a stale version whose fresh read fails flashes changed`() {
        doThrow(conflict(ErrorCode.CONTRACT_VERSION_CONFLICT)).whenever(leaseClient).update(any(), any())
        doThrow(clientError(HttpStatus.NOT_FOUND)).whenever(leaseClient).get("ctr-lease-3014")

        val result = mvc.perform(editForm()).andReturn()

        assertEquals("redirect:/mandates/3014", result.modelAndView?.viewName)
        assertEquals(MandateController.CHANGED, outcome(result))
    }

    @Test
    fun `POST update not signed in and unusable path behave as the other routes`() {
        assertEquals(
            "redirect:/",
            mvc.perform(post("/mandates/abc/lease-agreement/ctr-lease-3014")).andReturn().modelAndView?.viewName,
        )
        assertEquals(
            "redirect:/",
            mvc.perform(post("/mandates/3014/lease-agreement/ ")).andReturn().modelAndView?.viewName,
        )
        doReturn(null).whenever(currentAgent).get()
        assertEquals(
            "redirect:/login",
            mvc.perform(get("/mandates/3014/lease-agreement/ctr-lease-3014")).andReturn().modelAndView?.viewName,
        )
    }

    @Test
    fun `a proof number is never echoed in an error`() {
        val result = mvc.perform(editForm("ownerIdNumber" to "SECRET 123")).andReturn()

        val view = view(result)
        assertEquals(
            "Saisissez un numéro valide (lettres, chiffres et tirets).",
            view.errors["ownerIdNumber"],
        )
        assertFalse(view.errors.values.any { it.contains("SECRET") })
        assertTrue(view.form.ownerIdNumber == "SECRET 123")
    }

    @Test
    fun `GET edit and show with no contract or mandate render the unknown state`() {
        doReturn(EMPTY).whenever(leaseClient).get("ctr-lease-3014")

        val edit = mvc.perform(get("/mandates/3014/lease-agreement/ctr-lease-3014/edit")).andReturn()
        assertEquals("mandate/lease-agreement-form", edit.modelAndView?.viewName)
        assertEquals(true, model(edit)["unknown"])
        assertEquals(false, model(edit)["denied"])

        val show = mvc.perform(get("/mandates/3014/lease-agreement/ctr-lease-3014")).andReturn()
        assertEquals("mandate/lease-agreement", show.modelAndView?.viewName)
        assertEquals(true, model(show)["unknown"])
    }

    @Test
    fun `GET edit and show with a 422 other than the known statuses map to unavailable`() {
        doThrow(clientError(HttpStatus.UNPROCESSABLE_ENTITY)).whenever(leaseClient).get("ctr-lease-3014")

        val show = mvc.perform(get("/mandates/3014/lease-agreement/ctr-lease-3014")).andReturn()
        assertEquals(true, model(show)["unavailable"])
        assertEquals(false, model(show)["denied"])

        val edit = mvc.perform(get("/mandates/3014/lease-agreement/ctr-lease-3014/edit")).andReturn()
        assertEquals(true, model(edit)["unavailable"])
    }

    @Test
    fun `POST update with another 4xx re-renders the answers with the failure message`() {
        doThrow(clientError(HttpStatus.BAD_REQUEST)).whenever(leaseClient).update(any(), any())

        val result = mvc.perform(editForm()).andReturn()

        assertEquals("mandate/lease-agreement-form", result.modelAndView?.viewName)
        val view = view(result)
        assertEquals("NEW-001", view.form.ownerIdNumber)
        assertEquals(LeaseAgreementController.SAVE_FAILED, view.formError)
        assertEquals("error", view.formErrorStyle)
    }

    @Test
    fun `a stale version whose fresh read or mandate read fails maps changed or unavailable`() {
        doThrow(conflict(ErrorCode.CONTRACT_VERSION_CONFLICT)).whenever(leaseClient).update(any(), any())
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(leaseClient).get("ctr-lease-3014")
        val server = mvc.perform(editForm()).andReturn()
        assertEquals(true, model(server)["unavailable"])

        doThrow(ResourceAccessException("down")).whenever(leaseClient).get("ctr-lease-3014")
        val network = mvc.perform(editForm()).andReturn()
        assertEquals(true, model(network)["unavailable"])

        doThrow(clientError(HttpStatus.BAD_REQUEST)).whenever(leaseClient).get("ctr-lease-3014")
        val bad = mvc.perform(editForm()).andReturn()
        assertEquals(true, model(bad)["unavailable"])

        doReturn(DRAFT).whenever(leaseClient).get("ctr-lease-3014")
        doThrow(clientError(HttpStatus.FORBIDDEN)).whenever(mandateClient).get(3014)
        val changed = mvc.perform(editForm()).andReturn()
        assertEquals("redirect:/mandates/3014", changed.modelAndView?.viewName)
        assertEquals(MandateController.CHANGED, outcome(changed))

        doThrow(clientError(HttpStatus.BAD_REQUEST)).whenever(mandateClient).get(3014)
        val denied = mvc.perform(editForm()).andReturn()
        assertEquals(true, model(denied)["unavailable"])

        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(mandateClient).get(3014)
        val mandateServer = mvc.perform(editForm()).andReturn()
        assertEquals(true, model(mandateServer)["unavailable"])

        doThrow(ResourceAccessException("down")).whenever(mandateClient).get(3014)
        val mandateNetwork = mvc.perform(editForm()).andReturn()
        assertEquals(true, model(mandateNetwork)["unavailable"])
    }

    @Test
    fun `an invalid edit whose re-read fails maps changed, denied or unavailable`() {
        doReturn(EMPTY).whenever(leaseClient).get("ctr-lease-3014")
        val changed = mvc.perform(editForm("renterIdNumber" to "BAD 2")).andReturn()
        assertEquals("redirect:/mandates/3014", changed.modelAndView?.viewName)
        assertEquals(MandateController.CHANGED, outcome(changed))

        doThrow(clientError(HttpStatus.FORBIDDEN)).whenever(leaseClient).get("ctr-lease-3014")
        val refused = mvc.perform(editForm("renterIdNumber" to "BAD 2")).andReturn()
        assertEquals("redirect:/mandates/3014", refused.modelAndView?.viewName)
        assertEquals(MandateController.CHANGED, outcome(refused))

        doThrow(clientError(HttpStatus.BAD_REQUEST)).whenever(leaseClient).get("ctr-lease-3014")
        val bad = mvc.perform(editForm("renterIdNumber" to "BAD 2")).andReturn()
        assertEquals(true, model(bad)["denied"])

        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(leaseClient).get("ctr-lease-3014")
        val server = mvc.perform(editForm("renterIdNumber" to "BAD 2")).andReturn()
        assertEquals(true, model(server)["unavailable"])
    }

    @Test
    fun `the form still renders when the locations read fails`() {
        doThrow(ResourceAccessException("down")).whenever(locationClient).locations(any())

        val result = mvc.perform(get("/mandates/3014/lease-agreement/ctr-lease-3014")).andReturn()

        assertEquals("mandate/lease-agreement", result.modelAndView?.viewName)
        assertEquals("ctr-lease-3014", agreement(result).leaseId)
    }

    // Send / resend

    @Test
    fun `AC2 - POST send sends a draft and redirects to the agreement page with the sent flash`() {
        val result = mvc.perform(post("/mandates/3014/lease-agreement/ctr-lease-3014/send")).andReturn()

        assertEquals("redirect:/mandates/3014/lease-agreement/ctr-lease-3014", result.modelAndView?.viewName)
        assertEquals(true, result.flashMap[LeaseAgreementController.SENT])
        verify(leaseClient).send("ctr-lease-3014")
    }

    @Test
    fun `AC6 - POST send resends an awaiting agreement before the first signature`() {
        doReturn(DRAFT.copy(contract = contractOf(ContractStatus.PENDING_SIGNATURE)))
            .whenever(leaseClient).get("ctr-lease-3014")

        val result = mvc.perform(post("/mandates/3014/lease-agreement/ctr-lease-3014/send")).andReturn()

        assertEquals("redirect:/mandates/3014/lease-agreement/ctr-lease-3014", result.modelAndView?.viewName)
        assertEquals(true, result.flashMap[LeaseAgreementController.RESENT])
        verify(leaseClient).send("ctr-lease-3014")
    }

    @Test
    fun `AC1 - POST send on an incomplete agreement re-reads the form facts and renders every missing field error`() {
        val incomplete = DRAFT.copy(contract = contractOf(ContractStatus.DRAFT, leaseAgreement = LeaseAgreement()))
        doReturn(incomplete).whenever(leaseClient).get("ctr-lease-3014")

        val result = mvc.perform(post("/mandates/3014/lease-agreement/ctr-lease-3014/send")).andReturn()

        assertEquals("mandate/lease-agreement-form", result.modelAndView?.viewName)
        val view = view(result)
        assertEquals("Modifier le contrat de bail", view.title)
        assertEquals(true, view.edit)
        assertEquals(
            linkedMapOf(
                "leaseStartDate" to LeaseAgreementRules.MISSING_START_DATE,
                "ownerIdType" to LeaseAgreementRules.MISSING_PROOF_TYPE,
                "ownerIdNumber" to LeaseAgreementRules.MISSING_PROOF_NUMBER,
                "renterIdType" to LeaseAgreementRules.MISSING_PROOF_TYPE,
                "renterIdNumber" to LeaseAgreementRules.MISSING_PROOF_NUMBER,
            ),
            view.errors,
        )
        assertEquals("RENTER", view.form.taxesBearer)
        assertNull(view.formError)
        verify(leaseClient, never()).send(any())
        verify(leaseClient, times(2)).get("ctr-lease-3014")
        verify(mandateClient).get(3014)
    }

    @Test
    fun `AC1 - a server 400 on send maps its parameter to the field error and sends nothing twice`() {
        doThrow(invalidParameter("ownerIdNumber")).whenever(leaseClient).send("ctr-lease-3014")

        val result = mvc.perform(post("/mandates/3014/lease-agreement/ctr-lease-3014/send")).andReturn()

        assertEquals("mandate/lease-agreement-form", result.modelAndView?.viewName)
        val view = view(result)
        assertEquals(mapOf("ownerIdNumber" to LeaseAgreementRules.MISSING_PROOF_NUMBER), view.errors)
        assertEquals("FICTIF-000001", view.form.ownerIdNumber)
        assertEquals("Modifier le contrat de bail", view.title)
        assertNull(view.formError)
        verify(leaseClient, times(1)).send("ctr-lease-3014")
        verify(leaseClient, times(2)).get("ctr-lease-3014")
        verify(mandateClient).get(3014)
    }

    @Test
    fun `AC4 - POST send on a locked agreement redirects to its page with the changed flash and never sends`() {
        doReturn(DRAFT.copy(contract = contractOf(ContractStatus.PENDING_SIGNATURE, ownerSigned = true)))
            .whenever(leaseClient).get("ctr-lease-3014")

        val result = mvc.perform(post("/mandates/3014/lease-agreement/ctr-lease-3014/send")).andReturn()

        assertEquals("redirect:/mandates/3014/lease-agreement/ctr-lease-3014", result.modelAndView?.viewName)
        assertEquals(true, result.flashMap[LeaseAgreementController.CHANGED])
        verify(leaseClient, never()).send(any())
    }

    @Test
    fun `POST send refused by the server flashes changed to the mandate page`() {
        for (status in listOf(HttpStatus.FORBIDDEN, HttpStatus.NOT_FOUND, HttpStatus.CONFLICT)) {
            doThrow(clientError(status)).whenever(leaseClient).send("ctr-lease-3014")

            val result = mvc.perform(post("/mandates/3014/lease-agreement/ctr-lease-3014/send")).andReturn()

            assertEquals("redirect:/mandates/3014", result.modelAndView?.viewName, status.toString())
            assertEquals(MandateController.CHANGED, outcome(result), status.toString())
        }
    }

    @Test
    fun `POST send on a server or network failure redirects to the agreement page with the error flash`() {
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(leaseClient).send("ctr-lease-3014")

        val server = mvc.perform(post("/mandates/3014/lease-agreement/ctr-lease-3014/send")).andReturn()

        assertEquals("redirect:/mandates/3014/lease-agreement/ctr-lease-3014", server.modelAndView?.viewName)
        assertEquals(true, server.flashMap[LeaseAgreementController.ERROR])

        doThrow(ResourceAccessException("down")).whenever(leaseClient).send("ctr-lease-3014")
        val down = mvc.perform(post("/mandates/3014/lease-agreement/ctr-lease-3014/send")).andReturn()
        assertEquals("redirect:/mandates/3014/lease-agreement/ctr-lease-3014", down.modelAndView?.viewName)
        assertEquals(true, down.flashMap[LeaseAgreementController.ERROR])
    }

    @Test
    fun `POST send whose initial read is refused flashes changed and a failure flashes the error`() {
        doThrow(clientError(HttpStatus.FORBIDDEN)).whenever(leaseClient).get("ctr-lease-3014")
        val refused = mvc.perform(post("/mandates/3014/lease-agreement/ctr-lease-3014/send")).andReturn()
        assertEquals("redirect:/mandates/3014", refused.modelAndView?.viewName)
        assertEquals(MandateController.CHANGED, outcome(refused))

        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(leaseClient).get("ctr-lease-3014")
        val server = mvc.perform(post("/mandates/3014/lease-agreement/ctr-lease-3014/send")).andReturn()
        assertEquals("redirect:/mandates/3014/lease-agreement/ctr-lease-3014", server.modelAndView?.viewName)
        assertEquals(true, server.flashMap[LeaseAgreementController.ERROR])
    }

    @Test
    fun `AC4 - GET edit of a locked agreement redirects to its agreement page`() {
        doReturn(DRAFT.copy(contract = contractOf(ContractStatus.PENDING_SIGNATURE, ownerSigned = true)))
            .whenever(leaseClient).get("ctr-lease-3014")

        val result = mvc.perform(get("/mandates/3014/lease-agreement/ctr-lease-3014/edit")).andReturn()

        assertEquals("redirect:/mandates/3014/lease-agreement/ctr-lease-3014", result.modelAndView?.viewName)
        verify(mandateClient, never()).get(anyLong())
    }

    @Test
    fun `AC6 - POST update on an awaiting agreement with no signature saves and redirects with updated`() {
        doReturn(DRAFT.copy(contract = contractOf(ContractStatus.PENDING_SIGNATURE)))
            .whenever(leaseClient).get("ctr-lease-3014")

        val result = mvc.perform(editForm()).andReturn()

        assertEquals("redirect:/mandates/3014/lease-agreement/ctr-lease-3014", result.modelAndView?.viewName)
        assertEquals(true, result.flashMap[LeaseAgreementController.UPDATED])
        verify(leaseClient).update(any<String>(), any())
    }

    @Test
    fun `GET show renders each outcome flash`() {
        for (key in LeaseAgreementOutcomes.OUTCOMES) {
            val result = mvc.perform(
                get("/mandates/3014/lease-agreement/ctr-lease-3014").flashAttr(key, true),
            ).andReturn()

            val view = agreement(result)
            assertEquals(key, view.flash?.outcome, key)
            assertEquals(LeaseAgreementOutcomes.text(key), view.flash?.text, key)
            assertEquals(LeaseAgreementOutcomes.style(key), view.flash?.style, key)
        }
    }

    @Test
    fun `GET show renders the unavailable state for an unexpected status`() {
        doReturn(DRAFT.copy(contract = contractOf(ContractStatus.UNKNOWN)))
            .whenever(leaseClient).get("ctr-lease-3014")

        val result = mvc.perform(get("/mandates/3014/lease-agreement/ctr-lease-3014")).andReturn()

        assertEquals(true, model(result)["unavailable"])
        assertEquals(false, model(result)["denied"])
        assertNull(model(result)["view"])
    }

    // Cancel

    @Test
    fun `AC2 - POST cancel cancels a draft or an unsigned awaiting agreement and redirects with the cancelled flash`() {
        val draft = mvc.perform(post("/mandates/3014/lease-agreement/ctr-lease-3014/cancel")).andReturn()
        assertEquals("redirect:/mandates/3014/lease-agreement/ctr-lease-3014", draft.modelAndView?.viewName)
        assertEquals(true, draft.flashMap[LeaseAgreementController.CANCELLED])
        verify(leaseClient, times(1)).cancel("ctr-lease-3014")

        doReturn(DRAFT.copy(contract = contractOf(ContractStatus.PENDING_SIGNATURE, ownerSigned = true)))
            .whenever(leaseClient).get("ctr-lease-3014")
        val oneSigned = mvc.perform(post("/mandates/3014/lease-agreement/ctr-lease-3014/cancel")).andReturn()
        assertEquals("redirect:/mandates/3014/lease-agreement/ctr-lease-3014", oneSigned.modelAndView?.viewName)
        assertEquals(true, oneSigned.flashMap[LeaseAgreementController.CANCELLED])
        verify(leaseClient, times(2)).cancel("ctr-lease-3014")
    }

    @Test
    fun `AC2 - POST cancel on a non-cancellable agreement redirects to its page with changed and calls no cancel`() {
        for (status in listOf(ContractStatus.SIGNED, ContractStatus.EXPIRED, ContractStatus.CANCELLED, ContractStatus.UNKNOWN)) {
            doReturn(DRAFT.copy(contract = contractOf(status))).whenever(leaseClient).get("ctr-lease-3014")

            val result = mvc.perform(post("/mandates/3014/lease-agreement/ctr-lease-3014/cancel")).andReturn()

            assertEquals("redirect:/mandates/3014/lease-agreement/ctr-lease-3014", result.modelAndView?.viewName, status.name)
            assertEquals(true, result.flashMap[LeaseAgreementController.CHANGED], status.name)
        }
        verify(leaseClient, never()).cancel(any())
    }

    @Test
    fun `AC2 - a cancel refused with 403, 404 or 409 flashes changed to the mandate page`() {
        for (status in listOf(HttpStatus.FORBIDDEN, HttpStatus.NOT_FOUND, HttpStatus.CONFLICT)) {
            doThrow(clientError(status)).whenever(leaseClient).cancel("ctr-lease-3014")

            val result = mvc.perform(post("/mandates/3014/lease-agreement/ctr-lease-3014/cancel")).andReturn()

            assertEquals("redirect:/mandates/3014", result.modelAndView?.viewName, status.toString())
            assertEquals(MandateController.CHANGED, outcome(result), status.toString())
        }
    }

    @Test
    fun `AC2 - POST cancel on a server or network failure redirects to the agreement page with the error flash`() {
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(leaseClient).cancel("ctr-lease-3014")

        val server = mvc.perform(post("/mandates/3014/lease-agreement/ctr-lease-3014/cancel")).andReturn()

        assertEquals("redirect:/mandates/3014/lease-agreement/ctr-lease-3014", server.modelAndView?.viewName)
        assertEquals(true, server.flashMap[LeaseAgreementController.ERROR])

        doThrow(ResourceAccessException("down")).whenever(leaseClient).cancel("ctr-lease-3014")
        val down = mvc.perform(post("/mandates/3014/lease-agreement/ctr-lease-3014/cancel")).andReturn()
        assertEquals("redirect:/mandates/3014/lease-agreement/ctr-lease-3014", down.modelAndView?.viewName)
        assertEquals(true, down.flashMap[LeaseAgreementController.ERROR])
    }

    @Test
    fun `AC2 - POST cancel whose initial read is refused flashes changed, a failure the error and a missing contract changed`() {
        doThrow(clientError(HttpStatus.FORBIDDEN)).whenever(leaseClient).get("ctr-lease-3014")
        val refused = mvc.perform(post("/mandates/3014/lease-agreement/ctr-lease-3014/cancel")).andReturn()
        assertEquals("redirect:/mandates/3014", refused.modelAndView?.viewName)
        assertEquals(MandateController.CHANGED, outcome(refused))

        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(leaseClient).get("ctr-lease-3014")
        val server = mvc.perform(post("/mandates/3014/lease-agreement/ctr-lease-3014/cancel")).andReturn()
        assertEquals("redirect:/mandates/3014/lease-agreement/ctr-lease-3014", server.modelAndView?.viewName)
        assertEquals(true, server.flashMap[LeaseAgreementController.ERROR])

        doThrow(ResourceAccessException("down")).whenever(leaseClient).get("ctr-lease-3014")
        val down = mvc.perform(post("/mandates/3014/lease-agreement/ctr-lease-3014/cancel")).andReturn()
        assertEquals("redirect:/mandates/3014/lease-agreement/ctr-lease-3014", down.modelAndView?.viewName)
        assertEquals(true, down.flashMap[LeaseAgreementController.ERROR])

        doReturn(EMPTY).whenever(leaseClient).get("ctr-lease-3014")
        val missing = mvc.perform(post("/mandates/3014/lease-agreement/ctr-lease-3014/cancel")).andReturn()
        assertEquals("redirect:/mandates/3014", missing.modelAndView?.viewName)
        assertEquals(MandateController.CHANGED, outcome(missing))
        verify(leaseClient, never()).cancel(any())
    }

    @Test
    fun `POST cancel with an unusable path goes home and not signed in goes to login`() {
        assertEquals(
            "redirect:/",
            mvc.perform(post("/mandates/abc/lease-agreement/ctr-lease-3014/cancel")).andReturn().modelAndView?.viewName,
        )
        assertEquals(
            "redirect:/",
            mvc.perform(post("/mandates/3014/lease-agreement/ /cancel")).andReturn().modelAndView?.viewName,
        )
        doReturn(null).whenever(currentAgent).get()
        assertEquals(
            "redirect:/login",
            mvc.perform(post("/mandates/3014/lease-agreement/ctr-lease-3014/cancel")).andReturn().modelAndView?.viewName,
        )
    }

    @Test
    fun `AC3 - GET show with cancel=1 opens the confirmation only while the agreement is cancellable`() {
        val draft = agreement(
            mvc.perform(get("/mandates/3014/lease-agreement/ctr-lease-3014").param("cancel", "1")).andReturn(),
        )
        assertTrue(draft.cancellable)
        assertTrue(draft.cancelOpen)
        assertFalse(agreement(mvc.perform(get("/mandates/3014/lease-agreement/ctr-lease-3014")).andReturn()).cancelOpen)

        doReturn(DRAFT.copy(contract = contractOf(ContractStatus.PENDING_SIGNATURE, ownerSigned = true)))
            .whenever(leaseClient).get("ctr-lease-3014")
        val oneSigned = agreement(
            mvc.perform(get("/mandates/3014/lease-agreement/ctr-lease-3014").param("cancel", "1")).andReturn(),
        )
        assertTrue(oneSigned.cancellable)
        assertTrue(oneSigned.cancelOpen)

        for (status in listOf(ContractStatus.SIGNED, ContractStatus.EXPIRED, ContractStatus.CANCELLED)) {
            doReturn(DRAFT.copy(contract = contractOf(status))).whenever(leaseClient).get("ctr-lease-3014")
            val view = agreement(
                mvc.perform(get("/mandates/3014/lease-agreement/ctr-lease-3014").param("cancel", "1")).andReturn(),
            )
            assertFalse(view.cancellable, status.name)
            assertFalse(view.cancelOpen, status.name)
        }
    }
}
