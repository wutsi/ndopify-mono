package com.wutsi.ndopify.onboarding.server.conversation

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OnboardingActionsTest {
    @Test
    fun `AC1 - transaction actions send the listing type`() {
        assertEquals("transaction:RENTAL", OnboardingActions.transaction(ListingType.RENTAL))
        assertEquals("transaction:SALE", OnboardingActions.transaction(ListingType.SALE))
    }

    @Test
    fun `AC6 - category and type actions send their enum names`() {
        assertEquals("category:RESIDENTIAL", OnboardingActions.category(PropertyCategory.RESIDENTIAL))
        assertEquals("category:COMMERCIAL", OnboardingActions.category(PropertyCategory.COMMERCIAL))
        assertEquals("type:APARTMENT", OnboardingActions.type(PropertyType.APARTMENT))
        assertEquals("type:OFFICE", OnboardingActions.type(PropertyType.OFFICE))
        assertEquals("type-back", OnboardingActions.TYPE_BACK)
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

    @Test
    fun `AC4 - position actions are recognised from their tokens including malformed listing choices`() {
        assertTrue(OnboardingActions.isPosition(OnboardingActions.POSITION))
        assertTrue(OnboardingActions.isPosition(OnboardingActions.POSITION_CANCEL))
        assertTrue(OnboardingActions.isPosition(OnboardingActions.positionListing(10L)))
        assertTrue(OnboardingActions.isPosition("position-listing:not-a-number"))
        assertFalse(OnboardingActions.isPosition(OnboardingActions.CANCEL))
        assertFalse(OnboardingActions.isPosition("something-else"))
        assertFalse(OnboardingActions.isPosition(null))
    }
}
