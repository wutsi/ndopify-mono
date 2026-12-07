package com.wutsi.ndopify.offer.server.dao

import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.domain.OfferStatuses
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.data.domain.PageRequest
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.jdbc.Sql
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The offer queries the handoff reads: B's received thread on a listing, A's other offers of a mandate (the
 * acceptance's closures), the signatures of a page, and the indexes the queries rely on.
 */
@Sql(
    scripts = ["/db/test/clean.sql", "/db/test/offer/OfferEndpoint.sql"],
    statements = [
        "UPDATE T_OFFER SET status = 'BUYER_SIGNED' WHERE id = 5001", // listing 107, mandate 1
        "UPDATE T_OFFER SET status = 'WITHDRAWN' WHERE id = 5002", // not received
        "UPDATE T_OFFER SET status = 'WITH_AGENT' WHERE id = 5003", // listing 109, mandate 4
        "UPDATE T_OFFER SET status = 'OWNER_REFUSED' WHERE id = 5004", // tenant 2
        "INSERT INTO T_OFFER(id, tenant_id, mandate_id, match_id, listing_id, number, status, price, currency_code, " +
            "price_periodicity_type, created_at, modified_at) VALUES " +
            "(5005, 1, 1, 7, 107, 'OFF-2026-000103', 'OWNER_APPROVED', 150000, 'XAF', 'MONTHLY', " +
            "'2026-01-06 00:00:00', '2026-01-06 00:00:00')",
        // 5006 expired after reaching the owner; 5007 expired at the buyer stage, so B never received it
        "INSERT INTO T_OFFER(id, tenant_id, mandate_id, match_id, listing_id, number, status, price, currency_code, " +
            "price_periodicity_type, transmitted_at, created_at, modified_at) VALUES " +
            "(5006, 1, 1, 7, 107, 'OFF-2026-000104', 'EXPIRED', 150000, 'XAF', 'MONTHLY', " +
            "'2026-01-13 10:00:00', '2026-01-06 00:00:00', '2026-01-06 00:00:00'), " +
            "(5007, 1, 1, 7, 107, 'OFF-2026-000105', 'EXPIRED', 150000, 'XAF', 'MONTHLY', NULL, " +
            "'2026-01-07 00:00:00', '2026-01-07 00:00:00')",
        // 5008: forwarded to B, and so received; 5001 is still buyer-signed, which B never sees
        "INSERT INTO T_OFFER(id, tenant_id, mandate_id, match_id, listing_id, number, status, price, currency_code, " +
            "price_periodicity_type, forwarded_at, created_at, modified_at) VALUES " +
            "(5008, 1, 1, 7, 107, 'OFF-2026-000106', 'WITH_AGENT', 150000, 'XAF', 'MONTHLY', " +
            "'2026-01-12 10:00:00', '2026-01-08 00:00:00', '2026-01-08 00:00:00')",
        "INSERT INTO T_OFFER_SIGNATURE(id, tenant_id, offer_id, role, decision, party_id, legal_name, legal_email, " +
            "decided_at) VALUES " +
            "(5102, 1, 5001, 'BUYER', 'SIGNED', 100, 'Synthetic Customer', 'customer@example.com', " +
            "'2026-01-11 10:00:00'), " +
            "(5101, 1, 5001, 'OWNER', 'SIGNED', 100, 'Synthetic Owner', 'owner@example.com', " +
            "'2026-01-12 10:00:00')",
    ],
)
class OfferRepositoryTest : TenantAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var dao: OfferRepository

    @Autowired
    private lateinit var signatureDao: OfferSignatureRepository

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @AfterTest
    fun cleanup() {
        TenantContext.remove()
    }

    @Test
    fun `received offers on a listing - only the received statuses, newest first`() {
        TenantContext.set(TENANT_ID)

        val offers = dao.findReceivedByListingId(
            listingId = 107L,
            statuses = OfferStatuses.RECEIVED,
            expired = OfferStatus.EXPIRED,
            page = PageRequest.of(0, 10),
        )

        // 5008 (WITH_AGENT), 5006 (expired after reaching the owner) and 5005 (OWNER_APPROVED); 5001 (BUYER_SIGNED) was
        // never forwarded, 5002 is on another listing and withdrawn, 5007 expired at the buyer stage
        assertEquals(listOf(5008L, 5006L, 5005L), offers.map { it.id })
    }

    @Test
    fun `received offers on a listing - the whole filtered set, not the page`() {
        TenantContext.set(TENANT_ID)

        val page = dao.findReceivedByListingId(
            107L,
            OfferStatuses.RECEIVED,
            OfferStatus.EXPIRED,
            PageRequest.of(0, 2),
        )

        assertEquals(2, page.size)
        assertEquals(3L, dao.countReceivedByListingId(107L, OfferStatuses.RECEIVED, OfferStatus.EXPIRED))
    }

    @Test
    fun `received offers on a listing - never another tenant's`() {
        TenantContext.set(TENANT_ID)

        assertEquals(
            emptyList(),
            dao.findReceivedByListingId(901L, OfferStatuses.RECEIVED, OfferStatus.EXPIRED, PageRequest.of(0, 10)),
        )
    }

    @Test
    fun `a mandate's offers in the statuses - the acceptance's closure candidates`() {
        TenantContext.set(TENANT_ID)

        val offers = dao.findByMandateIdAndStatusIn(
            mandateId = 1L,
            statuses = setOf(OfferStatus.BUYER_SIGNED, OfferStatus.OWNER_APPROVED),
        )

        assertEquals(setOf(5001L, 5005L), offers.map { it.id }.toSet())
    }

    @Test
    fun `the signatures of a page - oldest first`() {
        TenantContext.set(TENANT_ID)

        val signatures = signatureDao.findByOfferIdInOrderByDecidedAtAsc(listOf(5001L, 5005L))

        assertEquals(listOf(5102L, 5101L), signatures.map { it.id })
    }

    @Test
    fun `another tenant is not found`() {
        TenantContext.set(TENANT_ID)

        assertTrue(dao.findById(5004L).isEmpty)
    }

    @Test
    fun `the handoff indexes exist on the handoff columns`() {
        val indexes = mutableMapOf<String, String>()
        jdbc.query(
            "SELECT index_name, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS columns " +
                "FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'T_OFFER' " +
                "AND index_name IN ('I_OFFER_listing_status', 'I_OFFER_mandate_status', " +
                "'I_OFFER_status_owner_deadline') GROUP BY index_name",
        ) { rs ->
            indexes[rs.getString("index_name")] = rs.getString("columns")
        }

        assertEquals(
            mapOf(
                "I_OFFER_listing_status" to "tenant_id,listing_id,status",
                "I_OFFER_mandate_status" to "tenant_id,mandate_id,status",
                "I_OFFER_status_owner_deadline" to "tenant_id,status,owner_deadline",
            ),
            indexes,
        )
    }
}
