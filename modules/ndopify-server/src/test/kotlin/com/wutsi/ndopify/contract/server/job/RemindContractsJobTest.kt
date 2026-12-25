package com.wutsi.ndopify.contract.server.job

import com.wutsi.ndopify.BaseEndpointIntegrationTest
import com.wutsi.ndopify.contract.server.event.ContractRenewalReminderEvent
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.event.ApplicationEvents
import org.springframework.test.context.event.RecordApplicationEvents
import org.springframework.test.context.jdbc.Sql
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@RecordApplicationEvents
@Sql(value = ["/db/test/clean.sql", "/db/test/contract/RemindContractsJob.sql"])
class RemindContractsJobTest : BaseEndpointIntegrationTest() {
    @Autowired
    private lateinit var jobs: ContractJobs

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Autowired
    private lateinit var events: ApplicationEvents

    @Test
    fun `AC5 AC6 - reminds each due contract once per term and leaves the others alone`() {
        jobs.remind()

        assertEquals(
            mapOf("c-1" to 1, "c-7" to 1, "c-8" to 1, "c-9" to 1),
            events.stream(ContractRenewalReminderEvent::class.java).toList()
                .groupingBy { it.contractId }.eachCount(),
        )

        for (id in listOf("c-1", "c-7", "c-8", "c-9")) {
            val row = reminder(id)
            assertNotNull(row.second, "$id has been reminded")
            assertEquals(row.first, row.second, "$id reminded for its current end date")
        }
        for (id in listOf("c-2", "c-4", "c-5", "c-6", "c-10")) {
            val row = reminder(id)
            assertNull(row.second, "$id is not reminded")
        }
        assertEquals(reminder("c-3").first, reminder("c-3").second, "c-3 keeps its earlier reminded end date")

        val ids = listOf("c-1", "c-2", "c-3", "c-4", "c-5", "c-6", "c-7", "c-8", "c-9", "c-10")
        val before = ids.associateWith(::reminder)
        events.clear()
        jobs.remind()

        assertEquals(0, events.stream(ContractRenewalReminderEvent::class.java).count())
        assertEquals(before, ids.associateWith(::reminder))
    }

    // Read with SQL rather than the repository, whose queries are filtered by the tenant
    private fun reminder(contractId: String): Pair<Date?, Date?> =
        jdbc.queryForObject(
            "SELECT valid_until, renewal_reminder_for FROM T_CONTRACT WHERE id = ?",
            { rs, _ -> Pair(rs.getTimestamp("valid_until"), rs.getTimestamp("renewal_reminder_for")) },
            contractId,
        )!!
}
