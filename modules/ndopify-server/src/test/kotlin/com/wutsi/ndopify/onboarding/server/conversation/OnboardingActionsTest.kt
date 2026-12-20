package com.wutsi.ndopify.onboarding.server.conversation

import com.wutsi.ndopify.listing.dto.ListingType
import kotlin.test.Test
import kotlin.test.assertEquals

class OnboardingActionsTest {
    @Test
    fun `AC1 - transaction actions send the listing type`() {
        assertEquals("transaction:RENTAL", OnboardingActions.transaction(ListingType.RENTAL))
        assertEquals("transaction:SALE", OnboardingActions.transaction(ListingType.SALE))
    }

    @Test
    fun `AC2 - draft lifecycle actions are plain strings`() {
        assertEquals("resume", OnboardingActions.RESUME)
        assertEquals("restart", OnboardingActions.RESTART)
        assertEquals("cancel", OnboardingActions.CANCEL)
    }

    @Test
    fun `AC3 - sale and transaction edits use their stable keys`() {
        assertEquals("edit:transaction", OnboardingActions.edit(OnboardingEdit.TRANSACTION))
        assertEquals("edit:sale-price", OnboardingActions.edit(OnboardingEdit.SALE_PRICE))
    }
}
