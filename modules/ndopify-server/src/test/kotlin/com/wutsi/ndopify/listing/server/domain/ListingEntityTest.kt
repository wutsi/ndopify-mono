package com.wutsi.ndopify.listing.server.domain

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ListingEntityTest {
    private val draft = ListingEntity(id = 1L, agent = AgentEntity(id = 20L), status = ListingStatus.DRAFT)

    @Test
    fun `AC5 - a draft stays open to its agent on every mandate status but closed and cancelled`() {
        val open = MandateStatus.entries.filter {
            draft.copy(mandate = MandateEntity(status = it)).isOpenDraftOf(20L)
        }
        assertEquals(MandateStatus.entries - setOf(MandateStatus.CLOSED, MandateStatus.CANCELLED), open)
    }

    @Test
    fun `another agent's draft and a published listing are not open drafts`() {
        assertFalse(draft.isOpenDraftOf(21L))
        assertFalse(draft.copy(status = ListingStatus.PUBLISHED).isOpenDraftOf(20L))
    }
}
