package com.wutsi.ndopify.onboarding.server.conversation

import com.wutsi.ndopify.mandate.dto.MandateStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class MandateListRulesTest {
    @Test
    fun `AC2 - the open statuses are the four active mandate statuses`() {
        assertEquals(
            setOf(
                MandateStatus.ASSIGNED,
                MandateStatus.PENDING_APPROVAL,
                MandateStatus.APPROVED,
                MandateStatus.UNDER_OFFER,
            ),
            MandateListRules.ACTIVE,
        )
        assertEquals(4, MandateListRules.ACTIVE.size)
        for (status in listOf(
            MandateStatus.CLOSED,
            MandateStatus.CANCELLED,
            MandateStatus.PENDING_CONFIRMATION,
            MandateStatus.PENDING_ASSIGNMENT,
            MandateStatus.MANUAL_ASSIGNMENT,
            MandateStatus.UNKNOWN,
        )) {
            assertFalse(MandateListRules.ACTIVE.contains(status), "$status is not open")
        }
    }

    @Test
    fun `AC4 and AC5 - the page size is five and pages clamp to the current last page`() {
        assertEquals(5, MandateListRules.PAGE_SIZE)
        assertEquals(0, MandateListRules.pageCount(0))
        assertEquals(1, MandateListRules.pageCount(1))
        assertEquals(1, MandateListRules.pageCount(5))
        assertEquals(2, MandateListRules.pageCount(6))
        assertEquals(3, MandateListRules.pageCount(11))
        assertEquals(2, MandateListRules.clampPage(2, 6))
        assertEquals(2, MandateListRules.clampPage(3, 6))
        assertEquals(1, MandateListRules.clampPage(0, 7))
        assertEquals(1, MandateListRules.clampPage(2, 0))
    }
}
