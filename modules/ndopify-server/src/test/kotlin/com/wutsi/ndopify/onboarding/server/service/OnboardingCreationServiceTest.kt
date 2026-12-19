package com.wutsi.ndopify.onboarding.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.inOrder
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.service.ListingImageService
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftRepository
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftEntity
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftPhotoEntity
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import org.mockito.Mockito.verifyNoInteractions
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date
import java.util.Optional
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class OnboardingCreationServiceTest {
    private val tenant = TenantEntity(
        id = 1L,
        name = "Ndopify",
        countryCode = "CM",
        currencyCode = "XAF",
        currencySymbol = "FCFA",
        locales = listOf("fr-CM"),
        numberFormat = "#,##0",
        monetaryFormat = "#,##0 FCFA",
        dateFormat = "dd MMM yyyy",
        timeFormat = "HH:mm",
        timeZone = "Africa/Douala",
        partnerCentralUrl = "https://npc.example",
    )
    private val agent = AgentEntity(
        id = 7L,
        cityId = 10L,
        party = PartyEntity(id = 70L, kycStatus = KycStatus.VERIFIED),
    )
    private val clock: Clock = Clock.fixed(Instant.parse("2026-12-18T10:00:00Z"), ZoneOffset.UTC)

    private val draftDao = mock<OnboardingDraftRepository>()
    private val photoService = mock<OnboardingPhotoService>()
    private val listingImageService = mock<ListingImageService>()
    private val creationTransaction = mock<OnboardingCreationTransaction>()
    private val service = OnboardingCreationService(
        draftDao,
        photoService,
        listingImageService,
        creationTransaction,
    )

    private val photos = listOf(
        OnboardingDraftPhotoEntity(
            id = 1L,
            draftId = DRAFT_ID,
            path = "onboarding/drafts/$DRAFT_ID/first.png",
            mimeType = "image/png",
            sizeBytes = 3,
        ),
        OnboardingDraftPhotoEntity(
            id = 2L,
            draftId = DRAFT_ID,
            path = "onboarding/drafts/$DRAFT_ID/second.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 4,
        ),
    )
    private val stored = photos.map { ListingImageService.StoredImage(it.path, it.mimeType) }
    private val prepared = listOf(
        ListingImageService.PreparedImage(
            photos[0].path,
            "listings/onboarded/first.png",
            "https://cdn.example.com/listings/onboarded/first.png",
            "image/png",
        ),
        ListingImageService.PreparedImage(
            photos[1].path,
            "listings/onboarded/second.jpg",
            "https://cdn.example.com/listings/onboarded/second.jpg",
            "image/jpeg",
        ),
    )
    private val created = OnboardingCreationService.Created(
        customer = CustomerEntity(id = 5L),
        mandate = MandateEntity(id = 9L),
        listing = ListingEntity(id = 11L),
    )

    @Test
    fun `AC5 - create prepares copies before the transaction, deletes temporary draft files after commit and returns the created set`() {
        doReturn(Optional.of(draft())).whenever(draftDao).findById(DRAFT_ID)
        doReturn(photos).whenever(photoService).list(DRAFT_ID)
        doReturn(prepared).whenever(listingImageService).prepareForOnboarded(stored)
        doReturn(created).whenever(creationTransaction).create(agent, tenant, DRAFT_ID, "TELEGRAM", prepared)

        val result = service.create(agent, tenant, DRAFT_ID, "TELEGRAM")

        assertEquals(created, result)
        val order = inOrder(draftDao, photoService, listingImageService, creationTransaction)
        order.verify(draftDao).findById(DRAFT_ID)
        order.verify(photoService).list(DRAFT_ID)
        order.verify(listingImageService).prepareForOnboarded(stored)
        order.verify(creationTransaction).create(agent, tenant, DRAFT_ID, "TELEGRAM", prepared)
        order.verify(photoService).deleteStored(listOf(photos[0].path, photos[1].path))
        verify(listingImageService, never()).discardPrepared(any())
    }

    @Test
    fun `AC5 - a transaction failure discards prepared copies and keeps the draft photos`() {
        doReturn(Optional.of(draft())).whenever(draftDao).findById(DRAFT_ID)
        doReturn(photos).whenever(photoService).list(DRAFT_ID)
        doReturn(prepared).whenever(listingImageService).prepareForOnboarded(stored)
        doThrow(IllegalStateException("boom"))
            .whenever(creationTransaction).create(agent, tenant, DRAFT_ID, "TELEGRAM", prepared)

        val exception = assertFailsWith<IllegalStateException> {
            service.create(agent, tenant, DRAFT_ID, "TELEGRAM")
        }

        assertEquals("boom", exception.message)
        verify(listingImageService).discardPrepared(prepared)
        verify(photoService, never()).deleteStored(any())
    }

    @Test
    fun `AC5 - no photos still creates the listing with an empty prepared list`() {
        doReturn(Optional.of(draft())).whenever(draftDao).findById(DRAFT_ID)
        doReturn(emptyList<OnboardingDraftPhotoEntity>()).whenever(photoService).list(DRAFT_ID)
        doReturn(emptyList<ListingImageService.PreparedImage>())
            .whenever(listingImageService).prepareForOnboarded(emptyList())
        doReturn(created)
            .whenever(creationTransaction).create(agent, tenant, DRAFT_ID, "TELEGRAM", emptyList())

        val result = service.create(agent, tenant, DRAFT_ID, "TELEGRAM")

        assertEquals(created, result)
        verify(listingImageService).prepareForOnboarded(emptyList())
        verify(creationTransaction).create(agent, tenant, DRAFT_ID, "TELEGRAM", emptyList())
        verify(photoService).deleteStored(emptyList())
        verify(listingImageService, never()).discardPrepared(any())
    }

    @Test
    fun `AC5 - a draft missing before prepare throws and touches no storage`() {
        doReturn(Optional.empty<OnboardingDraftEntity>()).whenever(draftDao).findById(DRAFT_ID)

        val exception = assertFailsWith<IllegalStateException> {
            service.create(agent, tenant, DRAFT_ID, "TELEGRAM")
        }

        assertEquals("draft already confirmed", exception.message)
        verifyNoInteractions(photoService, listingImageService, creationTransaction)
    }

    private fun draft() = OnboardingDraftEntity(
        id = DRAFT_ID,
        agentId = 7L,
        step = OnboardingStep.RECAP,
        editing = false,
        listingType = ListingType.RENTAL,
        propertyType = PropertyType.APARTMENT,
        cityId = 10L,
        neighborhoodId = 100L,
        rooms = "3",
        bathrooms = 2,
        area = 120,
        price = 150_000L,
        securityDeposit = 2,
        advanceRent = 1,
        leaseTerm = 12,
        availableFrom = LocalDate.of(2027, 1, 15),
        ownerFirstName = "Étienne",
        ownerLastName = "Nkoulou",
        ownerEmail = "etienne.nkoulou@exemple.test",
        ownerWhatsapp = "+237690000042",
        createdAt = Date(0),
        modifiedAt = Date(0),
    )

    companion object {
        private const val DRAFT_ID = 42L
    }
}
