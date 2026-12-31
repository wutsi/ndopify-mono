package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.offer.dto.CloseOfferRequest
import jakarta.mail.internet.MimeMessage
import org.jsoup.Jsoup
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.jdbc.Sql
import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Closing an accepted offer records each closed mandate's Earned commission and — once the closing commits — e-mails
 * each closed mandate's agent its own closure e-mail (#941, PRD-009 §5.1 and §5.2). 6300 is the co-brokered rental
 * (search mandate 1, agent 20; listing mandate 20, agent 30); 6301 is the same-Agent sale (mandates 5 and 17, both
 * agent 20).
 */
@Sql(
    value = [
        "/db/test/clean.sql",
        "/db/test/offer/OfferEndpoint.sql",
        "/db/test/offer/HandoffOfferEndpoint.sql",
        "/db/test/offer/CloseOfferEndpoint.sql",
        "/db/test/offer/CloseOfferCommissionEndpoint.sql",
    ],
)
class CloseOfferCommissionEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Test
    fun `AC1 - closing the co-brokered rental records both mandates with the rounded Commission, share and net`() {
        assertEquals(HttpStatus.OK, close(6300).statusCode)

        val search = row(1L)
        assertEquals(1L, search["tenant_id"])
        assertEquals(20L, search["agent_id"])
        assertEquals("RENTAL", search["listing_type"])
        assertEquals(2_940_000L, search["base"])
        assertEquals(12, search["lease_term"])
        assertEquals("XAF", search["currency_code"])
        assertEquals(0, BigDecimal("8.33").compareTo(search["commission_rate"] as BigDecimal))
        assertEquals(245_000L, search["commission_amount"])
        assertEquals(50, search["co_brokerage_rate"])
        assertEquals(123_000L, search["co_brokerage_share"])
        assertEquals(368_000L, search["earned_amount"])
        assertNotNull(search["closed_at"])

        val listing = row(20L)
        assertEquals(30L, listing["agent_id"])
        assertEquals(245_000L, listing["commission_amount"])
        assertEquals(50, listing["co_brokerage_rate"])
        assertEquals(123_000L, listing["co_brokerage_share"])
        assertEquals(122_000L, listing["earned_amount"])
    }

    @Test
    fun `AC1 - closing the same-Agent sale records no share`() {
        assertEquals(HttpStatus.OK, close(6301).statusCode)

        listOf(5L, 17L).forEach { mandateId ->
            val record = row(mandateId)
            assertEquals(20L, record["agent_id"])
            assertEquals("SALE", record["listing_type"])
            assertEquals(240_000_000L, record["base"])
            assertNull(record["lease_term"])
            assertEquals(0, BigDecimal("5.00").compareTo(record["commission_rate"] as BigDecimal))
            assertEquals(12_000_000L, record["commission_amount"])
            assertNull(record["co_brokerage_rate"])
            assertNull(record["co_brokerage_share"])
            assertEquals(12_000_000L, record["earned_amount"])
        }
    }

    @Test
    fun `AC1 - a later change to the mandate or the offer leaves the recorded figures frozen`() {
        assertEquals(HttpStatus.OK, close(6300).statusCode)

        jdbc.update("UPDATE T_OFFER SET price = 900000 WHERE id = 6300")
        jdbc.update("UPDATE T_MANDATE SET price = 900000, final_price = 900000 WHERE id IN (1, 20)")

        val search = row(1L)
        assertEquals(2_940_000L, search["base"])
        assertEquals(245_000L, search["commission_amount"])
        assertEquals(123_000L, search["co_brokerage_share"])
        assertEquals(368_000L, search["earned_amount"])
        assertEquals(0, BigDecimal("8.33").compareTo(search["commission_rate"] as BigDecimal))

        val listing = row(20L)
        assertEquals(245_000L, listing["commission_amount"])
        assertEquals(122_000L, listing["earned_amount"])
    }

    @Test
    fun `AC2 - a mandate whose contract states no rate records none`() {
        jdbc.update("UPDATE T_MANDATE SET contract_id = NULL WHERE id = 20")

        assertEquals(HttpStatus.OK, close(6300).statusCode)

        assertEquals(0, count("SELECT COUNT(*) FROM T_EARNED_COMMISSION WHERE mandate_id = 20"))
        val search = row(1L)
        assertEquals(245_000L, search["commission_amount"])
        assertEquals(50, search["co_brokerage_rate"])
        assertNull(search["co_brokerage_share"])
        assertEquals(245_000L, search["earned_amount"])

        awaitAsyncTasks()
        assertTrue(smtp.waitForIncomingEmail(1000, 2), "two closure e-mails expected")
        val closures = closureMessages()
        assertEquals(2, closures.size)

        val listingText = Jsoup.parse(mailBodyOf(messageTo("john.doe@example.com"))).text()
        assertTrue(listingText.contains("Co-courtage : 50 %"))
        assertTrue(listingText.contains("Aucune commission n'est stipulée sur ce mandat."))
        assertFalse(listingText.contains("Commission :"))
        assertFalse(listingText.contains("Part de co-courtage"))
        assertFalse(listingText.contains("Commission nette"))

        val buyerText = Jsoup.parse(mailBodyOf(messageTo("kim.possible@example.com"))).text()
        assertTrue(buyerText.contains("Commission : 8,33 % — 245 000 FCFA"))
        assertTrue(buyerText.contains("Co-courtage : 50 %"))
        assertFalse(buyerText.contains("Part de co-courtage reçue"))
        assertFalse(buyerText.contains("Commission nette"))
    }

    @Test
    fun `AC2 - a refused closing records nothing and sends no e-mail`() {
        val response = close(6303)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(0, count("SELECT COUNT(*) FROM T_EARNED_COMMISSION"))
        awaitAsyncTasks()
        assertFalse(smtp.waitForIncomingEmail(1000, 1), "no e-mail on a refused closing")
    }

    @Test
    fun `AC3 - closing the rental e-mails each agent only their own figures`() {
        assertEquals(HttpStatus.OK, close(6300).statusCode)

        awaitAsyncTasks()
        assertTrue(smtp.waitForIncomingEmail(1000, 2), "two closure e-mails expected")
        assertEquals(2, closureMessages().size)

        val buyerMessage = messageTo("kim.possible@example.com")
        assertEquals("Ndopify : Votre mandat à Yaounde est clôturé · mandat 1", buyerMessage.subject)
        val buyerBody = mailBodyOf(buyerMessage)
        val buyerText = Jsoup.parse(buyerBody).text()
        assertTrue(buyerText.contains("Votre mandat de recherche n° 1 est clôturé."))
        assertTrue(buyerText.contains("Bien : Synthetic apartment 120"))
        assertTrue(buyerText.contains("Loyer : 245 000 FCFA / mois"))
        assertTrue(buyerText.contains("Durée du bail : 12 mois"))
        assertTrue(buyerText.contains("Clôturé le : "))
        assertTrue(buyerText.contains("Commission : 8,33 % — 245 000 FCFA"))
        assertTrue(buyerText.contains("Co-courtage : 50 %"))
        assertTrue(buyerText.contains("Part de co-courtage reçue : 123 000 FCFA"))
        assertTrue(buyerText.contains("Commission nette : 368 000 FCFA"))
        val buyerLink = Jsoup.parse(buyerBody).selectFirst("a[href='https://partner.ndopify.com/mandates/1']")
        assertNotNull(buyerLink)
        assertTrue(buyerLink.text().contains("Voir le mandat"))
        assertEquals(
            "Votre mandat à Yaounde est clôturé.",
            Jsoup.parse(buyerBody).selectFirst("div[style*='display: none']")?.text(),
        )
        assertFalse(buyerText.contains("122 000"))
        assertFalse(buyerText.contains("Part de co-courtage due"))

        val listingMessage = messageTo("john.doe@example.com")
        assertEquals("Ndopify : Votre mandat à Yaounde est clôturé · mandat 20", listingMessage.subject)
        val listingBody = mailBodyOf(listingMessage)
        val listingText = Jsoup.parse(listingBody).text()
        assertTrue(listingText.contains("Votre mandat de mise en location n° 20 est clôturé."))
        assertTrue(listingText.contains("Commission : 8,33 % — 245 000 FCFA"))
        assertTrue(listingText.contains("Co-courtage : 50 %"))
        assertTrue(listingText.contains("Part de co-courtage due : 123 000 FCFA"))
        assertTrue(listingText.contains("Commission nette : 122 000 FCFA"))
        val listingLink = Jsoup.parse(listingBody).selectFirst("a[href='https://partner.ndopify.com/mandates/20']")
        assertNotNull(listingLink)
        assertTrue(listingLink.text().contains("Voir le mandat"))
        assertFalse(listingText.contains("368 000"))
        assertFalse(listingText.contains("Part de co-courtage reçue"))

        listOf(buyerText, listingText).forEach { text ->
            assertFalse(text.contains("OFF-"))
            assertFalse(text.contains("customer@example.com"))
            assertFalse(text.contains("owner@example.com"))
        }
    }

    @Test
    fun `AC3 - closing the same-Agent sale e-mails two closure e-mails with no co-brokerage line`() {
        assertEquals(HttpStatus.OK, close(6301).statusCode)

        awaitAsyncTasks()
        assertTrue(smtp.waitForIncomingEmail(1000, 2), "two closure e-mails expected")

        val messages = closureMessages()
        assertEquals(
            setOf(
                "Ndopify : Votre mandat à Yaounde est clôturé · mandat 5",
                "Ndopify : Votre mandat à Yaounde est clôturé · mandat 17",
            ),
            messages.map { it.subject }.toSet(),
        )
        messages.forEach { message ->
            assertEquals("kim.possible@example.com", message.allRecipients.single().toString().substringAfter("<").substringBefore(">"))
            val body = mailBodyOf(message)
            val text = Jsoup.parse(body).text()
            assertTrue(text.contains("Commission : 5 % — 12 000 000 FCFA"), text)
            assertTrue(text.contains("Prix : 240 000 000 FCFA"), text)
            assertFalse(text.contains("Co-courtage"))
            assertFalse(text.contains("Part de co-courtage"))
            assertFalse(text.contains("Commission nette"))
            val mandateId = if (message.subject.endsWith("mandat 5")) 5 else 17
            assertNotNull(Jsoup.parse(body).selectFirst("a[href='https://partner.ndopify.com/mandates/$mandateId']"))
        }
    }

    @Test
    fun `AC5 - a failed send leaves the closing committed and is not retried`() {
        smtp.stop()

        assertEquals(HttpStatus.OK, close(6300).statusCode)
        awaitAsyncTasks()

        assertEquals("CLOSED", mandateStatus(1L))
        assertEquals("CLOSED", mandateStatus(20L))
        assertEquals(2, count("SELECT COUNT(*) FROM T_EARNED_COMMISSION WHERE mandate_id IN (1, 20)"))
        assertTrue(smtp.receivedMessages.isEmpty())
    }

    private fun close(id: Long, version: Long = 0): ResponseEntity<Any> =
        rest.postForEntity("/v1/offers/$id/close", CloseOfferRequest(version = version), Any::class.java)

    private fun row(mandateId: Long): Map<String, Any?> =
        jdbc.queryForMap(
            "SELECT tenant_id, agent_id, listing_type, base, lease_term, currency_code, commission_rate, " +
                "commission_amount, co_brokerage_rate, co_brokerage_share, earned_amount, closed_at " +
                "FROM T_EARNED_COMMISSION WHERE mandate_id = ?",
            mandateId,
        )

    private fun count(sql: String): Long =
        jdbc.queryForObject(sql, Long::class.java)!!

    private fun mandateStatus(id: Long): String? =
        jdbc.queryForObject("SELECT status FROM T_MANDATE WHERE id = ?", String::class.java, id)

    private fun closureMessages(): List<MimeMessage> =
        smtp.receivedMessages.filter { it.subject?.contains("Votre mandat à Yaounde est clôturé") == true }

    private fun messageTo(email: String): MimeMessage =
        closureMessages().single { it.allRecipients.single().toString().contains(email) }
}
