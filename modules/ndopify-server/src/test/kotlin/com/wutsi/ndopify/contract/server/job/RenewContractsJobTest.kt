package com.wutsi.ndopify.contract.server.job

import com.wutsi.ndopify.BaseEndpointIntegrationTest
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.server.event.ContractRenewedEvent
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.event.ApplicationEvents
import org.springframework.test.context.event.RecordApplicationEvents
import org.springframework.test.context.jdbc.Sql
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RecordApplicationEvents
@Sql(value = ["/db/test/clean.sql", "/db/test/contract/RenewContractsJob.sql"])
class RenewContractsJobTest : BaseEndpointIntegrationTest() {
    @Autowired
    private lateinit var jobs: ContractJobs

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Autowired
    private lateinit var events: ApplicationEvents

    private data class Renewal(val renewedAt: Date, val validUntil: Date)

    @Test
    fun `AC1 AC2 AC4 - renews every due term once and leaves the other contracts alone`() {
        jobs.renew()

        assertEquals(
            mapOf("c-1" to 1, "c-2" to 2, "c-4" to 1),
            events.stream(ContractRenewedEvent::class.java).toList().groupingBy { it.contractId }.eachCount(),
        )

        assertEquals(listOf(1, 2, 0, 1, 0, 0, 0), listOf("c-1", "c-2", "c-3", "c-4", "c-5", "c-6", "c-7").map(::renewalCount))

        val renewals = renewals("c-2")
        assertEquals(2, renewals.size)
        assertEquals(renewals[0].validUntil, renewals[1].renewedAt)
        val end = contract("c-2").validUntil!!
        assertEquals(renewals[1].validUntil, end)
        assertTrue(end.after(Date()))

        // A renewal never changes the contract's number or its stored content and signed PDF
        assertEquals(
            mapOf(
                "c-1" to Content(
                    "MNDT-2025-000001",
                    "https://s.com/c-1.html",
                    "hash-c-1",
                    "https://s.com/c-1.pdf",
                    "signed-hash-c-1",
                ),
                "c-2" to Content(
                    "BAIL-2025-000002",
                    "https://s.com/c-2.html",
                    "hash-c-2",
                    "https://s.com/c-2.pdf",
                    "signed-hash-c-2",
                ),
                "c-4" to Content(
                    "MNDT-2025-000004",
                    "https://s.com/c-4.html",
                    "hash-c-4",
                    "https://s.com/c-4.pdf",
                    "signed-hash-c-4",
                ),
            ),
            listOf("c-1", "c-2", "c-4").associateWith(::content),
        )

        assertEquals(
            mapOf(
                "c-1" to ContractStatus.SIGNED,
                "c-2" to ContractStatus.SIGNED,
                "c-3" to ContractStatus.SIGNED,
                "c-4" to ContractStatus.SIGNED,
                "c-5" to ContractStatus.SIGNED,
                "c-6" to ContractStatus.SIGNED,
                "c-7" to ContractStatus.CANCELLED,
            ),
            statuses(),
        )

        events.clear()
        jobs.renew()

        assertEquals(0, events.stream(ContractRenewedEvent::class.java).count())
        assertEquals(4, jdbc.queryForObject("SELECT COUNT(*) FROM T_CONTRACT_RENEWAL", Int::class.java))
        assertEquals(ContractStatus.CANCELLED, statuses()["c-7"])
    }

    @Test
    fun `AC3 AC4 - an off contract and a closed mandate's contract expire while a renewable one is left to the renewal job`() {
        jobs.expire()

        assertEquals(
            mapOf(
                "c-1" to ContractStatus.SIGNED,
                "c-2" to ContractStatus.SIGNED,
                "c-3" to ContractStatus.EXPIRED,
                "c-4" to ContractStatus.SIGNED,
                "c-5" to ContractStatus.EXPIRED,
                "c-6" to ContractStatus.SIGNED,
                "c-7" to ContractStatus.CANCELLED,
            ),
            statuses(),
        )
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM T_CONTRACT_RENEWAL", Int::class.java))
    }

    private fun renewals(contractId: String): List<Renewal> =
        jdbc.query(
            "SELECT renewed_at, valid_until FROM T_CONTRACT_RENEWAL WHERE contract_id = ? ORDER BY renewed_at",
            { rs, _ -> Renewal(rs.getTimestamp("renewed_at"), rs.getTimestamp("valid_until")) },
            contractId,
        )

    private fun renewalCount(contractId: String): Int =
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM T_CONTRACT_RENEWAL WHERE contract_id = ?",
            Int::class.java,
            contractId,
        )!!

    private data class ContractRow(
        val validUntil: Date?,
        val number: String,
        val contentUrl: String?,
        val contentHash: String?,
        val signedContentUrl: String?,
        val signedContentHash: String?,
    )

    private data class Content(
        val number: String,
        val contentUrl: String?,
        val contentHash: String?,
        val signedContentUrl: String?,
        val signedContentHash: String?,
    )

    private fun contract(id: String): ContractRow =
        jdbc.queryForObject(
            "SELECT valid_until, number, content_url, content_hash, signed_content_url, signed_content_hash " +
                "FROM T_CONTRACT WHERE id = ?",
            { rs, _ ->
                ContractRow(
                    rs.getTimestamp("valid_until"),
                    rs.getString("number"),
                    rs.getString("content_url"),
                    rs.getString("content_hash"),
                    rs.getString("signed_content_url"),
                    rs.getString("signed_content_hash"),
                )
            },
            id,
        )!!

    private fun content(id: String): Content {
        val row = contract(id)
        return Content(row.number, row.contentUrl, row.contentHash, row.signedContentUrl, row.signedContentHash)
    }

    // Read with SQL rather than the repository, whose queries are filtered by the tenant
    private fun statuses(): Map<String, ContractStatus> =
        jdbc.queryForList("SELECT id, status FROM T_CONTRACT").associate { row ->
            row["id"] as String to ContractStatus.valueOf(row["status"] as String)
        }
}
