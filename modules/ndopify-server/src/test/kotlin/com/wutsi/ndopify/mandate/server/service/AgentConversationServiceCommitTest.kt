package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
import com.wutsi.ndopify.mandate.server.dao.AgentConversationRepository
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.context.jdbc.Sql
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW
import org.springframework.transaction.support.TransactionTemplate
import kotlin.test.Test
import kotlin.test.assertEquals

@Sql(scripts = ["/db/test/clean.sql", "/db/test/mandate/AcceptAssignmentEndpoint.sql"])
class AgentConversationServiceCommitTest : TenantAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var service: AgentConversationService

    @Autowired
    private lateinit var dao: AgentConversationRepository

    @Autowired
    private lateinit var transactionManager: PlatformTransactionManager

    @Test
    fun `the conversation is committed before the e-mail is sent`() {
        val outer = TransactionTemplate(transactionManager)
        val other = TransactionTemplate(transactionManager).apply { propagationBehavior = PROPAGATION_REQUIRES_NEW }

        outer.executeWithoutResult {
            val conversation = service.of(20L, 1L)

            assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1", conversation.subject)
            // The caller's transaction is still open: only a row committed by of() is readable from another one
            assertEquals(
                "Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1",
                other.execute { dao.findByAgentIdAndMandateId(20L, 1L)?.subject },
            )
        }
    }

    @Test
    fun `the captured root is committed independently of the caller`() {
        service.of(20L, 1L)
        val outer = TransactionTemplate(transactionManager)
        val other = TransactionTemplate(transactionManager).apply { propagationBehavior = PROPAGATION_REQUIRES_NEW }

        outer.executeWithoutResult {
            service.recordRoot(20L, 1L, "0101-abc@email.amazonses.com")

            assertEquals(
                "0101-abc@email.amazonses.com",
                other.execute { dao.findByAgentIdAndMandateId(20L, 1L)?.messageId },
            )
        }
    }
}
