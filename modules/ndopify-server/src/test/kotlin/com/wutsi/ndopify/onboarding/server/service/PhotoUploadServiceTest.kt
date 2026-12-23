package com.wutsi.ndopify.onboarding.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.anyOrNull
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.listing.server.dao.ListingRepository
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.service.DraftPhotoUpload
import com.wutsi.ndopify.listing.server.service.ListingImageService
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.onboarding.server.conversation.ChatButton
import com.wutsi.ndopify.onboarding.server.conversation.ChatSpan
import com.wutsi.ndopify.onboarding.server.conversation.IncomingPhoto
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingActions
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.conversation.PhotoAcknowledgement
import com.wutsi.ndopify.onboarding.server.conversation.PhotoReply
import com.wutsi.ndopify.onboarding.server.dao.PhotoSelectionRepository
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftPolicy
import com.wutsi.ndopify.onboarding.server.domain.PhotoSelectionEntity
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.dto.LocationType
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.server.domain.LocationEntity
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.mockito.Mockito.verifyNoInteractions
import java.time.Clock
import java.util.Date
import java.util.Optional
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PhotoUploadServiceTest {
    companion object {
        private const val TENANT_ID = 1L
        private const val AGENT_ID = 20L
        private const val OTHER_AGENT_ID = 30L
        private const val BASTOS_ID = 100L
        private const val BONAPRISO_ID = 200L
        private const val NOW = 1_800_000_000_000L
        private const val HOUR_MS = 3_600_000L
        private const val TTL_HOURS = 48
        private val RENTER_IDENTITY =
            "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois"
        private val RENTER_2_IDENTITY =
            "Appartement, Bastos · mandat n° 208 · Chantal Mbarga · 175K FCFA / mois"
        private val HOUSE_IDENTITY =
            "Villa, maison, Bonapriso · mandat n° 197 · Mireille Ebongue · 45M FCFA"
        private const val RENTER_CHOICE = "🔑 n° 203 · 150K · Étienne · Bastos"
        private const val RENTER_2_CHOICE = "🔑 n° 208 · 175K · Chantal · Bastos"
        private const val HOUSE_CHOICE = "🔑 n° 197 · 45M · Mireille · Bonapriso"
    }

    private val tenant = TenantEntity(
        id = TENANT_ID,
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
        id = AGENT_ID,
        party = PartyEntity(id = 200L, firstName = "Aïcha", lastName = "T.", kycStatus = KycStatus.VERIFIED),
    )
    private val otherAgent = AgentEntity(
        id = OTHER_AGENT_ID,
        party = PartyEntity(id = 300L, firstName = "Other", lastName = "Agent", kycStatus = KycStatus.VERIFIED),
    )
    private val unverifiedAgent = agent.copy(
        party = agent.party.copy(kycStatus = KycStatus.PENDING_VERIFICATION),
    )

    private val listing1001 = ListingEntity(
        id = 1001L,
        tenantId = TENANT_ID,
        mandate = MandateEntity(id = 203L, customerId = 503L, mandateType = MandateType.LISTING),
        agent = agent,
        status = ListingStatus.DRAFT,
        cityId = 10L,
        neighborhoodId = BASTOS_ID,
        propertyType = PropertyType.APARTMENT,
        listingType = ListingType.RENTAL,
        price = 150_000L,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
    )
    private val listing1002 = ListingEntity(
        id = 1002L,
        tenantId = TENANT_ID,
        mandate = MandateEntity(id = 208L, customerId = 508L, mandateType = MandateType.LISTING),
        agent = agent,
        status = ListingStatus.DRAFT,
        cityId = 10L,
        neighborhoodId = BASTOS_ID,
        propertyType = PropertyType.APARTMENT,
        listingType = ListingType.RENTAL,
        price = 175_000L,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
    )
    private val listing1003 = ListingEntity(
        id = 1003L,
        tenantId = TENANT_ID,
        mandate = MandateEntity(id = 197L, customerId = 597L, mandateType = MandateType.LISTING),
        agent = agent,
        status = ListingStatus.DRAFT,
        cityId = 11L,
        neighborhoodId = BONAPRISO_ID,
        propertyType = PropertyType.HOUSE,
        listingType = ListingType.SALE,
        price = 45_000_000L,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.NONE,
    )

    private val selectionDao = mock<PhotoSelectionRepository>()
    private val listingDao = mock<ListingRepository>()
    private val listingImageService = mock<ListingImageService>()
    private val agentService = mock<AgentService>()
    private val tenantService = mock<TenantService>()
    private val locationService = mock<LocationService>()
    private val customerService = mock<CustomerService>()
    private val clock = mock<Clock>()
    private val service = PhotoUploadService(
        selectionDao,
        listingDao,
        listingImageService,
        agentService,
        tenantService,
        DraftListingIdentity(locationService, customerService),
        OnboardingDraftPolicy(TTL_HOURS),
        clock,
    )

    @BeforeTest
    fun setUp() {
        TenantContext.set(TENANT_ID)
        doReturn(tenant).whenever(tenantService).findById(TENANT_ID)
        doReturn(agent).whenever(agentService).findWithNeighborhoodsById(AGENT_ID)
        doReturn(NOW).whenever(clock).millis()
        doReturn(LocationEntity(id = BASTOS_ID, name = "Bastos", type = LocationType.NEIGHBORHOOD, country = "CM"))
            .whenever(locationService).findByIdOrNull(BASTOS_ID)
        doReturn(LocationEntity(id = BONAPRISO_ID, name = "Bonapriso", type = LocationType.NEIGHBORHOOD, country = "CM"))
            .whenever(locationService).findByIdOrNull(BONAPRISO_ID)
        doReturn(customer("Étienne", "Nkoulou")).whenever(customerService).findByIdOrNull(503L)
        doReturn(customer("Chantal", "Mbarga")).whenever(customerService).findByIdOrNull(508L)
        doReturn(customer("Mireille", "Ebongue")).whenever(customerService).findByIdOrNull(597L)
        doReturn(listOf(listing1003, listing1001, listing1002))
            .whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.DRAFT)
        doReturn(2).whenever(listingImageService).count(1001L)
        doReturn(0).whenever(listingImageService).count(1002L)
        doReturn(20).whenever(listingImageService).count(1003L)
    }

    @AfterTest
    fun tearDown() {
        TenantContext.remove()
    }

    private fun customer(firstName: String, lastName: String) = CustomerEntity(
        id = 1L,
        party = PartyEntity(id = 200L, firstName = firstName, lastName = lastName),
    )

    private fun selection(
        listingId: Long = 1001L,
        photoAckMessageId: Long? = null,
        photoAckCount: Int = 0,
        photoRefusedCount: Int = 0,
        modifiedAt: Date = Date(NOW),
        id: Long = 5L,
    ) = PhotoSelectionEntity(
        id = id,
        agentId = AGENT_ID,
        listingId = listingId,
        photoAckMessageId = photoAckMessageId,
        photoAckCount = photoAckCount,
        photoRefusedCount = photoRefusedCount,
        createdAt = Date(NOW - 10 * HOUR_MS),
        modifiedAt = modifiedAt,
    )

    private fun stubSelection(selection: PhotoSelectionEntity?) {
        doReturn(selection).whenever(selectionDao).findByAgentId(AGENT_ID)
    }

    @Test
    fun `AC1 - the chooser lists all the agent's draft listings in ascending id order with the short choice label`() {
        val reply = service.start(AGENT_ID)

        val message = reply.messages.single()
        assertEquals(
            "Ajouter des photos\n\nChoisissez le bien parmi tous vos biens en brouillon :",
            message.text,
        )
        assertEquals(
            listOf(
                ChatButton(RENTER_CHOICE, action = OnboardingActions.photoUploadListing(1001L)),
                ChatButton(RENTER_2_CHOICE, action = OnboardingActions.photoUploadListing(1002L)),
                ChatButton(HOUSE_CHOICE, action = OnboardingActions.photoUploadListing(1003L)),
                ChatButton("Annuler", action = OnboardingActions.PHOTO_UPLOAD_CANCEL),
            ),
            message.buttons,
        )
        verify(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.DRAFT)
        verifyNoInteractions(listingImageService)
        verify(selectionDao, never()).save(any())
        verify(selectionDao, never()).delete(any())
    }

    @Test
    fun `AC8 - the chooser reply has no button formatting or emphasis on the short choice label`() {
        val reply = service.start(AGENT_ID)

        val message = reply.messages.single()
        val prompt = "Choisissez le bien parmi tous vos biens en brouillon :"
        val start = message.text.indexOf(prompt)
        assertEquals(listOf(ChatSpan(start, start + prompt.length)), message.emphasis)
        assertEquals(
            listOf(RENTER_CHOICE, RENTER_2_CHOICE, HOUSE_CHOICE, "Annuler"),
            message.buttons.map { it.label },
        )
        assertTrue(message.buttons.take(3).all { it.label == it.label.trim() })
    }

    @Test
    fun `AC4 - the chooser omits a missing owner first name price or neighbourhood from the button`() {
        doReturn(customer("", "Nkoulou")).whenever(customerService).findByIdOrNull(603L)
        val withoutFirstName = listing1001.copy(
            id = 1010L,
            mandate = MandateEntity(id = 203L, customerId = 603L, mandateType = MandateType.LISTING),
        )
        val withoutPrice = listing1001.copy(
            id = 1011L,
            mandate = MandateEntity(id = 204L, customerId = 503L, mandateType = MandateType.LISTING),
            price = -1L,
        )
        val withoutNeighbourhood = listing1001.copy(
            id = 1012L,
            mandate = MandateEntity(id = 205L, customerId = 503L, mandateType = MandateType.LISTING),
            neighborhoodId = null,
        )
        doReturn(listOf(withoutFirstName, withoutPrice, withoutNeighbourhood))
            .whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.DRAFT)

        val message = service.start(AGENT_ID).messages.single()

        assertEquals(
            listOf(
                ChatButton("🔑 n° 203 · 150K · Bastos", action = OnboardingActions.photoUploadListing(1010L)),
                ChatButton("🔑 n° 204 · Étienne · Bastos", action = OnboardingActions.photoUploadListing(1011L)),
                ChatButton("🔑 n° 205 · 150K · Étienne", action = OnboardingActions.photoUploadListing(1012L)),
                ChatButton("Annuler", action = OnboardingActions.PHOTO_UPLOAD_CANCEL),
            ),
            message.buttons,
        )
    }

    @Test
    fun `AC6 - the photo request acknowledgement cap notice and left-draft refusal keep the full identity and photo count`() {
        val photo = IncomingPhoto(bytes = byteArrayOf(1, 2, 3), declaredSize = 3)
        stubSelection(null)
        doReturn(Optional.of(listing1001)).whenever(listingDao).findById(1001L)

        val request = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.photoUploadListing(1001L)))

        assertEquals(
            "Ajouter des photos\n\n$RENTER_IDENTITY (2 photos / 20).\n\n${OnboardingCopy.PHOTOS_PROMPT}",
            request.messages.single().text,
        )

        stubSelection(selection(photoAckCount = 0))
        doReturn(DraftPhotoUpload.Added(3))
            .whenever(listingImageService).addDraftPhotoForAgent(1001L, AGENT_ID, photo.bytes, 3L)
        val ack = service.onPhoto(AGENT_ID, photo).reply.messages.single().text
        assertTrue(ack.startsWith("Photo ajoutée à $RENTER_IDENTITY.\n\n3 photos sur 20 enregistrées."))

        stubSelection(null)
        doReturn(Optional.of(listing1003)).whenever(listingDao).findById(1003L)
        val cap = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.photoUploadListing(1003L)))
            .messages.single().text
        assertTrue(cap.contains("$HOUSE_IDENTITY (20 photos / 20)."))
        assertTrue(cap.contains(OnboardingCopy.PHOTO_UPLOAD_CAP))

        stubSelection(selection())
        doReturn(Optional.of(listing1001.copy(status = ListingStatus.PUBLISHED)))
            .whenever(listingDao).findById(1001L)
        val left = service.onPhoto(AGENT_ID, photo).reply.messages.single().text
        assertTrue(left.startsWith("L'annonce $RENTER_IDENTITY n'est plus en brouillon."))
    }

    @Test
    fun `AC7 - the chooser keeps the ascending listing order Annuler listing callbacks and cancel unchanged`() {
        stubSelection(null)

        val chooser = service.start(AGENT_ID).messages.single()

        assertEquals(
            listOf(
                ChatButton(RENTER_CHOICE, action = OnboardingActions.photoUploadListing(1001L)),
                ChatButton(RENTER_2_CHOICE, action = OnboardingActions.photoUploadListing(1002L)),
                ChatButton(HOUSE_CHOICE, action = OnboardingActions.photoUploadListing(1003L)),
                ChatButton("Annuler", action = OnboardingActions.PHOTO_UPLOAD_CANCEL),
            ),
            chooser.buttons,
        )
        stubSelection(selection())
        assertEquals(
            OnboardingCopy.photoUploadCancelled(),
            service.onAction(AGENT_ID, OnboardingActions.PHOTO_UPLOAD_CANCEL),
        )
        verify(selectionDao).delete(any())
        verify(selectionDao, never()).save(any())
    }

    @Test
    fun `AC5 - a sole draft is offered directly with its full identity body, photo count and short choice label`() {
        doReturn(listOf(listing1001)).whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.DRAFT)

        val reply = service.start(AGENT_ID)

        val message = reply.messages.single()
        assertEquals(
            "Ajouter des photos\n\nChoisissez le bien :\n\n" +
                "Un seul bien en brouillon — $RENTER_IDENTITY (2 photos / 20).",
            message.text,
        )
        assertEquals(
            listOf(
                ChatButton(RENTER_CHOICE, action = OnboardingActions.photoUploadListing(1001L)),
                ChatButton("Annuler", action = OnboardingActions.PHOTO_UPLOAD_CANCEL),
            ),
            message.buttons,
        )
        verify(listingImageService).count(1001L)
        verify(selectionDao, never()).save(any())
    }

    @Test
    fun `AC3 - no draft returns the no-draft reply with the Partner Central button only when the tenant has a URL`() {
        doReturn(emptyList<ListingEntity>()).whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.DRAFT)

        val reply = service.start(AGENT_ID)

        val message = reply.messages.single()
        assertEquals(
            "Ajouter des photos\n\n" +
                "Vous n'avez aucune annonce en brouillon pour le moment. Complétez vos annonces dans Partner Central.",
            message.text,
        )
        assertEquals(
            listOf(ChatButton("Ouvrir Partner Central", url = "https://npc.example")),
            message.buttons,
        )

        doReturn(tenant.copy(partnerCentralUrl = null)).whenever(tenantService).findById(TENANT_ID)
        val withoutUrl = service.start(AGENT_ID).messages.single()
        assertTrue(withoutUrl.buttons.isEmpty())
        verify(selectionDao, never()).save(any())
        verifyNoInteractions(listingImageService)
    }

    @Test
    fun `AC4 - choosing a listing below the cap saves the selection and returns the photo request`() {
        stubSelection(null)
        doReturn(Optional.of(listing1001)).whenever(listingDao).findById(1001L)

        val reply = service.onAction(AGENT_ID, OnboardingActions.photoUploadListing(1001L))

        assertEquals(OnboardingCopy.photoUploadPrompt(RENTER_IDENTITY, 2), reply)
        val saved = argumentCaptor<PhotoSelectionEntity>()
        verify(selectionDao).save(saved.capture())
        val row = saved.firstValue
        assertEquals(AGENT_ID, row.agentId)
        assertEquals(1001L, row.listingId)
        assertNull(row.photoAckMessageId)
        assertEquals(0, row.photoAckCount)
        assertEquals(Date(NOW), row.createdAt)
        assertEquals(Date(NOW), row.modifiedAt)
        verify(selectionDao, never()).delete(any())
    }

    @Test
    fun `AC4 - choosing a listing at the 20-photo cap saves the selection and returns the cap notice with the Partner Central link`() {
        stubSelection(null)
        doReturn(Optional.of(listing1003)).whenever(listingDao).findById(1003L)

        val reply = service.onAction(AGENT_ID, OnboardingActions.photoUploadListing(1003L))

        assertEquals(
            OnboardingCopy.photoUploadCapNotice(HOUSE_IDENTITY, 20, 1003L, "https://npc.example"),
            reply,
        )
        val saved = argumentCaptor<PhotoSelectionEntity>()
        verify(selectionDao).save(saved.capture())
        assertEquals(1003L, saved.firstValue.listingId)
        assertEquals(0, saved.firstValue.photoAckCount)
        assertNull(saved.firstValue.photoAckMessageId)
    }

    @Test
    fun `AC4 - a forged foreign or non-draft listing choice selects nothing`() {
        stubSelection(null)

        doReturn(Optional.empty<ListingEntity>()).whenever(listingDao).findById(1001L)
        assertNull(service.onAction(AGENT_ID, OnboardingActions.photoUploadListing(1001L)))

        doReturn(Optional.of(listing1001.copy(agent = otherAgent))).whenever(listingDao).findById(1002L)
        assertNull(service.onAction(AGENT_ID, OnboardingActions.photoUploadListing(1002L)))

        doReturn(Optional.of(listing1001.copy(status = ListingStatus.PUBLISHED)))
            .whenever(listingDao).findById(1003L)
        assertNull(service.onAction(AGENT_ID, OnboardingActions.photoUploadListing(1003L)))

        assertNull(service.onAction(AGENT_ID, "photo-upload-listing:not-a-number"))
        assertNull(service.onAction(AGENT_ID, OnboardingActions.CANCEL))
        assertNull(service.onAction(AGENT_ID, OnboardingActions.POSITION))

        verify(selectionDao, never()).save(any())
        verify(selectionDao, never()).delete(any())
        verifyNoInteractions(listingImageService)
    }

    @Test
    fun `AC7 - the photos button restarts the chooser without creating or modifying a selection or listing`() {
        stubSelection(null)

        val reply = service.onAction(AGENT_ID, OnboardingActions.PHOTO_UPLOAD)

        assertEquals(
            OnboardingCopy.photoUploadChooser(
                listOf(
                    ChatButton(RENTER_CHOICE, action = OnboardingActions.photoUploadListing(1001L)),
                    ChatButton(RENTER_2_CHOICE, action = OnboardingActions.photoUploadListing(1002L)),
                    ChatButton(HOUSE_CHOICE, action = OnboardingActions.photoUploadListing(1003L)),
                ),
            ),
            reply,
        )
        verify(selectionDao, times(2)).findByAgentId(AGENT_ID)
        verify(selectionDao, never()).save(any())
        verify(selectionDao, never()).delete(any())
        verify(listingImageService, never())
            .addDraftPhotoForAgent(any<Long>(), any<Long>(), anyOrNull<ByteArray>(), any<Long>())
        verify(listingDao, never()).save(any())
        verify(listingDao, never()).delete(any<ListingEntity>())
    }

    @Test
    fun `AC8 - the cancel button with no pending selection returns the cancelled copy and changes nothing`() {
        stubSelection(null)

        val reply = service.onAction(AGENT_ID, OnboardingActions.PHOTO_UPLOAD_CANCEL)

        assertEquals(OnboardingCopy.photoUploadCancelled(), reply)
        verify(selectionDao, never()).save(any())
        verify(selectionDao, never()).delete(any())
        verifyNoInteractions(listingDao, listingImageService)
    }

    @Test
    fun `AC10 - an unverified agent's photo action returns null and changes nothing`() {
        doReturn(unverifiedAgent).whenever(agentService).findWithNeighborhoodsById(AGENT_ID)

        assertNull(service.onAction(AGENT_ID, OnboardingActions.PHOTO_UPLOAD))
        assertNull(service.onAction(AGENT_ID, OnboardingActions.photoUploadListing(1001L)))
        assertNull(service.onAction(AGENT_ID, OnboardingActions.PHOTO_UPLOAD_CANCEL))

        verifyNoInteractions(selectionDao, listingDao, listingImageService)
    }

    @Test
    fun `AC5 - an accepted photo increments the batch count and returns the acknowledgement with the stored reference`() {
        val photo = IncomingPhoto(bytes = byteArrayOf(1, 2, 3), declaredSize = 3)
        val first = selection(photoAckCount = 0, photoAckMessageId = null)
        stubSelection(first)
        doReturn(Optional.of(listing1001)).whenever(listingDao).findById(1001L)
        doReturn(DraftPhotoUpload.Added(3))
            .whenever(listingImageService).addDraftPhotoForAgent(1001L, AGENT_ID, photo.bytes, 3L)

        val reply = service.onPhoto(AGENT_ID, photo)

        assertEquals(
            PhotoReply(
                OnboardingCopy.photoUploadAcknowledgement(RENTER_IDENTITY, 1, 3, 1001L, "https://npc.example"),
                PhotoAcknowledgement(previousMessageId = null),
            ),
            reply,
        )
        val saved = argumentCaptor<PhotoSelectionEntity>()
        verify(selectionDao).save(saved.capture())
        assertEquals(1, saved.firstValue.photoAckCount)
        assertNull(saved.firstValue.photoAckMessageId)
        assertEquals(1001L, saved.firstValue.listingId)
        assertEquals(Date(NOW), saved.firstValue.modifiedAt)

        val second = selection(photoAckCount = 1, photoAckMessageId = 9000L)
        stubSelection(second)
        doReturn(DraftPhotoUpload.Added(4))
            .whenever(listingImageService).addDraftPhotoForAgent(1001L, AGENT_ID, photo.bytes, 3L)

        val secondReply = service.onPhoto(AGENT_ID, photo)

        assertEquals(
            PhotoReply(
                OnboardingCopy.photoUploadAcknowledgement(RENTER_IDENTITY, 2, 4, 1001L, "https://npc.example"),
                PhotoAcknowledgement(previousMessageId = 9000L),
            ),
            secondReply,
        )
        val savedSecond = argumentCaptor<PhotoSelectionEntity>()
        verify(selectionDao, times(2)).save(savedSecond.capture())
        assertEquals(2, savedSecond.secondValue.photoAckCount)
        assertEquals(9000L, savedSecond.secondValue.photoAckMessageId)
        verify(selectionDao, never()).delete(any())
    }

    @Test
    fun `AC5 - the 20th accepted photo acknowledges the cap with the Partner Central link and Terminer`() {
        val photo = IncomingPhoto(bytes = byteArrayOf(1, 2, 3), declaredSize = 3)
        stubSelection(selection(photoAckCount = 18, photoAckMessageId = 9000L))
        doReturn(Optional.of(listing1001)).whenever(listingDao).findById(1001L)
        doReturn(DraftPhotoUpload.Added(20))
            .whenever(listingImageService).addDraftPhotoForAgent(1001L, AGENT_ID, photo.bytes, 3L)

        val reply = service.onPhoto(AGENT_ID, photo)

        assertEquals(
            PhotoReply(
                OnboardingCopy.photoUploadAcknowledgement(RENTER_IDENTITY, 19, 20, 1001L, "https://npc.example"),
                PhotoAcknowledgement(previousMessageId = 9000L),
            ),
            reply,
        )
        val message = reply.reply.messages.single()
        assertEquals(
            listOf(
                ChatButton("Ouvrir Partner Central", url = "https://npc.example/listings/1001/photos"),
                ChatButton("Terminer", action = OnboardingActions.PHOTO_UPLOAD_CANCEL),
            ),
            message.buttons,
        )
        assertEquals(19, argumentCaptor<PhotoSelectionEntity>().apply {
            verify(selectionDao).save(capture())
        }.firstValue.photoAckCount)
    }

    @Test
    fun `AC5 - recording the acknowledgement message id saves it on the active selection and is a no-op without one`() {
        val active = selection(photoAckCount = 1, photoAckMessageId = null)
        stubSelection(active)

        service.recordPhotoAcknowledgement(AGENT_ID, 777L)

        val saved = argumentCaptor<PhotoSelectionEntity>()
        verify(selectionDao).save(saved.capture())
        val row = saved.firstValue
        assertEquals(777L, row.photoAckMessageId)
        assertEquals(1, row.photoAckCount)
        assertEquals(1001L, row.listingId)
        assertEquals(Date(NOW), row.modifiedAt)

        stubSelection(null)
        service.recordPhotoAcknowledgement(AGENT_ID, 888L)
        verify(selectionDao, times(1)).save(any())
    }

    @Test
    fun `AC6 - an invalid photo keeps the selection and returns the refusal`() {
        val photo = IncomingPhoto(bytes = byteArrayOf(1, 2, 3), declaredSize = 3)
        val active = selection(photoAckCount = 1, photoAckMessageId = 9000L)
        stubSelection(active)
        doReturn(Optional.of(listing1001)).whenever(listingDao).findById(1001L)
        doReturn(DraftPhotoUpload.Invalid)
            .whenever(listingImageService).addDraftPhotoForAgent(1001L, AGENT_ID, photo.bytes, 3L)

        val reply = service.onPhoto(AGENT_ID, photo)

        assertEquals(PhotoReply(OnboardingCopy.photoUploadInvalid(finishing = true)), reply)
        val saved = argumentCaptor<PhotoSelectionEntity>()
        verify(selectionDao).save(saved.capture())
        assertEquals(1, saved.firstValue.photoAckCount)
        assertEquals(9000L, saved.firstValue.photoAckMessageId)
        assertEquals(1001L, saved.firstValue.listingId)
        assertEquals(Date(NOW), saved.firstValue.modifiedAt)
        verify(selectionDao, never()).delete(any())
    }

    @Test
    fun `AC1 - a photo refused at the cap updates the held acknowledgement with one refused photo`() {
        val photo = IncomingPhoto(bytes = byteArrayOf(1, 2, 3), declaredSize = 3)
        val held = selection(
            listingId = 1003L,
            photoAckCount = 3,
            photoAckMessageId = 501L,
            photoRefusedCount = 0,
        )
        stubSelection(held)
        doReturn(Optional.of(listing1003)).whenever(listingDao).findById(1003L)
        doReturn(DraftPhotoUpload.Limit)
            .whenever(listingImageService).addDraftPhotoForAgent(1003L, AGENT_ID, photo.bytes, 3L)

        val reply = service.onPhoto(AGENT_ID, photo)

        assertEquals(
            PhotoReply(
                OnboardingCopy.photoUploadAcknowledgement(HOUSE_IDENTITY, 3, 20, 1003L, "https://npc.example", 1),
                PhotoAcknowledgement(previousMessageId = 501L),
            ),
            reply,
        )
        val saved = argumentCaptor<PhotoSelectionEntity>()
        verify(selectionDao).save(saved.capture())
        assertEquals(3, saved.firstValue.photoAckCount)
        assertEquals(501L, saved.firstValue.photoAckMessageId)
        assertEquals(1, saved.firstValue.photoRefusedCount)
        assertEquals(1003L, saved.firstValue.listingId)
        assertEquals(Date(NOW), saved.firstValue.modifiedAt)
        verify(selectionDao, never()).delete(any())
    }

    @Test
    fun `AC2 - each further refused photo increments the count on the same acknowledgement`() {
        val photo = IncomingPhoto(bytes = byteArrayOf(1, 2, 3), declaredSize = 3)
        val held = selection(
            listingId = 1001L,
            photoAckCount = 20,
            photoAckMessageId = 501L,
            photoRefusedCount = 4,
        )
        stubSelection(held)
        doReturn(Optional.of(listing1001)).whenever(listingDao).findById(1001L)
        doReturn(DraftPhotoUpload.Limit)
            .whenever(listingImageService).addDraftPhotoForAgent(1001L, AGENT_ID, photo.bytes, 3L)

        val reply = service.onPhoto(AGENT_ID, photo)

        assertEquals(
            PhotoReply(
                OnboardingCopy.photoUploadAcknowledgement(RENTER_IDENTITY, 20, 20, 1001L, "https://npc.example", 5),
                PhotoAcknowledgement(previousMessageId = 501L),
            ),
            reply,
        )
        val saved = argumentCaptor<PhotoSelectionEntity>()
        verify(selectionDao).save(saved.capture())
        assertEquals(20, saved.firstValue.photoAckCount)
        assertEquals(5, saved.firstValue.photoRefusedCount)
        assertEquals(501L, saved.firstValue.photoAckMessageId)
        verify(selectionDao, never()).delete(any())
    }

    @Test
    fun `AC3 - a refusal with no accepted photo in the batch returns the cap notice as the first acknowledgement`() {
        val photo = IncomingPhoto(bytes = byteArrayOf(1, 2, 3), declaredSize = 3)
        val atCap = selection(listingId = 1003L, photoAckCount = 0, photoAckMessageId = null)
        stubSelection(atCap)
        doReturn(Optional.of(listing1003)).whenever(listingDao).findById(1003L)
        doReturn(DraftPhotoUpload.Limit)
            .whenever(listingImageService).addDraftPhotoForAgent(1003L, AGENT_ID, photo.bytes, 3L)

        val reply = service.onPhoto(AGENT_ID, photo)

        assertEquals(
            PhotoReply(
                OnboardingCopy.photoUploadCapNotice(HOUSE_IDENTITY, 20, 1003L, "https://npc.example", 1),
                PhotoAcknowledgement(previousMessageId = null),
            ),
            reply,
        )
        val saved = argumentCaptor<PhotoSelectionEntity>()
        verify(selectionDao).save(saved.capture())
        assertEquals(1, saved.firstValue.photoRefusedCount)
        assertEquals(1003L, saved.firstValue.listingId)
        assertEquals(Date(NOW), saved.firstValue.modifiedAt)
        verify(selectionDao, never()).delete(any())
    }

    @Test
    fun `AC3 - a later refusal keeps the cap notice and targets its recorded message`() {
        val photo = IncomingPhoto(bytes = byteArrayOf(1, 2, 3), declaredSize = 3)
        val atCap = selection(
            listingId = 1003L,
            photoAckCount = 0,
            photoAckMessageId = 77L,
            photoRefusedCount = 1,
        )
        stubSelection(atCap)
        doReturn(Optional.of(listing1003)).whenever(listingDao).findById(1003L)
        doReturn(DraftPhotoUpload.Limit)
            .whenever(listingImageService).addDraftPhotoForAgent(1003L, AGENT_ID, photo.bytes, 3L)

        val reply = service.onPhoto(AGENT_ID, photo)

        assertEquals(
            PhotoReply(
                OnboardingCopy.photoUploadCapNotice(HOUSE_IDENTITY, 20, 1003L, "https://npc.example", 2),
                PhotoAcknowledgement(previousMessageId = 77L),
            ),
            reply,
        )
        val saved = argumentCaptor<PhotoSelectionEntity>()
        verify(selectionDao).save(saved.capture())
        assertEquals(2, saved.firstValue.photoRefusedCount)
        assertEquals(77L, saved.firstValue.photoAckMessageId)
        verify(selectionDao, never()).delete(any())
    }

    @Test
    fun `AC5 - choosing a listing again resets the refused count with the batch`() {
        val held = selection(photoAckCount = 20, photoAckMessageId = 501L, photoRefusedCount = 3)
        stubSelection(held)
        doReturn(Optional.of(listing1001)).whenever(listingDao).findById(1001L)

        val reply = service.onAction(AGENT_ID, OnboardingActions.photoUploadListing(1001L))

        assertEquals(OnboardingCopy.photoUploadPrompt(RENTER_IDENTITY, 2), reply)
        val saved = argumentCaptor<PhotoSelectionEntity>()
        verify(selectionDao).save(saved.capture())
        assertEquals(0, saved.firstValue.photoAckCount)
        assertEquals(0, saved.firstValue.photoRefusedCount)
        assertNull(saved.firstValue.photoAckMessageId)
        verify(selectionDao, never()).delete(any())
    }

    @Test
    fun `AC2 - an accepted photo keeps the batch's refused line on the acknowledgement`() {
        val photo = IncomingPhoto(bytes = byteArrayOf(1, 2, 3), declaredSize = 3)
        val held = selection(photoAckCount = 19, photoAckMessageId = 501L, photoRefusedCount = 2)
        stubSelection(held)
        doReturn(Optional.of(listing1001)).whenever(listingDao).findById(1001L)
        doReturn(DraftPhotoUpload.Added(20))
            .whenever(listingImageService).addDraftPhotoForAgent(1001L, AGENT_ID, photo.bytes, 3L)

        val reply = service.onPhoto(AGENT_ID, photo)

        assertEquals(
            PhotoReply(
                OnboardingCopy.photoUploadAcknowledgement(RENTER_IDENTITY, 20, 20, 1001L, "https://npc.example", 2),
                PhotoAcknowledgement(previousMessageId = 501L),
            ),
            reply,
        )
        val saved = argumentCaptor<PhotoSelectionEntity>()
        verify(selectionDao).save(saved.capture())
        assertEquals(20, saved.firstValue.photoAckCount)
        assertEquals(2, saved.firstValue.photoRefusedCount)
    }

    @Test
    fun `AC7 - a photo without a pending selection returns the unsolicited guidance and creates nothing`() {
        stubSelection(null)

        val reply = service.onPhoto(AGENT_ID, IncomingPhoto(bytes = byteArrayOf(1, 2, 3), declaredSize = 3))

        assertEquals(PhotoReply(OnboardingCopy.photoUploadUnsolicited()), reply)
        verify(selectionDao, never()).save(any())
        verify(selectionDao, never()).delete(any())
        verifyNoInteractions(listingDao, listingImageService)
    }

    @Test
    fun `AC7 - a failed save keeps the selection retryable and returns the save-failed reply`() {
        val photo = IncomingPhoto(bytes = byteArrayOf(1, 2, 3), declaredSize = 3)
        val active = selection(photoAckCount = 1, photoAckMessageId = 9000L)
        stubSelection(active)
        doReturn(Optional.of(listing1001)).whenever(listingDao).findById(1001L)
        doThrow(RuntimeException("storage down"))
            .whenever(listingImageService).addDraftPhotoForAgent(1001L, AGENT_ID, photo.bytes, 3L)

        val reply = service.onPhoto(AGENT_ID, photo)

        assertEquals(PhotoReply(OnboardingCopy.photoUploadSaveFailed(finishing = true)), reply)
        val saved = argumentCaptor<PhotoSelectionEntity>()
        verify(selectionDao).save(saved.capture())
        assertEquals(1001L, saved.firstValue.listingId)
        assertEquals(1, saved.firstValue.photoAckCount)
        assertEquals(9000L, saved.firstValue.photoAckMessageId)
        assertEquals(Date(NOW), saved.firstValue.modifiedAt)
        verify(selectionDao, never()).delete(any())
    }

    @Test
    fun `AC7 - an unverified agent gets the KYC reply for a photo`() {
        doReturn(unverifiedAgent).whenever(agentService).findWithNeighborhoodsById(AGENT_ID)

        val reply = service.onPhoto(AGENT_ID, IncomingPhoto(bytes = byteArrayOf(1, 2, 3), declaredSize = 3))

        assertEquals(PhotoReply(OnboardingCopy.unverified("https://npc.example")), reply)
        verifyNoInteractions(selectionDao, listingDao, listingImageService)
    }

    @Test
    fun `AC8 - cancel discards an active selection without touching any listing and returns the cancelled copy`() {
        val active = selection()
        stubSelection(active)

        val reply = service.cancelCommand(AGENT_ID)

        assertEquals(OnboardingCopy.photoUploadCancelled(), reply)
        verify(selectionDao).delete(active)
        verify(selectionDao, never()).save(any())
        verifyNoInteractions(listingDao, listingImageService)
    }

    @Test
    fun `AC8 - cancel with no selection returns null`() {
        stubSelection(null)

        assertNull(service.cancelCommand(AGENT_ID))
        verify(selectionDao, never()).delete(any())
        verify(selectionDao, never()).save(any())
        verifyNoInteractions(listingDao, listingImageService)
    }

    @Test
    fun `AC8 - an expired selection is discarded with the expired copy on start, action, photo and cancel`() {
        val expired = selection(modifiedAt = Date(NOW - TTL_HOURS * HOUR_MS - 1))
        stubSelection(expired)

        assertEquals(OnboardingCopy.photoUploadExpired(), service.start(AGENT_ID))
        assertEquals(OnboardingCopy.photoUploadExpired(), service.onAction(AGENT_ID, OnboardingActions.PHOTO_UPLOAD))
        assertEquals(
            OnboardingCopy.photoUploadExpired(),
            service.onAction(AGENT_ID, OnboardingActions.photoUploadListing(1001L)),
        )
        assertEquals(
            OnboardingCopy.photoUploadExpired(),
            service.onAction(AGENT_ID, OnboardingActions.PHOTO_UPLOAD_CANCEL),
        )
        assertEquals(
            PhotoReply(OnboardingCopy.photoUploadExpired()),
            service.onPhoto(AGENT_ID, IncomingPhoto(bytes = byteArrayOf(1, 2, 3), declaredSize = 3)),
        )
        assertEquals(OnboardingCopy.photoUploadExpired(), service.cancelCommand(AGENT_ID))

        verify(selectionDao, times(6)).delete(expired)
        verify(selectionDao, never()).save(any())
        verifyNoInteractions(listingDao, listingImageService)
    }

    @Test
    fun `AC8 - a selection inside the 48 h window stays active`() {
        val atCutoff = selection(modifiedAt = Date(NOW - TTL_HOURS * HOUR_MS))
        stubSelection(atCutoff)

        val reply = service.start(AGENT_ID)

        assertEquals(
            OnboardingCopy.photoUploadChooser(
                listOf(
                    ChatButton(RENTER_CHOICE, action = OnboardingActions.photoUploadListing(1001L)),
                    ChatButton(RENTER_2_CHOICE, action = OnboardingActions.photoUploadListing(1002L)),
                    ChatButton(HOUSE_CHOICE, action = OnboardingActions.photoUploadListing(1003L)),
                ),
            ),
            reply,
        )
        verify(selectionDao, never()).delete(any())
        val saved = argumentCaptor<PhotoSelectionEntity>()
        verify(selectionDao).save(saved.capture())
        assertEquals(Date(NOW), saved.firstValue.modifiedAt)
    }

    @Test
    fun `AC8 - a locked write that finds the listing no longer eligible clears the selection and replies the left-draft copy`() {
        val photo = IncomingPhoto(bytes = byteArrayOf(1, 2, 3), declaredSize = 3)
        val active = selection(photoAckCount = 2, photoAckMessageId = 9000L)
        stubSelection(active)
        doReturn(Optional.of(listing1001)).whenever(listingDao).findById(1001L)
        doReturn(DraftPhotoUpload.NotEligible)
            .whenever(listingImageService).addDraftPhotoForAgent(1001L, AGENT_ID, photo.bytes, 3L)

        val reply = service.onPhoto(AGENT_ID, photo)

        assertEquals(PhotoReply(OnboardingCopy.photoUploadLeftDraft(RENTER_IDENTITY)), reply)
        verify(selectionDao).delete(active)
        verify(selectionDao, never()).save(any())
        verify(listingImageService).addDraftPhotoForAgent(1001L, AGENT_ID, photo.bytes, 3L)
    }

    @Test
    fun `AC4 - a listing whose mandate ended clears the selection and replies with the mandate-ended copy`() {
        val photo = IncomingPhoto(bytes = byteArrayOf(1, 2, 3), declaredSize = 3)
        val active = selection(photoAckCount = 2, photoAckMessageId = 9000L)
        stubSelection(active)
        doReturn(Optional.of(listing1001)).whenever(listingDao).findById(1001L)
        doReturn(DraftPhotoUpload.MandateEnded)
            .whenever(listingImageService).addDraftPhotoForAgent(1001L, AGENT_ID, photo.bytes, 3L)

        val reply = service.onPhoto(AGENT_ID, photo)

        assertEquals(PhotoReply(OnboardingCopy.photoUploadMandateEnded(RENTER_IDENTITY)), reply)
        verify(selectionDao).delete(active)
        verify(selectionDao, never()).save(any())
        verify(listingImageService).addDraftPhotoForAgent(1001L, AGENT_ID, photo.bytes, 3L)
    }

    @Test
    fun `AC8 - a selected listing that left draft is refused with the left-draft copy and clears the selection`() {
        val active = selection()
        stubSelection(active)
        doReturn(Optional.of(listing1001.copy(status = ListingStatus.PUBLISHED)))
            .whenever(listingDao).findById(1001L)

        val reply = service.onPhoto(AGENT_ID, IncomingPhoto(bytes = byteArrayOf(1, 2, 3), declaredSize = 3))

        assertEquals(PhotoReply(OnboardingCopy.photoUploadLeftDraft(RENTER_IDENTITY)), reply)
        verify(selectionDao).delete(active)
        verify(selectionDao, never()).save(any())
        verifyNoInteractions(listingImageService)
    }

    @Test
    fun `AC8 - a missing or foreign selected listing is refused with the expired copy and clears the selection`() {
        val active = selection()
        stubSelection(active)
        doReturn(Optional.empty<ListingEntity>()).whenever(listingDao).findById(1001L)
        assertEquals(
            PhotoReply(OnboardingCopy.photoUploadExpired()),
            service.onPhoto(AGENT_ID, IncomingPhoto(bytes = byteArrayOf(1, 2, 3), declaredSize = 3)),
        )

        val foreignListing = listing1001.copy(agent = otherAgent)
        doReturn(Optional.of(foreignListing)).whenever(listingDao).findById(1001L)
        assertEquals(
            PhotoReply(OnboardingCopy.photoUploadExpired()),
            service.onPhoto(AGENT_ID, IncomingPhoto(bytes = byteArrayOf(1, 2, 3), declaredSize = 3)),
        )
        verify(selectionDao, times(2)).delete(active)
        verify(selectionDao, never()).save(any())
        verifyNoInteractions(listingImageService)
    }

    @Test
    fun `AC2 - finishing after a saved photo ends the selection and replies with the batch count and Partner Central link`() {
        val held = selection(photoAckCount = 2, photoAckMessageId = 501L)
        stubSelection(held)
        doReturn(Optional.of(listing1001)).whenever(listingDao).findById(1001L)

        val reply = service.cancelCommand(AGENT_ID)

        assertEquals(
            OnboardingCopy.photoUploadFinished(RENTER_IDENTITY, 2, 1001L, "https://npc.example"),
            reply,
        )
        assertEquals("2 photos ajoutées à $RENTER_IDENTITY.", reply!!.messages.single().text)
        verify(selectionDao).delete(held)
        verify(selectionDao, never()).save(any())
        verifyNoInteractions(listingImageService)
    }

    @Test
    fun `AC3 - the cancel action and cancelCommand after a saved photo finish the same way`() {
        val held = selection(photoAckCount = 1, photoAckMessageId = 501L)
        stubSelection(held)
        doReturn(Optional.of(listing1001)).whenever(listingDao).findById(1001L)

        val expected = OnboardingCopy.photoUploadFinished(RENTER_IDENTITY, 1, 1001L, "https://npc.example")

        assertEquals(expected, service.onAction(AGENT_ID, OnboardingActions.PHOTO_UPLOAD_CANCEL))
        assertEquals(expected, service.cancelCommand(AGENT_ID))
        verify(selectionDao, times(2)).delete(held)
        verify(selectionDao, never()).save(any())
        verifyNoInteractions(listingImageService)
    }

    @Test
    fun `AC2 - finishing without a Partner Central URL omits the link`() {
        doReturn(tenant.copy(partnerCentralUrl = null)).whenever(tenantService).findById(TENANT_ID)
        val held = selection(photoAckCount = 1)
        stubSelection(held)
        doReturn(Optional.of(listing1001)).whenever(listingDao).findById(1001L)

        val reply = service.cancelCommand(AGENT_ID)

        assertEquals(OnboardingCopy.photoUploadFinished(RENTER_IDENTITY, 1, 1001L, null), reply)
        assertTrue(reply!!.messages.single().buttons.isEmpty())
    }

    @Test
    fun `AC2 - finishing with a missing or foreign listing discards the selection with the expired copy`() {
        val held = selection(photoAckCount = 1)
        stubSelection(held)
        doReturn(Optional.empty<ListingEntity>()).whenever(listingDao).findById(1001L)
        assertEquals(OnboardingCopy.photoUploadExpired(), service.cancelCommand(AGENT_ID))

        doReturn(Optional.of(listing1001.copy(agent = otherAgent))).whenever(listingDao).findById(1001L)
        assertEquals(OnboardingCopy.photoUploadExpired(), service.cancelCommand(AGENT_ID))
        verify(selectionDao, times(2)).delete(held)
        verifyNoInteractions(listingImageService)
    }

    @Test
    fun `AC5 - an invalid photo before any saved photo keeps the Annuler refusal`() {
        val photo = IncomingPhoto(bytes = byteArrayOf(1, 2, 3), declaredSize = 3)
        stubSelection(selection(photoAckCount = 0))
        doReturn(Optional.of(listing1001)).whenever(listingDao).findById(1001L)
        doReturn(DraftPhotoUpload.Invalid)
            .whenever(listingImageService).addDraftPhotoForAgent(1001L, AGENT_ID, photo.bytes, 3L)

        val reply = service.onPhoto(AGENT_ID, photo)

        assertEquals(PhotoReply(OnboardingCopy.photoUploadInvalid(finishing = false)), reply)
        assertEquals(
            listOf(ChatButton("Annuler", action = OnboardingActions.PHOTO_UPLOAD_CANCEL)),
            reply.reply.messages.single().buttons,
        )
    }

    @Test
    fun `AC5 - a save failure after a saved photo shows Terminer and keeps the selection`() {
        val photo = IncomingPhoto(bytes = byteArrayOf(1, 2, 3), declaredSize = 3)
        val held = selection(photoAckCount = 1, photoAckMessageId = 9000L)
        stubSelection(held)
        doReturn(Optional.of(listing1001)).whenever(listingDao).findById(1001L)
        doThrow(RuntimeException("storage down"))
            .whenever(listingImageService).addDraftPhotoForAgent(1001L, AGENT_ID, photo.bytes, 3L)

        val reply = service.onPhoto(AGENT_ID, photo)

        assertEquals(PhotoReply(OnboardingCopy.photoUploadSaveFailed(finishing = true)), reply)
        assertEquals(
            listOf(ChatButton("Terminer", action = OnboardingActions.PHOTO_UPLOAD_CANCEL)),
            reply.reply.messages.single().buttons,
        )
        verify(selectionDao, never()).delete(any())
    }

    @Test
    fun `AC6 - after finishing a photo without a chosen listing gets the unsolicited guidance`() {
        val held = selection(photoAckCount = 1)
        stubSelection(held)
        doReturn(Optional.of(listing1001)).whenever(listingDao).findById(1001L)
        service.cancelCommand(AGENT_ID)
        stubSelection(null)

        val reply = service.onPhoto(AGENT_ID, IncomingPhoto(bytes = byteArrayOf(1, 2, 3), declaredSize = 3))

        assertEquals(PhotoReply(OnboardingCopy.photoUploadUnsolicited()), reply)
        verifyNoInteractions(listingImageService)
    }

    @Test
    fun `AC10 - only the calling agent's draft listings are offered and written, and no other service is touched`() {
        val photo = IncomingPhoto(bytes = byteArrayOf(1, 2, 3), declaredSize = 3)
        stubSelection(selection())
        doReturn(Optional.of(listing1001)).whenever(listingDao).findById(1001L)
        doReturn(DraftPhotoUpload.Added(3))
            .whenever(listingImageService).addDraftPhotoForAgent(1001L, AGENT_ID, photo.bytes, 3L)

        service.start(AGENT_ID)
        service.onPhoto(AGENT_ID, photo)

        verify(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.DRAFT)
        verify(listingDao, never()).findByAgentIdAndStatus(OTHER_AGENT_ID, ListingStatus.DRAFT)
        verify(listingImageService, times(1)).addDraftPhotoForAgent(1001L, AGENT_ID, photo.bytes, 3L)
        verify(listingImageService, never()).addDraftPhotoForAgent(1002L, AGENT_ID, photo.bytes, 3L)
        verify(listingDao, never()).save(any())
    }

    @Test
    fun `AC6 - doneCommand finishes a selection with saved photos like Terminer and keeps the photos`() {
        val active = selection(photoAckCount = 2, photoAckMessageId = 501L)
        stubSelection(active)
        doReturn(Optional.of(listing1001)).whenever(listingDao).findById(1001L)

        val reply = service.doneCommand(AGENT_ID)

        assertEquals(
            OnboardingCopy.photoUploadFinished(RENTER_IDENTITY, 2, 1001L, "https://npc.example"),
            reply,
        )
        verify(selectionDao).delete(active)
        verify(selectionDao, never()).save(any())
        verifyNoInteractions(listingImageService)
    }

    @Test
    fun `AC10 - doneCommand with no saved photo keeps the selection and returns the photo guidance`() {
        val active = selection(photoAckCount = 0)
        stubSelection(active)

        val reply = service.doneCommand(AGENT_ID)

        assertEquals(OnboardingCopy.photoUploadNothingToFinish(), reply)
        verify(selectionDao, never()).delete(any())
        verify(selectionDao, never()).save(any())
        verifyNoInteractions(listingDao, listingImageService)
    }

    @Test
    fun `AC10 - doneCommand without a selection returns null`() {
        stubSelection(null)

        assertNull(service.doneCommand(AGENT_ID))
        verify(selectionDao, never()).delete(any())
        verifyNoInteractions(listingDao, listingImageService)
    }
}
