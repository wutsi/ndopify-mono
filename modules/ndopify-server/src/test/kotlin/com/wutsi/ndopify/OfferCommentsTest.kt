package com.wutsi.ndopify

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Pins the Offer KDoc the code contradicted: a forwarded Offer is withdrawable until its transmission to the Owner,
 * with the Listing's Agent notified of its withdrawal, and an accepted Offer is not closed before its Deal ends.
 * KDoc is not deployed, so nothing on TEST can check it.
 */
class OfferCommentsTest {
    private data class Wording(val file: String, val before: String, val after: String)

    private fun assertWording(cases: List<Wording>) {
        cases.forEach { case ->
            val text = File("../..", case.file).readText()
            assertFalse(text.contains(case.before), "${case.file} still says: ${case.before}")
            assertTrue(text.contains(case.after), "${case.file} does not say: ${case.after}")
        }
    }

    @Test
    fun `AC1 - the Offer KDocs state the withdrawal and accepted-offer rules`() {
        assertWording(
            listOf(
                Wording(
                    "modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferSendService.kt",
                    "unless it is `AWAITING_BUYER` and not past its deadline, or",
                    "`BUYER_SIGNED` or `WITH_AGENT`, i.e. until it is",
                ),
                Wording(
                    "modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferSendService.kt",
                    "Neither the buyer",
                    "The buyer is not notified; the listing's agent is, once",
                ),
                Wording(
                    "modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/endpoint/OfferEndpoints.kt",
                    "unless it awaits the buyer before its deadline or the buyer signed it",
                    "unless it awaits the buyer before its deadline, the buyer signed it or it was",
                ),
                Wording(
                    "modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/endpoint/OfferEndpoints.kt",
                    "No e-mail to the buyer.",
                    "listing's agent is notified when it already had the offer; no e-mail to the buyer.",
                ),
                Wording(
                    "modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/OfferStatus.kt",
                    "[WITHDRAWN], [EXPIRED], [OWNER_APPROVED], [OWNER_REFUSED] and",
                    "[WITHDRAWN], [EXPIRED], [OWNER_REFUSED] and",
                ),
                Wording(
                    "modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/OfferStatus.kt",
                    "open offer per mandate and listing. [BUYER_REFUSED], [WITHDRAWN], [EXPIRED], [OWNER_APPROVED]",
                    "[OWNER_APPROVED] is accepted: its",
                ),
                Wording(
                    "modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/OfferStatus.kt",
                    "are closed and final: only the open statuses can change. [OWNER_APPROVED] is accepted: its `closedAt`",
                    "`closedAt` stays null until the Deal closes or falls through.",
                ),
            ),
        )
    }
}
