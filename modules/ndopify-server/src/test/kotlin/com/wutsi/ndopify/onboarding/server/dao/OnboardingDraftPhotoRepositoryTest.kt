package com.wutsi.ndopify.onboarding.server.dao

import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftPhotoEntity
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.context.jdbc.Sql
import org.springframework.transaction.support.TransactionTemplate
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Sql(scripts = ["/db/test/clean.sql", "/db/test/onboarding/OnboardingDraftPhotoRepository.sql"])
class OnboardingDraftPhotoRepositoryTest : TenantAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var dao: OnboardingDraftPhotoRepository

    @Autowired
    private lateinit var transactionTemplate: TransactionTemplate

    @AfterTest
    fun cleanup() {
        TenantContext.remove()
    }

    @Test
    fun `AC2 - draft photos are stored and read back in order for their draft`() {
        TenantContext.set(TENANT_ID)
        transactionTemplate.execute {
            dao.save(photo(10L, "onboarding/drafts/10/first.jpg", "image/jpeg", 100L))
            dao.save(photo(10L, "onboarding/drafts/10/second.png", "image/png", 200L))
            dao.save(photo(10L, "onboarding/drafts/10/third.webp", "image/webp", 300L))
        }

        val rows = assertNotNull(transactionTemplate.execute { dao.findByDraftIdOrderById(10L) })

        assertEquals(
            listOf(
                "onboarding/drafts/10/first.jpg",
                "onboarding/drafts/10/second.png",
                "onboarding/drafts/10/third.webp",
            ),
            rows.map { it.path },
        )
        assertEquals(listOf("image/jpeg", "image/png", "image/webp"), rows.map { it.mimeType })
        assertEquals(listOf(100L, 200L, 300L), rows.map { it.sizeBytes })
        assertTrue(rows.all { it.id != null && it.draftId == 10L && it.tenantId == TENANT_ID })
        assertEquals(3L, transactionTemplate.execute { dao.countByDraftId(10L) })

        transactionTemplate.execute { dao.deleteByDraftId(10L) }

        assertEquals(0L, transactionTemplate.execute { dao.countByDraftId(10L) })
        assertTrue(transactionTemplate.execute { dao.findByDraftIdOrderById(10L) }.orEmpty().isEmpty())
    }

    @Test
    fun `AC6 - another tenant's draft photos are never visible and another draft's rows never leak`() {
        TenantContext.set(TENANT_ID)
        transactionTemplate.execute {
            dao.save(photo(10L, "onboarding/drafts/10/first.jpg", "image/jpeg", 100L))
            dao.save(photo(10L, "onboarding/drafts/10/second.png", "image/png", 200L))
            dao.save(photo(11L, "onboarding/drafts/11/other.jpg", "image/jpeg", 300L))
        }
        TenantContext.set(2L)
        transactionTemplate.execute {
            dao.save(photo(90L, "onboarding/drafts/90/foreign.jpg", "image/jpeg", 400L))
            dao.save(photo(90L, "onboarding/drafts/90/foreign2.png", "image/png", 500L))
        }
        assertEquals(2L, transactionTemplate.execute { dao.countByDraftId(90L) })
        assertTrue(transactionTemplate.execute { dao.findByDraftIdOrderById(10L) }.orEmpty().isEmpty())

        TenantContext.set(TENANT_ID)

        assertEquals(2L, transactionTemplate.execute { dao.countByDraftId(10L) })
        val draft11 = checkNotNull(transactionTemplate.execute { dao.findByDraftIdOrderById(11L) })
        assertEquals(listOf("onboarding/drafts/11/other.jpg"), draft11.map { it.path })
        assertTrue(transactionTemplate.execute { dao.findByDraftIdOrderById(90L) }.orEmpty().isEmpty())
        assertEquals(0L, transactionTemplate.execute { dao.countByDraftId(90L) })
        assertTrue(
            transactionTemplate.execute { dao.findByDraftIdOrderById(10L) }.orEmpty()
                .all { it.tenantId == TENANT_ID },
        )
    }

    private fun photo(draftId: Long, path: String, mimeType: String, sizeBytes: Long) = OnboardingDraftPhotoEntity(
        draftId = draftId,
        path = path,
        mimeType = mimeType,
        sizeBytes = sizeBytes,
    )
}
