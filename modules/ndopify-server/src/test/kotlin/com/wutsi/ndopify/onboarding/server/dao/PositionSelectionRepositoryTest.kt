package com.wutsi.ndopify.onboarding.server.dao

import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
import com.wutsi.ndopify.onboarding.server.domain.PositionSelectionEntity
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
class PositionSelectionRepositoryTest : TenantAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var dao: PositionSelectionRepository

    @Autowired
    private lateinit var transactionTemplate: TransactionTemplate

    @AfterTest
    fun cleanup() {
        TenantContext.remove()
    }

    @Test
    fun `AC8 - a pending selection round-trips for its tenant and agent and only one row is allowed per agent`() {
        TenantContext.set(TENANT_ID)
        transactionTemplate.execute {
            dao.save(PositionSelectionEntity(agentId = 20, listingId = 100))
        }

        val row = transactionTemplate.execute { dao.findByAgentId(20) }

        assertEquals(20L, row?.agentId)
        assertEquals(100L, row?.listingId)
        assertEquals(TENANT_ID, row?.tenantId)
        assertEquals(0L, row?.version)

        assertFailsWith<DataIntegrityViolationException> {
            transactionTemplate.execute {
                dao.save(PositionSelectionEntity(agentId = 20, listingId = 100))
            }
        }
    }

    @Test
    fun `AC12 - another tenant's selection is never visible under tenant 1`() {
        TenantContext.set(2L)
        transactionTemplate.execute {
            dao.save(PositionSelectionEntity(agentId = 90, listingId = 900))
        }

        TenantContext.set(TENANT_ID)

        assertNull(transactionTemplate.execute { dao.findByAgentId(90) })
        assertNull(transactionTemplate.execute { dao.findByAgentId(20) })
    }
}
