package com.wutsi.ndopify.offer.server.service

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.mandate.dto.DocumentStatus
import com.wutsi.ndopify.mandate.dto.DocumentType
import com.wutsi.ndopify.mandate.server.domain.MandateDocumentEntity
import com.wutsi.ndopify.mandate.server.service.MandateDocumentService
import com.wutsi.ndopify.mandate.server.service.document.DocumentData
import com.wutsi.ndopify.mandate.server.service.document.DocumentDataCodec
import com.wutsi.ndopify.mandate.server.service.document.NationalId
import com.wutsi.ndopify.mandate.server.service.document.Passport
import com.wutsi.ndopify.mandate.server.service.document.PaySlipData
import com.wutsi.ndopify.util.jpa.JsonHelper
import tools.jackson.databind.json.JsonMapper
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class OfferPartyIdentityServiceTest {
    private val documents = mock<MandateDocumentService>()
    private val codec = DocumentDataCodec(JsonHelper(JsonMapper.builder().build()))
    private val service = OfferPartyIdentityService(documents, codec)

    private fun document(
        type: DocumentType,
        data: DocumentData? = null,
        status: DocumentStatus = DocumentStatus.EXTRACTED,
        rawData: String? = null,
        id: Long = 1L,
    ) = MandateDocumentEntity(
        id = id,
        mandateId = 10L,
        type = type,
        status = status,
        data = rawData ?: data?.let { codec.write(it) },
        dataVersion = if (rawData != null) 1 else data?.let { DocumentData.VERSION },
    )

    @Test
    fun `a national identity card prints CNI and its last four characters`() {
        doReturn(listOf(document(DocumentType.NATIONAL_ID, NationalId(number = "123456789"))))
            .whenever(documents).search(10L)

        assertEquals("CNI •••• 6789", service.identity(10L))
    }

    @Test
    fun `a passport prints Passeport and its last four characters`() {
        doReturn(listOf(document(DocumentType.PASSPORT, Passport(number = "AB 12 34 56"))))
            .whenever(documents).search(10L)

        assertEquals("Passeport •••• 3456", service.identity(10L))
    }

    @Test
    fun `a mandate without an identity document prints nothing`() {
        doReturn(listOf(document(DocumentType.PAY_SLIP, PaySlipData(netSalary = java.math.BigDecimal("400000")))))
            .whenever(documents).search(10L)

        assertNull(service.identity(10L))
    }

    @Test
    fun `an identity document that is not extracted is ignored`() {
        doReturn(
            listOf(
                document(
                    DocumentType.NATIONAL_ID,
                    NationalId(number = "123456789"),
                    status = DocumentStatus.UPLOADED,
                ),
            ),
        ).whenever(documents).search(10L)

        assertNull(service.identity(10L))
    }

    @Test
    fun `an identity without a number prints nothing`() {
        doReturn(listOf(document(DocumentType.NATIONAL_ID, NationalId(number = null))))
            .whenever(documents).search(10L)

        assertNull(service.identity(10L))
    }

    @Test
    fun `a number shorter than four characters prints no partial number`() {
        doReturn(listOf(document(DocumentType.NATIONAL_ID, NationalId(number = "123"))))
            .whenever(documents).search(10L)

        assertNull(service.identity(10L))
    }

    @Test
    fun `the newest extracted identity with a number wins`() {
        doReturn(
            listOf(
                document(DocumentType.NATIONAL_ID, NationalId(number = "123456789"), id = 2L),
                document(DocumentType.PASSPORT, Passport(number = "AB123456"), id = 1L),
            ),
        ).whenever(documents).search(10L)

        assertEquals("CNI •••• 6789", service.identity(10L))
    }

    @Test
    fun `a malformed identity payload prints nothing`() {
        doReturn(listOf(document(DocumentType.NATIONAL_ID, rawData = "{not-json")))
            .whenever(documents).search(10L)

        assertNull(service.identity(10L))
    }

    @Test
    fun `the full number never leaves the service`() {
        doReturn(listOf(document(DocumentType.NATIONAL_ID, NationalId(number = "123456789"))))
            .whenever(documents).search(10L)

        val identity = service.identity(10L)

        assertEquals("CNI •••• 6789", identity)
        assertFalse(identity!!.contains("123456789"))
    }
}
