package com.wutsi.ndopify.offer.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.dto.DocumentField
import com.wutsi.ndopify.mandate.dto.DocumentType
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.offer.dto.OfferDocument
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.dao.OfferSignatureRepository
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.domain.OfferSignatureEntity
import com.wutsi.ndopify.offer.server.mail.OfferFinalMailet
import com.wutsi.ndopify.platform.mail.EmailAttachment
import com.wutsi.ndopify.platform.storage.StorageService
import com.wutsi.ndopify.platform.storage.StorageServiceProvider
import com.wutsi.ndopify.platform.storage.StoredObject
import com.wutsi.ndopify.refdata.dto.StorageType
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantService
import com.wutsi.ndopify.util.jpa.JsonHelper
import org.apache.commons.codec.digest.DigestUtils
import org.springframework.data.domain.PageRequest
import tools.jackson.databind.json.JsonMapper
import java.io.InputStream
import java.io.OutputStream
import java.net.URL
import java.time.Clock
import java.time.Instant
import java.util.Date
import java.util.Optional
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OfferFinalPdfServiceTest {
    /** Keeps the files in memory, by path (as `SignedContractServiceTest`'s). */
    private class FakeStorage : StorageService {
        val files = mutableMapOf<String, ByteArray>()
        val contentTypes = mutableMapOf<String, String?>()

        override fun type() = StorageType.LOCAL

        override fun store(path: String, content: InputStream, contentType: String?) {
            files[path] = content.readBytes()
            contentTypes[path] = contentType
        }

        override fun get(path: String, os: OutputStream) {
            os.write(files[path]!!)
        }

        override fun generatePresignedUrl(path: String, expirationInSeconds: Int) = publicUrl(path)

        override fun metadata(path: String) =
            files[path]?.let { StoredObject(contentTypes[path], it.size.toLong()) }

        override fun readPrefix(path: String, maxBytes: Int) =
            files[path]?.take(maxBytes)?.toByteArray() ?: ByteArray(0)

        override fun delete(path: String) {
            files.remove(path)
            contentTypes.remove(path)
        }

        override fun publicUrl(path: String) = URL("https://s.com/$path")
    }

    private val offerDao = mock<OfferRepository>()
    private val signatureDao = mock<OfferSignatureRepository>()
    private val recordService = mock<OfferFinalPdfRecordService>()
    private val tenantService = mock<TenantService>()
    private val labels = mock<OfferFinalPdfLabels>()
    private val identityService = mock<OfferPartyIdentityService>()
    private val renderer = mock<OfferFinalPdfRenderer>()
    private val mailet = mock<OfferFinalMailet>()
    private val storageProvider = mock<StorageServiceProvider>()
    private val clock = mock<Clock>()
    private val json = JsonHelper(JsonMapper.builder().build())
    private val storage = FakeStorage()

    private val service = OfferFinalPdfService(
        offerDao, signatureDao, recordService, tenantService, labels, identityService, renderer, mailet,
        storageProvider, json, clock, delayMinutes = 10, windowDays = 7,
    )

    private val tenant = TenantEntity(id = 1L, name = "Ndopify", currencyCode = "XAF")
    private val pdf = "%PDF-final".toByteArray()
    private val now = Date.from(Instant.parse("2026-12-20T00:00:00Z")).time

    private val buyer = OfferSignatureEntity(
        id = 1L, offerId = 12L, role = OfferSignatureRole.BUYER, decision = OfferSignatureDecision.SIGNED,
        legalName = "Sandrine Eboa", legalEmail = "buyer@example.com", signatureHash = "b".repeat(64),
    )
    private val owner = OfferSignatureEntity(
        id = 2L, offerId = 12L, role = OfferSignatureRole.OWNER, decision = OfferSignatureDecision.SIGNED,
        legalName = "Proprietaire Secret", legalEmail = "owner@example.com", signatureHash = "a".repeat(64),
    )
    private val offer = OfferEntity(
        id = 12L,
        tenantId = 1L,
        number = "OFF-2026-000042",
        mandate = MandateEntity(id = 10L),
        listing = ListingEntity(id = 101L, mandate = MandateEntity(id = 20L)),
    )

    private val view = mock<OfferFinalPdfView>()

    /** Stubs the happy path of an owner-answered offer 12 with the given signatures. */
    private fun stubAnswered(
        offer: OfferEntity = this.offer,
        signatures: List<OfferSignatureEntity> = listOf(buyer, owner),
    ) {
        doReturn(Optional.of(offer)).whenever(offerDao).findById(offer.id!!)
        doReturn(signatures).whenever(signatureDao).findByOfferIdOrderByDecidedAtAsc(offer.id!!)
        doReturn(tenant).whenever(tenantService).findById(1L)
        doReturn("CNI •••• 6789").whenever(identityService).identity(10L)
        doReturn("Passeport •••• 1234").whenever(identityService).identity(20L)
        doReturn(view).whenever(labels).view(any(), any(), any(), any(), any(), any(), any(), any())
        doReturn(pdf).whenever(renderer).render(any())
        doReturn(storage).whenever(storageProvider).get()
        doReturn(true).whenever(recordService).record(any(), any(), any(), any())
        doReturn(now).whenever(clock).millis()
    }

    @Test
    fun `stores, records and e-mails both customers`() {
        stubAnswered()

        val path = service.generate(12L)

        assertNotNull(path)
        assertTrue(Regex("offer/12/OFF-2026-000042-[0-9a-f]{32}\\.pdf").matches(path), path)
        assertContentEquals(pdf, storage.files[path])
        assertEquals("application/pdf", storage.contentTypes[path])

        val recordedPath = argumentCaptor<String>()
        val recordedHash = argumentCaptor<String>()
        verify(recordService).record(eq(12L), recordedPath.capture(), recordedHash.capture(), any())
        assertEquals(path, recordedPath.firstValue)
        assertEquals(DigestUtils.sha256Hex(pdf), recordedHash.firstValue)

        val attachments = argumentCaptor<EmailAttachment>()
        verify(mailet, times(2)).send(any(), any(), any(), any(), attachments.capture())
        assertEquals("offre-OFF-2026-000042.pdf", attachments.firstValue.name)
        assertEquals("application/pdf", attachments.firstValue.contentType)
        assertContentEquals(pdf, attachments.firstValue.content)
    }

    @Test
    fun `reads each party's identity from its own mandate`() {
        stubAnswered()

        service.generate(12L)

        verify(identityService).identity(10L)
        verify(identityService).identity(20L)
        verify(labels).view(
            any(), any(), any(), any(), any(), any(),
            eq("CNI •••• 6789"), eq("Passeport •••• 1234"),
        )
    }

    @Test
    fun `the same PDF for both`() {
        stubAnswered()

        service.generate(12L)

        val attachments = argumentCaptor<EmailAttachment>()
        verify(mailet, times(2)).send(any(), any(), any(), any(), attachments.capture())
        assertEquals(attachments.firstValue.name, attachments.allValues[1].name)
        assertContentEquals(attachments.firstValue.content, attachments.allValues[1].content)
    }

    @Test
    fun `the frozen snapshot's documents are printed, not the live ones`() {
        val documents = listOf(
            OfferDocument(
                type = DocumentType.PAY_SLIP,
                fields = listOf(DocumentField("netSalary", "450000")),
            ),
        )
        stubAnswered(offer = offer.copy(snapshot = OfferSnapshot(documents).write(json)))

        service.generate(12L)

        val captured = argumentCaptor<List<OfferDocument>>()
        verify(labels).view(any(), any(), any(), any(), any(), captured.capture(), any(), any())
        assertEquals(documents, captured.firstValue)
    }

    @Test
    fun `a buyer-only offer generates nothing`() {
        stubAnswered(signatures = listOf(buyer))

        assertNull(service.generate(12L))
        verify(renderer, never()).render(any())
        verify(mailet, never()).send(any(), any(), any(), any(), any())
        verify(recordService, never()).record(any(), any(), any(), any())
        assertTrue(storage.files.isEmpty())
    }

    @Test
    fun `a run that loses the record sends nothing`() {
        stubAnswered()
        doReturn(false).whenever(recordService).record(any(), any(), any(), any())

        assertNull(service.generate(12L))
        verify(mailet, never()).send(any(), any(), any(), any(), any())
        assertTrue(storage.files.isEmpty(), "the losing run removes its own object: exactly one copy is stored")
    }

    @Test
    fun `an owner without an e-mail still sends to the buyer`() {
        stubAnswered(signatures = listOf(buyer, owner.copy(legalEmail = "")))

        assertNotNull(service.generate(12L))
        verify(mailet).send(any(), eq(buyer), eq(OfferSignatureRole.BUYER), any(), any())
        verify(mailet, never()).send(any(), eq(owner), eq(OfferSignatureRole.OWNER), any(), any())
    }

    @Test
    fun `the same address gets one e-mail`() {
        val sameOwner = owner.copy(legalEmail = " BUYER@example.com ")
        stubAnswered(signatures = listOf(buyer, sameOwner))

        assertNotNull(service.generate(12L))
        verify(mailet, times(1)).send(any(), any(), any(), any(), any())
    }

    @Test
    fun `a failing mail doesn't undo the record and doesn't stop the other customer`() {
        stubAnswered()
        doAnswer { invocation ->
            if (invocation.getArgument<OfferSignatureRole>(2) == OfferSignatureRole.BUYER) {
                throw IllegalStateException("smtp down")
            }
            Unit
        }.whenever(mailet).send(any(), any(), any(), any(), any())

        val path = service.generate(12L)

        assertNotNull(path)
        verify(recordService).record(any(), any(), any(), any())
        verify(mailet).send(any(), eq(owner), eq(OfferSignatureRole.OWNER), any(), any())
    }

    @Test
    fun `an answered offer generates whatever its later status`() {
        stubAnswered(offer = offer.copy(status = OfferStatus.CLOSED_BY_ACCEPTANCE))

        assertNotNull(service.generate(12L))
        verify(mailet, times(2)).send(any(), any(), any(), any(), any())
    }

    @Test
    fun `a relayed refusal is generated`() {
        val relayed = owner.copy(decision = OfferSignatureDecision.REFUSED, signatureHash = null, relayed = true)
        stubAnswered(signatures = listOf(buyer, relayed))

        assertNotNull(service.generate(12L))
        verify(mailet, times(2)).send(any(), any(), any(), any(), any())
    }

    @Test
    fun `an unknown offer generates nothing`() {
        doReturn(Optional.empty<OfferEntity>()).whenever(offerDao).findById(99L)

        assertNull(service.generate(99L))
        verify(renderer, never()).render(any())
    }

    @Test
    fun `generateMissing selects the window`() {
        val second = offer.copy(id = 13L, number = "OFF-2026-000043")
        doReturn(now).whenever(clock).millis()
        doReturn(listOf(12L, 13L)).whenever(signatureDao)
            .findOfferIdsWithoutFinalPdf(eq(OfferSignatureRole.OWNER), any(), any(), any())
        stubAnswered()
        stubAnswered(offer = second)

        assertEquals(2, service.generateMissing())

        verify(signatureDao).findOfferIdsWithoutFinalPdf(
            eq(OfferSignatureRole.OWNER),
            eq(Date(now - 7 * 86_400_000L)),
            eq(Date(now - 10 * 60_000L)),
            eq(PageRequest.of(0, 100)),
        )
    }

    @Test
    fun `one failing offer doesn't stop the others`() {
        val second = offer.copy(id = 13L, number = "OFF-2026-000043")
        doReturn(now).whenever(clock).millis()
        doReturn(listOf(12L, 13L)).whenever(signatureDao)
            .findOfferIdsWithoutFinalPdf(any(), any(), any(), any())
        doThrow(IllegalStateException("boom")).whenever(offerDao).findById(12L)
        stubAnswered(offer = second)

        assertEquals(1, service.generateMissing())
    }
}
