package com.wutsi.ndopify.sandbox.endpoint

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SandboxContractContentEndpointsTest {
    private val endpoints = SandboxContractContentEndpoints()

    @Test
    fun `serves the committed contracts only`() {
        assertEquals(200, endpoints.content("ctr-3005.html").statusCode.value())
        assertEquals(404, endpoints.content("ctr-3003.html").statusCode.value())
    }

    @Test
    fun `AC9 - serves the new lease contract texts and the signed copy`() {
        for (name in listOf(
            "ctr-lease-3017.html",
            "ctr-lease-3018.html",
            "ctr-lease-3019.html",
            "ctr-lease-3020.html",
        )) {
            val response = endpoints.content(name)
            assertEquals(200, response.statusCode.value(), name)
            assertTrue(response.headers.contentType!!.toString().startsWith("text/html"), name)
            val html = String(response.body!!, Charsets.UTF_8)
            assertTrue(html.contains("Contrat de bail"), name)
            assertTrue(html.contains("Nadine Bailleur (démo)"), name)
            assertTrue(html.contains("Marc Locataire (démo)"), name)
        }
        val pdf = endpoints.content("ctr-lease-3019-signed.pdf")
        assertEquals(200, pdf.statusCode.value())
        assertEquals("application/pdf", pdf.headers.contentType!!.toString())
        assertEquals("%PDF", String(pdf.body!!.copyOfRange(0, 4), Charsets.US_ASCII))
        assertEquals(404, endpoints.content("ctr-lease-3014.html").statusCode.value())
    }
}
