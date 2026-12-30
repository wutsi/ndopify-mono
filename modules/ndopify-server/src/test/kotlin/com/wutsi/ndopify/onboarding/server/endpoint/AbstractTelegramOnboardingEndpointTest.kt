package com.wutsi.ndopify.onboarding.server.endpoint

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
import com.wutsi.ndopify.contract.server.dao.ContractRepository
import com.wutsi.ndopify.customer.server.dao.CustomerRepository
import com.wutsi.ndopify.listing.server.dao.ListingImageRepository
import com.wutsi.ndopify.listing.server.dao.ListingRepository
import com.wutsi.ndopify.listing.server.service.ListingImageService
import com.wutsi.ndopify.listing.server.service.ListingService
import com.wutsi.ndopify.mandate.server.dao.AssignmentRepository
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftPhotoRepository
import com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftRepository
import com.wutsi.ndopify.onboarding.server.dao.PhotoSelectionRepository
import com.wutsi.ndopify.onboarding.server.dao.PositionSelectionRepository
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftEntity
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftPhotoEntity
import com.wutsi.ndopify.onboarding.server.domain.PhotoSelectionEntity
import com.wutsi.ndopify.onboarding.server.domain.PositionSelectionEntity
import com.wutsi.ndopify.party.server.dao.PartyRepository
import com.wutsi.ndopify.platform.storage.StorageServiceProvider
import com.wutsi.ndopify.platform.storage.local.StorageServiceLocal
import com.wutsi.ndopify.platform.storage.upload.DirectUploadService
import com.wutsi.ndopify.platform.telegram.TelegramClient
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.platform.telegram.model.TelegramFile
import com.wutsi.ndopify.platform.telegram.model.TelegramMessageEntity
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.io.TempDir
import org.mockito.Mockito.atLeast
import org.mockito.Mockito.clearInvocations
import org.mockito.Mockito.verify
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.TestPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Date
import kotlin.test.assertEquals

internal const val CHAT_ID = 1000L
internal const val UNVERIFIED_CHAT_ID = 1001L
internal const val OTHER_TENANT_CHAT_ID = 2000L
internal const val OTHER_TENANT_UNVERIFIED_CHAT_ID = 2001L
internal const val SECRET_HEADER = "X-Telegram-Bot-Api-Secret-Token"
internal const val WEBHOOK_SECRET = "test-secret"
internal const val OWNER_EMAIL = "etienne.nkoulou@exemple.test"
internal const val OWNER_FIRST_NAME = "Étienne"
internal const val OWNER_LAST_NAME = "Nkoulou"
internal const val OWNER_WHATSAPP = "+237 6 90 00 00 42"
internal const val OWNER_WHATSAPP_E164 = "+237690000042"
internal const val ATTESTATION = "Je confirme avoir l'accord de mon client pour enregistrer ce mandat."
internal const val INITIAL_PARTY_COUNT = 5
internal const val INITIAL_TENANT1_PARTY_COUNT = 3
internal const val INITIAL_TENANT2_PARTY_COUNT = 2
internal const val INITIAL_CUSTOMER_COUNT = 1
internal val FIXED_INSTANT: Instant = Instant.parse("2026-12-18T10:00:00Z")
internal val FIXED_DATE: Date = Date(FIXED_INSTANT.toEpochMilli())

data class SentMessage(
    val chatId: Long,
    val text: String,
    val buttons: List<TelegramButton>,
    val entities: List<TelegramMessageEntity> = emptyList(),
)

data class EditedMessage(
    val chatId: Long,
    val messageId: Long,
    val text: String,
    val buttons: List<TelegramButton>,
    val entities: List<TelegramMessageEntity> = emptyList(),
)

@TestPropertySource(
    properties = [
        "ndopify.telegram.transport=webhook",
        "ndopify.telegram.webhook.url=https://test.example/telegram/webhook",
        "ndopify.telegram.webhook.secret=$WEBHOOK_SECRET",
    ],
)
abstract class AbstractTelegramOnboardingEndpointTest : TenantAwareEndpointIntegrationTest() {
    @MockitoBean
    protected lateinit var client: TelegramClient

    @MockitoBean
    protected lateinit var clock: Clock

    private var nextMessageId = 9000L

    /** The id the mocked [TelegramClient.sendMessage] returned on its last call in the current request. */
    protected var lastSentMessageId: Long = 0L

    @Autowired
    protected lateinit var draftDao: OnboardingDraftRepository

    @Autowired
    protected lateinit var draftPhotoDao: OnboardingDraftPhotoRepository

    @Autowired
    protected lateinit var positionSelectionDao: PositionSelectionRepository

    @Autowired
    protected lateinit var photoSelectionDao: PhotoSelectionRepository

    @Autowired
    protected lateinit var listingImageDao: ListingImageRepository

    @MockitoBean
    protected lateinit var storageProvider: StorageServiceProvider

    // Spied here, not in the subclasses that stub them, so that they all share one Spring context
    @MockitoSpyBean
    protected lateinit var listingService: ListingService

    @MockitoSpyBean
    protected lateinit var listingImageService: ListingImageService

    @TempDir
    lateinit var storageDir: File

    protected lateinit var storage: StorageServiceLocal

    @Autowired
    protected lateinit var partyDao: PartyRepository

    @Autowired
    protected lateinit var customerDao: CustomerRepository

    @Autowired
    protected lateinit var mandateDao: MandateRepository

    @Autowired
    protected lateinit var listingDao: ListingRepository

    @Autowired
    protected lateinit var assignmentDao: AssignmentRepository

    @Autowired
    protected lateinit var contractDao: ContractRepository

    @Autowired
    protected lateinit var jdbc: JdbcTemplate

    @BeforeEach
    fun setUpStorage() {
        storage = StorageServiceLocal(storageDir.absolutePath, "/storage", 8080)
        doReturn(storage).whenever(storageProvider).get()
    }

    @BeforeEach
    fun stubSendMessage() {
        nextMessageId = 9000L
        lastSentMessageId = 0L
        doAnswer {
            lastSentMessageId = nextMessageId++
            lastSentMessageId
        }.whenever(client).sendMessage(any(), any(), any(), any())
    }

    @BeforeEach
    fun stubClock() {
        doReturn(FIXED_INSTANT).whenever(clock).instant()
        doReturn(FIXED_INSTANT.toEpochMilli()).whenever(clock).millis()
        doReturn(ZoneOffset.UTC).whenever(clock).zone
        doAnswer { invocation ->
            Clock.fixed(FIXED_INSTANT, invocation.getArgument<ZoneId>(0))
        }.whenever(clock).withZone(any())
    }

    protected fun onboardingUrl(): String = "/telegram/webhook"

    protected fun postUpdate(body: String): ResponseEntity<String> {
        val headers = HttpHeaders().apply {
            contentType = MediaType.APPLICATION_JSON
            set(SECRET_HEADER, WEBHOOK_SECRET)
        }
        return rest.postForEntity(onboardingUrl(), HttpEntity(body, headers), String::class.java)
    }

    protected fun sendText(chatId: Long, text: String, type: String = "private"): List<SentMessage> {
        clearInvocations(client)
        val body = """
            {"update_id":1,"message":{"message_id":2,"chat":{"id":$chatId,"type":"$type"},"text":"${escape(text)}"}}
        """.trimIndent()
        assertEquals(HttpStatus.OK, postUpdate(body).statusCode)
        return sentMessages()
    }

    protected fun tap(
        chatId: Long,
        action: String,
        messageId: Long = 50L,
        text: String = "…",
        type: String = "private",
        entities: List<TelegramMessageEntity> = emptyList(),
    ): List<SentMessage> {
        clearInvocations(client)
        val entitiesJson = if (entities.isEmpty()) {
            ""
        } else {
            entities.joinToString(",", prefix = ",\"entities\":[", postfix = "]") { entity ->
                """{"type":"${escape(entity.type)}","offset":${entity.offset},"length":${entity.length}}"""
            }
        }
        val body = """
            {"update_id":1,"callback_query":{"id":"cb-1","data":"${escape(action)}",
             "message":{"message_id":$messageId,"chat":{"id":$chatId,"type":"$type"},"text":"${escape(text)}"$entitiesJson}}}
        """.trimIndent()
        assertEquals(HttpStatus.OK, postUpdate(body).statusCode)
        return sentMessages()
    }

    protected fun sendLocation(
        chatId: Long,
        latitude: Double,
        longitude: Double,
        type: String = "private",
    ): List<SentMessage> {
        clearInvocations(client)
        val body = """
            {"update_id":1,"message":{"message_id":5,"chat":{"id":$chatId,"type":"$type"},
             "location":{"latitude":$latitude,"longitude":$longitude}}}
        """.trimIndent()
        assertEquals(HttpStatus.OK, postUpdate(body).statusCode)
        return sentMessages()
    }

    protected fun sendPhotoMessage(
        chatId: Long,
        fileId: String,
        fileSize: Long?,
        type: String = "private",
    ): List<SentMessage> = sendPhotoSizes(chatId, listOf(PhotoSize(fileId, fileSize)), type)

    protected data class PhotoSize(val fileId: String, val fileSize: Long?, val width: Int = 800, val height: Int = 600)

    protected fun sendPhotoSizes(
        chatId: Long,
        photos: List<PhotoSize>,
        type: String = "private",
    ): List<SentMessage> {
        clearInvocations(client)
        val entries = photos.joinToString(",") { photo ->
            val size = photo.fileSize?.let { ""","file_size":$it""" }.orEmpty()
            """{"file_id":"${escape(photo.fileId)}","width":${photo.width},"height":${photo.height}$size}"""
        }
        val body = """
            {"update_id":1,"message":{"message_id":3,"chat":{"id":$chatId,"type":"$type"},"photo":[$entries]}}
        """.trimIndent()
        assertEquals(HttpStatus.OK, postUpdate(body).statusCode)
        return sentMessages()
    }

    protected fun sendDocumentMessage(
        chatId: Long,
        fileId: String,
        fileName: String,
        fileSize: Long?,
        type: String = "private",
    ): List<SentMessage> {
        clearInvocations(client)
        val size = fileSize?.let { ""","file_size":$it""" }.orEmpty()
        val body = """
            {"update_id":1,"message":{"message_id":4,"chat":{"id":$chatId,"type":"$type"},
             "document":{"file_id":"${escape(fileId)}","file_name":"${escape(fileName)}"$size}}}
        """.trimIndent()
        assertEquals(HttpStatus.OK, postUpdate(body).statusCode)
        return sentMessages()
    }

    protected fun stubTelegramDownload(fileId: String, filePath: String, fileSize: Long?, bytes: ByteArray) {
        doReturn(TelegramFile(fileId = fileId, fileSize = fileSize, filePath = filePath))
            .whenever(client).getFile(fileId)
        doReturn(bytes).whenever(client).downloadFile(filePath, DirectUploadService.MAX_BYTES.toInt())
    }

    protected fun sentMessages(): List<SentMessage> {
        val chats = argumentCaptor<Long>()
        val texts = argumentCaptor<String>()
        val buttons = argumentCaptor<List<TelegramButton>>()
        val entities = argumentCaptor<List<TelegramMessageEntity>>()
        verify(client, atLeast(0)).sendMessage(chats.capture(), texts.capture(), buttons.capture(), entities.capture())
        return chats.allValues.indices.map {
            SentMessage(chats.allValues[it], texts.allValues[it], buttons.allValues[it], entities.allValues[it])
        }
    }

    protected fun editedMessages(): List<EditedMessage> {
        val chats = argumentCaptor<Long>()
        val messageIds = argumentCaptor<Long>()
        val texts = argumentCaptor<String>()
        val buttons = argumentCaptor<List<TelegramButton>>()
        val entities = argumentCaptor<List<TelegramMessageEntity>>()
        verify(client, atLeast(0)).editMessageText(
            chats.capture(),
            messageIds.capture(),
            texts.capture(),
            buttons.capture(),
            entities.capture(),
        )
        return chats.allValues.indices.map {
            EditedMessage(
                chats.allValues[it],
                messageIds.allValues[it],
                texts.allValues[it],
                buttons.allValues[it],
                entities.allValues[it],
            )
        }
    }

    protected fun draft(agentId: Long = 20L, tenantId: Long = TENANT_ID): OnboardingDraftEntity? =
        inTenant(tenantId) { draftDao.findByAgentId(agentId) }

    protected fun positionSelection(agentId: Long = 20L, tenantId: Long = TENANT_ID): PositionSelectionEntity? =
        inTenant(tenantId) { positionSelectionDao.findByAgentId(agentId) }

    protected fun agePositionSelection(
        agentId: Long = 20L,
        tenantId: Long = TENANT_ID,
        modifiedAt: Date = FIXED_DATE,
    ) {
        inTenant(tenantId) {
            positionSelectionDao.findByAgentId(agentId)?.let {
                positionSelectionDao.save(it.copy(modifiedAt = modifiedAt))
            }
        }
    }

    protected fun photoSelection(agentId: Long = 20L, tenantId: Long = TENANT_ID): PhotoSelectionEntity? =
        inTenant(tenantId) { photoSelectionDao.findByAgentId(agentId) }

    protected fun agePhotoSelection(
        agentId: Long = 20L,
        tenantId: Long = TENANT_ID,
        modifiedAt: Date = FIXED_DATE,
    ) {
        inTenant(tenantId) {
            photoSelectionDao.findByAgentId(agentId)?.let {
                photoSelectionDao.save(it.copy(modifiedAt = modifiedAt))
            }
        }
    }

    protected fun listing(id: Long, tenantId: Long = TENANT_ID) =
        inTenant(tenantId) { listingDao.findById(id).orElse(null) }

    protected fun <T> inTenant(tenantId: Long, block: () -> T): T {
        val previous = TenantContext.get()
        TenantContext.set(tenantId)
        return try {
            block()
        } finally {
            if (previous == null) {
                TenantContext.remove()
            } else {
                TenantContext.set(previous)
            }
        }
    }

    /** Compares two drafts' answers, step and timestamps, ignoring the optimistic-lock version a touch bumps. */
    protected fun assertSameDraft(expected: OnboardingDraftEntity?, actual: OnboardingDraftEntity?) {
        assertEquals(expected?.copy(version = null), actual?.copy(version = null))
    }

    /** Sets the draft's last-activity time through the repository, e.g. to age it past or inside a TTL. */
    protected fun ageDraft(
        agentId: Long = 20L,
        tenantId: Long = TENANT_ID,
        modifiedAt: Date = FIXED_DATE,
    ) {
        inTenant(tenantId) {
            draftDao.findByAgentId(agentId)?.let { draftDao.save(it.copy(modifiedAt = modifiedAt)) }
        }
    }

    protected fun countTable(table: String): Int =
        jdbc.queryForObject("SELECT COUNT(*) FROM $table", Int::class.java) ?: 0

    protected fun countTableForTenant(table: String, tenantId: Long): Int =
        jdbc.queryForObject("SELECT COUNT(*) FROM $table WHERE tenant_id = ?", Int::class.java, tenantId) ?: 0

    protected fun draftPhotos(agentId: Long = 20L, tenantId: Long = TENANT_ID): List<OnboardingDraftPhotoEntity> {
        val draftId = draft(agentId, tenantId)?.id ?: return emptyList()
        return inTenant(tenantId) { draftPhotoDao.findByDraftIdOrderById(draftId) }
    }

    protected fun storedFiles(prefix: String): List<File> {
        val normalized = prefix.trimStart('/')
        return storageDir.walkTopDown()
            .filter { it.isFile && it.relativeTo(storageDir).path.startsWith(normalized) }
            .toList()
    }

    protected fun assertNoConversationCreation() {
        assertEquals(INITIAL_PARTY_COUNT, countTable("T_PARTY"))
        assertEquals(INITIAL_CUSTOMER_COUNT, countTable("T_CUSTOMER"))
        assertEquals(0, countTable("T_MANDATE"))
        assertEquals(0, countTable("T_LISTING"))
        assertEquals(0, countTable("T_ASSIGNMENT"))
        assertEquals(0, countTable("T_CONTRACT"))
    }

    protected fun walkToPhotos(
        chatId: Long = CHAT_ID,
        ownerEmail: String = OWNER_EMAIL,
        ownerFirstName: String = OWNER_FIRST_NAME,
        ownerLastName: String = OWNER_LAST_NAME,
        furnitureAction: String = "onb:skip",
        waterKeys: List<String> = emptyList(),
        electricityKeys: List<String> = emptyList(),
        accessAction: String = "onb:skip",
    ): List<SentMessage> {
        sendText(chatId, "/ajouter")
        tap(chatId, "onb:transaction:RENTAL")
        tap(chatId, "onb:category:RESIDENTIAL")
        tap(chatId, "onb:type:APARTMENT")
        tap(chatId, "onb:city:2370101")
        tap(chatId, "onb:neighbourhood:237010101")
        tap(chatId, "onb:rooms:3")
        tap(chatId, "onb:bathrooms:2")
        sendText(chatId, "120")
        tap(chatId, furnitureAction)
        answerAmenities(chatId, waterKeys)
        answerAmenities(chatId, electricityKeys)
        tap(chatId, accessAction)
        sendText(chatId, "150K FCFA")
        sendText(chatId, "2 mois")
        sendText(chatId, "1 mois")
        sendText(chatId, "12 mois")
        tap(chatId, "onb:availability:other")
        sendText(chatId, "15/01/2027")
        sendText(chatId, ownerFirstName)
        sendText(chatId, ownerLastName)
        sendText(chatId, ownerEmail)
        return sendText(chatId, OWNER_WHATSAPP)
    }

    protected fun walkToRecap(
        chatId: Long = CHAT_ID,
        ownerEmail: String = OWNER_EMAIL,
        ownerFirstName: String = OWNER_FIRST_NAME,
        ownerLastName: String = OWNER_LAST_NAME,
        furnitureAction: String = "onb:skip",
        waterKeys: List<String> = emptyList(),
        electricityKeys: List<String> = emptyList(),
        accessAction: String = "onb:skip",
    ): List<SentMessage> {
        walkToPhotos(
            chatId,
            ownerEmail,
            ownerFirstName,
            ownerLastName,
            furnitureAction,
            waterKeys,
            electricityKeys,
            accessAction,
        )
        return recapAfterSkip(chatId)
    }

    protected fun walkToSalePhotos(
        chatId: Long = CHAT_ID,
        ownerEmail: String = OWNER_EMAIL,
        ownerFirstName: String = OWNER_FIRST_NAME,
        ownerLastName: String = OWNER_LAST_NAME,
        ownerWhatsapp: String = OWNER_WHATSAPP,
        furnitureAction: String = "onb:skip",
        waterKeys: List<String> = emptyList(),
        electricityKeys: List<String> = emptyList(),
        accessAction: String = "onb:skip",
    ): List<SentMessage> {
        sendText(chatId, "/ajouter")
        tap(chatId, "onb:transaction:SALE")
        tap(chatId, "onb:category:RESIDENTIAL")
        tap(chatId, "onb:type:HOUSE")
        tap(chatId, "onb:city-other")
        tap(chatId, "onb:city:2370201")
        tap(chatId, "onb:neighbourhood:237020103")
        tap(chatId, "onb:rooms:3")
        tap(chatId, "onb:bathrooms:2")
        sendText(chatId, "120")
        tap(chatId, furnitureAction)
        answerAmenities(chatId, waterKeys)
        answerAmenities(chatId, electricityKeys)
        tap(chatId, accessAction)
        sendText(chatId, "45 000 000")
        sendText(chatId, ownerFirstName)
        sendText(chatId, ownerLastName)
        sendText(chatId, ownerEmail)
        return sendText(chatId, ownerWhatsapp)
    }

    protected fun walkToSaleRecap(
        chatId: Long = CHAT_ID,
        ownerEmail: String = OWNER_EMAIL,
        ownerFirstName: String = OWNER_FIRST_NAME,
        ownerLastName: String = OWNER_LAST_NAME,
        ownerWhatsapp: String = OWNER_WHATSAPP,
        furnitureAction: String = "onb:skip",
        waterKeys: List<String> = emptyList(),
        electricityKeys: List<String> = emptyList(),
        accessAction: String = "onb:skip",
    ): List<SentMessage> {
        walkToSalePhotos(
            chatId,
            ownerEmail,
            ownerFirstName,
            ownerLastName,
            ownerWhatsapp,
            furnitureAction,
            waterKeys,
            electricityKeys,
            accessAction,
        )
        return recapAfterSkip(chatId)
    }

    /** Taps each amenity key in order, then *Valider* when at least one was ticked, *Passer* otherwise. */
    protected fun answerAmenities(chatId: Long, keys: List<String>) {
        keys.forEach { key -> tap(chatId, "onb:amenity:$key") }
        tap(chatId, if (keys.isEmpty()) "onb:skip" else "onb:validate")
    }

    private fun recapAfterSkip(chatId: Long): List<SentMessage> {
        val skipped = tap(chatId, "onb:skip")
        return if (skipped.firstOrNull()?.text == OnboardingCopy.PHOTOS_NONE) skipped.drop(1) else skipped
    }

    private fun escape(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
}
