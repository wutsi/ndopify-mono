package com.wutsi.ndopify.esignature.ui.verify

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.esignature.client.ndopify.NdOfferClient
import com.wutsi.ndopify.esignature.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.esignature.service.TenantFixtures.TENANT
import com.wutsi.ndopify.offer.dto.OfferSignatureCheck
import com.wutsi.ndopify.web.core.service.TenantContext
import jakarta.servlet.ServletException
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.verifyNoInteractions
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.servlet.view.InternalResourceViewResolver
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class VerifyOfferControllerTest {
    private val client = mock<NdOfferClient>()
    private val tenantContext = mock<TenantContext> {
        on { getTenant() } doReturn TENANT
    }
    private lateinit var mvc: MockMvc

    private val hash = "7d06aef8c977154cf1957c1fc783fddc9f9bc787642a9c2a1e28644acb2182dd"
    private val signedAt = Date(1_797_000_000_000)

    @BeforeEach
    fun setUp() {
        mvc = MockMvcBuilders.standaloneSetup(VerifyOfferController(client, tenantContext))
            .setViewResolvers(InternalResourceViewResolver("/templates/", ".html"))
            .build()
    }

    private fun view(result: MvcResult): VerifyOfferView = result.modelAndView?.model?.get("view") as VerifyOfferView

    @Test
    fun valid() {
        doReturn(OfferSignatureCheck("OFF-2026-000042", "Sandrine Eboa", signedAt)).whenever(client).getSignature(42, hash)

        val result = mvc.perform(get("/verify/offers/42/{hash}", " ${hash.uppercase()} ")).andReturn()

        assertEquals(HttpStatus.OK.value(), result.response.status)
        assertEquals("verify-offer", result.modelAndView?.viewName)
        assertEquals(
            VerifyOfferView(
                valid = true,
                offerNumber = "OFF-2026-000042",
                signerName = "Sandrine Eboa",
                signedAt = FORMATTER.date(signedAt) + " à " + FORMATTER.time(signedAt),
                signatureHash = hash,
            ),
            view(result),
        )
        assertTrue(result.response.cookies.isEmpty())
    }

    @Test
    fun `not found is invalid`() {
        doReturn(null).whenever(client).getSignature(42, hash)

        val result = mvc.perform(get("/verify/offers/42/$hash")).andReturn()

        assertEquals(HttpStatus.OK.value(), result.response.status)
        assertEquals(VerifyOfferView(valid = false), view(result))
        verify(client).getSignature(42, hash)
    }

    @Test
    fun `a malformed hash or offer id is invalid without a call`() {
        listOf("/verify/offers/42/xyz", "/verify/offers/42/${"g".repeat(64)}", "/verify/offers/abc/$hash").forEach {
            assertEquals(VerifyOfferView(valid = false), view(mvc.perform(get(it)).andReturn()), it)
        }
        verifyNoInteractions(client)
    }

    @Test
    fun `a server error is thrown, never invalid`() {
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(client).getSignature(42, hash)

        assertFailsWith<ServletException> { mvc.perform(get("/verify/offers/42/$hash")) }
    }

    @Test
    fun `another 404 is thrown, never invalid`() {
        doThrow(HttpClientErrorException.create(HttpStatus.NOT_FOUND, "", HttpHeaders.EMPTY, ByteArray(0), null))
            .whenever(client).getSignature(42, hash)

        assertFailsWith<ServletException> { mvc.perform(get("/verify/offers/42/$hash")) }
    }
}
