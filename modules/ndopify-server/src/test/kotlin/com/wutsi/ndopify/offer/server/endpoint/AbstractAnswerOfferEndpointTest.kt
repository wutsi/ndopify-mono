package com.wutsi.ndopify.offer.server.endpoint

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.offer.server.event.OfferAnsweredEventRecorder
import com.wutsi.ndopify.offer.server.event.OfferForwardedEventRecorder
import com.wutsi.ndopify.platform.storage.StorageServiceProvider
import com.wutsi.ndopify.platform.storage.local.StorageServiceLocal
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.refdata.dto.RoleCode
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.io.TempDir
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.jdbc.Sql
import java.io.File

/**
 * The buyer's side of an offer (`AnswerOfferEndpoint.sql`): by default, the buyer (user 13, party 100, customer 10)
 * signed in to the e-signature portal. User 11 is the search mandate's agent, 14 another customer of the tenant.
 */
@Sql(value = ["/db/test/clean.sql", "/db/test/offer/OfferEndpoint.sql", "/db/test/offer/AnswerOfferEndpoint.sql"])
abstract class AbstractAnswerOfferEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    companion object {
        const val BUYER = 13L
        const val AGENT = 11L
        const val OTHER_CUSTOMER = 14L

        const val LINK = "00000000-0000-4000-8000-000000005001" // 5001: awaiting the buyer
        const val LINK_PAST_DEADLINE = "00000000-0000-4000-8000-000000005002"
        const val LINK_SIGNED = "00000000-0000-4000-8000-000000005003"
        const val LINK_OTHER_TENANT = "00000000-0000-4000-8000-000000005004"

        val CONTENT_HASH = "a".repeat(64)
    }

    @Autowired
    protected lateinit var jdbc: JdbcTemplate

    @Autowired
    protected lateinit var recorder: OfferAnsweredEventRecorder

    @Autowired
    protected lateinit var forwardedRecorder: OfferForwardedEventRecorder

    // The QR codes go into a local storage of a temporary directory
    @MockitoBean
    private lateinit var storageProvider: StorageServiceProvider

    @TempDir
    lateinit var dir: File

    protected lateinit var storage: StorageServiceLocal

    protected var app: String = ApplicationCode.E_SIGNATURE
    protected var admin = false

    override val application: String
        get() = app

    override val roles: Array<String>
        get() = if (admin) arrayOf(RoleCode.ADMIN) else arrayOf("ROLE_USER")

    @BeforeEach
    fun setUpBuyer() {
        userId = BUYER
        app = ApplicationCode.E_SIGNATURE
        admin = false
        recorder.events.clear()
        forwardedRecorder.events.clear()
        storage = StorageServiceLocal(dir.absolutePath, "/storage", 8080)
        doReturn(storage).whenever(storageProvider).get()
    }

    protected fun status(offerId: Long): String =
        jdbc.queryForObject("SELECT status FROM T_OFFER WHERE id = ?", String::class.java, offerId)!!

    protected fun signatureCount(offerId: Long): Int =
        jdbc.queryForObject("SELECT COUNT(*) FROM T_OFFER_SIGNATURE WHERE offer_id = ?", Int::class.java, offerId)!!
}
