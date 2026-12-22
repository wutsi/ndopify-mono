package com.wutsi.ndopify.onboarding.server.dao

import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
import com.wutsi.ndopify.onboarding.server.domain.PhotoSelectionEntity
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.test.context.jdbc.Sql
import org.springframework.transaction.support.TransactionTemplate
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

@Sql(scripts = ["/db/test/clean.sql", "/db/test/onboarding/PositionSelectionRepository.sql"])
class PhotoSelectionRepositoryTest : TenantAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var dao: PhotoSelectionRepository

    @Autowired
    private lateinit var transactionTemplate: TransactionTemplate

    @AfterTest
    fun cleanup() {
        TenantContext.remove()
    }

    @Test
    fun `AC5 - a pending photo selection round-trips its listing, acknowledgement id and batch count for its tenant and agent, and only one row is allowed per agent`() {
        TenantContext.set(TENANT_ID)
        transactionTemplate.execute {
            dao.save(
                PhotoSelectionEntity(
                    agentId = 20,
                    listingId = 100,
                    photoAckMessageId = 9000L,
                    photoAckCount = 2,
                ),
            )
        }

        val row = transactionTemplate.execute { dao.findByAgentId(20) }

        assertEquals(20L, row?.agentId)
        assertEquals(100L, row?.listingId)
        assertEquals(9000L, row?.photoAckMessageId)
        assertEquals(2, row?.photoAckCount)
        assertEquals(TENANT_ID, row?.tenantId)
        assertEquals(0L, row?.version)

        assertFailsWith<DataIntegrityViolationException> {
            transactionTemplate.execute {
                dao.save(PhotoSelectionEntity(agentId = 20, listingId = 100))
            }
        }
    }

    @Test
    fun `AC2 - a pending photo selection round-trips its refused count, 0 by default`() {
        TenantContext.set(TENANT_ID)
        transactionTemplate.execute {
            dao.save(PhotoSelectionEntity(agentId = 20, listingId = 100))
        }

        val initial = transactionTemplate.execute { dao.findByAgentId(20) }
        assertEquals(0, initial?.photoRefusedCount)

        transactionTemplate.execute {
            dao.save(initial!!.copy(photoRefusedCount = 5))
        }

        val updated = transactionTemplate.execute { dao.findByAgentId(20) }
        assertEquals(5, updated?.photoRefusedCount)
    }

    @Test
    fun `AC10 - another tenant's photo selection is never visible under tenant 1`() {
        TenantContext.set(2L)
        transactionTemplate.execute {
            dao.save(PhotoSelectionEntity(agentId = 90, listingId = 900))
        }

        TenantContext.set(TENANT_ID)

        assertNull(transactionTemplate.execute { dao.findByAgentId(90) })
        assertNull(transactionTemplate.execute { dao.findByAgentId(20) })
    }
}
