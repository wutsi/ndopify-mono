package com.wutsi.ndopify.mandate.server.dao

import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
import com.wutsi.ndopify.mandate.server.domain.AgentConversationEntity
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

@Sql(scripts = ["/db/test/clean.sql", "/db/test/mandate/AcceptAssignmentEndpoint.sql"])
class AgentConversationRepositoryTest : TenantAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var dao: AgentConversationRepository

    @Autowired
    private lateinit var transactionTemplate: TransactionTemplate

    @AfterTest
    fun cleanup() {
        TenantContext.remove()
    }

    @Test
    fun `the pair is found by agent and mandate`() {
        TenantContext.set(TENANT_ID)
        transactionTemplate.execute {
            dao.save(AgentConversationEntity(agentId = 20, mandateId = 1, subject = "Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1"))
        }

        val row = transactionTemplate.execute { dao.findByAgentIdAndMandateId(20, 1) }

        assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1", row?.subject)
    }

    @Test
    fun `the root id is written once`() {
        TenantContext.set(TENANT_ID)
        transactionTemplate.execute {
            dao.save(AgentConversationEntity(agentId = 20, mandateId = 1, subject = "s"))
        }

        val written = transactionTemplate.execute { dao.markMessageId(20, 1, "0101-abc@email.amazonses.com") }
        val again = transactionTemplate.execute { dao.markMessageId(20, 1, "0101-def@email.amazonses.com") }

        assertEquals(1, written)
        assertEquals(0, again)
        assertEquals(
            "0101-abc@email.amazonses.com",
            transactionTemplate.execute { dao.findByAgentIdAndMandateId(20, 1)?.messageId },
        )
    }

    @Test
    fun `another tenant's conversation is never read nor written`() {
        TenantContext.set(2L)
        transactionTemplate.execute {
            dao.save(AgentConversationEntity(agentId = 90, mandateId = 9, subject = "s"))
        }

        TenantContext.set(TENANT_ID)

        assertNull(transactionTemplate.execute { dao.findByAgentIdAndMandateId(90, 9) })
        assertEquals(0, transactionTemplate.execute { dao.markMessageId(90, 9, "0101-abc@email.amazonses.com") })
    }

    @Test
    fun `one row per agent and mandate`() {
        TenantContext.set(TENANT_ID)
        transactionTemplate.execute {
            dao.save(AgentConversationEntity(agentId = 20, mandateId = 1, subject = "s"))
        }

        assertFailsWith<DataIntegrityViolationException> {
            transactionTemplate.execute {
                dao.save(AgentConversationEntity(agentId = 20, mandateId = 1, subject = "other"))
            }
        }
    }
}
