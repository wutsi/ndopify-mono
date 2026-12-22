package com.wutsi.ndopify.onboarding.server.conversation

import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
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
    fun `AC1 - furniture actions carry the furniture type name`() {
        assertEquals("furniture:FULLY_FURNISHED", OnboardingActions.furniture(FurnitureType.FULLY_FURNISHED))
        assertEquals("furniture:UNFURNISHED", OnboardingActions.furniture(FurnitureType.UNFURNISHED))
        assertEquals("furniture:UNKNOWN", OnboardingActions.furniture(FurnitureType.UNKNOWN))
    }

    @Test
    fun `AC2 - amenity actions carry the amenity key and validate is a plain string`() {
        assertEquals("amenity:waterMeter", OnboardingActions.amenity(OnboardingAmenity.WATER_METER))
        assertEquals(
            "amenity:dedicatedElectricityMeter",
            OnboardingActions.amenity(OnboardingAmenity.DEDICATED_ELECTRICITY_METER),
        )
        assertEquals(
            "amenity:trackInaccessibleByCar",
            OnboardingActions.amenity(OnboardingAmenity.TRACK_INACCESSIBLE_BY_CAR),
        )
        for (amenity in OnboardingAmenity.entries) {
            assertEquals("amenity:${amenity.key}", OnboardingActions.amenity(amenity))
        }
        assertEquals("validate", OnboardingActions.VALIDATE)
    }

    @Test
    fun `AC6 - the amenities edit follows facts with its stable key`() {
        assertEquals("edit:amenities", OnboardingActions.edit(OnboardingEdit.AMENITIES))
        assertEquals("amenities", OnboardingEdit.AMENITIES.key)
        val entries = OnboardingEdit.entries
        assertEquals(entries.indexOf(OnboardingEdit.FACTS) + 1, entries.indexOf(OnboardingEdit.AMENITIES))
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

    @Test
    fun `AC4 - photo upload actions are recognised from their tokens including malformed listing choices`() {
        assertEquals("photo-upload", OnboardingActions.PHOTO_UPLOAD)
        assertEquals("photo-upload-cancel", OnboardingActions.PHOTO_UPLOAD_CANCEL)
        assertEquals("photo-upload-listing:123", OnboardingActions.photoUploadListing(123L))
        assertEquals(123L, OnboardingActions.parsePhotoUploadListing(OnboardingActions.photoUploadListing(123L)))
        assertTrue(OnboardingActions.isPhotoUpload(OnboardingActions.PHOTO_UPLOAD))
        assertTrue(OnboardingActions.isPhotoUpload(OnboardingActions.PHOTO_UPLOAD_CANCEL))
        assertTrue(OnboardingActions.isPhotoUpload(OnboardingActions.photoUploadListing(10L)))
        assertTrue(OnboardingActions.isPhotoUpload("photo-upload-listing:not-a-number"))
        assertNull(OnboardingActions.parsePhotoUploadListing(OnboardingActions.PHOTO_UPLOAD))
        assertNull(OnboardingActions.parsePhotoUploadListing(OnboardingActions.PHOTO_UPLOAD_CANCEL))
        assertNull(OnboardingActions.parsePhotoUploadListing("photo-upload-listing:not-a-number"))
        assertNull(OnboardingActions.parsePhotoUploadListing(null))
        assertFalse(OnboardingActions.isPhotoUpload(OnboardingActions.POSITION))
        assertFalse(OnboardingActions.isPhotoUpload(OnboardingActions.positionListing(10L)))
        assertFalse(OnboardingActions.isPhotoUpload(OnboardingActions.CANCEL))
        assertFalse(OnboardingActions.isPhotoUpload("something-else"))
        assertFalse(OnboardingActions.isPhotoUpload(null))
    }

    @Test
    fun `AC4 and AC5 - mandate page actions carry the 1-based page and malformed tokens are recognised`() {
        assertEquals("mandates:2", OnboardingActions.mandatesPage(2))
        assertEquals(2, OnboardingActions.parseMandatesPage("mandates:2"))
        assertNull(OnboardingActions.parseMandatesPage("mandates:0"))
        assertNull(OnboardingActions.parseMandatesPage("mandates:abc"))
        assertNull(OnboardingActions.parseMandatesPage("mandates:"))
        assertNull(OnboardingActions.parseMandatesPage("start"))
        assertTrue(OnboardingActions.isMandates("mandates:2"))
        assertTrue(OnboardingActions.isMandates("mandates:abc"))
        assertFalse(OnboardingActions.isMandates(OnboardingActions.START))
        assertFalse(OnboardingActions.isMandates(null))
    }
}
