package com.wutsi.ndopify.offer.server.job

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.BaseEndpointIntegrationTest
import com.wutsi.ndopify.offer.server.domain.OfferSignatureEntity
import com.wutsi.ndopify.offer.server.mail.OfferFinalMailet
import com.wutsi.ndopify.offer.server.service.OfferFinalPdfRenderer
import com.wutsi.ndopify.offer.server.service.OfferFinalPdfService
import com.wutsi.ndopify.platform.storage.StorageServiceProvider
import com.wutsi.ndopify.platform.storage.local.StorageServiceLocal
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.junit.jupiter.api.io.TempDir
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.jdbc.Sql
import java.io.File
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * The final PDFs a lost listener run did not generate, caught up per tenant into a local storage of a temporary
 * directory. Fixture (`OfferFinalPdfJob.sql`): 6001 approved and 6002 refused 2h ago (generated), 6003 answered
 * 5 min ago (inside the delay), 6004 answered 10 days ago (outside the window), 6005 already recorded, 6006
 * buyer-only, 6008 buyer-refused, 6007 tenant 2 approved 2h ago.
 */
@Sql(
    value = [
        "/db/test/clean.sql",
        "/db/test/offer/OfferEndpoint.sql",
        "/db/test/offer/OfferFinalPdfJob.sql",
    ],
)
class GenerateOfferFinalPdfJobTest : BaseEndpointIntegrationTest() {
    @Autowired
    private lateinit var jobs: OfferJobs

    @Autowired
    private lateinit var service: OfferFinalPdfService

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @MockitoBean
    private lateinit var storageProvider: StorageServiceProvider

    @MockitoBean
    private lateinit var renderer: OfferFinalPdfRenderer

    @MockitoBean
    private lateinit var mailet: OfferFinalMailet

    @TempDir
    lateinit var dir: File

    private lateinit var storage: StorageServiceLocal

    @BeforeTest
    fun setUpStorage() {
        storage = StorageServiceLocal(dir.absolutePath, "/storage", 8080)
        doReturn(storage).whenever(storageProvider).get()
        doReturn("%PDF".toByteArray()).whenever(renderer).render(any())
    }

    @Test
    fun `generates the missing copies of each tenant`() {
        jobs.finalPdf()

        val paths = paths()
        listOf(6001L, 6002L, 6007L).forEach { id ->
            assertNotNull(paths[id], "offer $id generated")
            assertNotNull(storage.metadata(paths[id]!!), "offer $id stored")
        }
        assertNull(paths[6003L], "inside the delay")
        assertNull(paths[6004L], "outside the window")
        assertNull(paths[6006L], "buyer-only")
        assertNull(paths[6008L], "buyer-refused")
        assertEquals("offer/6005/already.pdf", paths[6005L], "already recorded, unchanged")

        // One e-mail per customer of each generated offer: 3 offers × 2
        val recipients = argumentCaptor<OfferSignatureEntity>()
        verify(mailet, times(6)).send(any(), recipients.capture(), any(), any(), any())
        assertEquals(
            setOf(
                "buyer6001@example.com", "owner6001@example.com",
                "buyer6002@example.com", "owner6002@example.com",
                "buyer6007@example.com", "owner6007@example.com",
            ),
            recipients.allValues.map { it.legalEmail }.toSet(),
        )
    }

    @Test
    fun `nothing left on the next run`() {
        jobs.finalPdf()
        val paths = paths()
        val stored = storedFiles()

        jobs.finalPdf()

        assertEquals(paths, paths())
        assertEquals(stored, storedFiles())
        verify(mailet, times(6)).send(any(), any(), any(), any(), any())
    }

    @Test
    fun `another tenant's offer is left alone`() {
        TenantContext.set(1L)
        try {
            service.generateMissing()
        } finally {
            TenantContext.remove()
        }

        val paths = paths()
        assertNotNull(paths[6001L])
        assertNull(paths[6007L], "tenant 2's offer untouched by tenant 1's run")
    }

    @Test
    fun `a buyer-only or refused-by-buyer offer is left alone`() {
        jobs.finalPdf()

        assertNull(paths()[6006L])
        assertNull(paths()[6008L])
    }

    @Test
    fun `two concurrent runs send one copy`() {
        // Both runs are inside the renderer before either records: exactly one wins the record and sends
        val inside = CountDownLatch(2)
        doAnswer {
            inside.countDown()
            inside.await(10, TimeUnit.SECONDS)
            "%PDF".toByteArray()
        }.whenever(renderer).render(any())

        val results = Collections.synchronizedList(mutableListOf<String?>())
        val threads = (1..2).map {
            Thread {
                TenantContext.set(1L)
                try {
                    results.add(service.generate(6001L))
                } finally {
                    TenantContext.remove()
                }
            }
        }
        threads.forEach { it.start() }
        threads.forEach { it.join(30_000) }

        assertEquals(1, results.count { it != null })
        assertEquals(1, storedFiles().count { it.name.startsWith("OFF-2026-000201-") })
        verify(mailet, times(2)).send(any(), any(), any(), any(), any())
    }

    @Test
    fun `a mail failure leaves the copy recorded`() {
        doThrow(IllegalStateException("smtp down")).whenever(mailet).send(any(), any(), any(), any(), any())

        jobs.finalPdf() // Does not fail

        assertNotNull(paths()[6001L])
        assertNotNull(storage.metadata(paths()[6001L]!!))
    }

    // Read with SQL rather than the repository, whose queries are filtered by the tenant
    private fun paths(): Map<Long, String?> =
        jdbc.queryForList("SELECT id, final_pdf_path FROM T_OFFER WHERE id >= 6000 ORDER BY id").associate { row ->
            (row["id"] as Number).toLong() to row["final_pdf_path"] as String?
        }

    private fun storedFiles(): List<File> =
        dir.walkTopDown().filter { it.isFile }.toList()
}
