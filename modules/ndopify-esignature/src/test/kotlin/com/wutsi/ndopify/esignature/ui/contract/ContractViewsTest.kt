package com.wutsi.ndopify.esignature.ui.contract

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.wutsi.ndopify.contract.dto.ContractRenewal
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.esignature.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.esignature.service.TenantFixtures.TENANT
import com.wutsi.ndopify.esignature.ui.sign.SignFixtures
import com.wutsi.ndopify.esignature.ui.sign.SignFixtures.CONTRACT
import com.wutsi.ndopify.esignature.ui.sign.SignFixtures.NOW
import com.wutsi.ndopify.esignature.ui.signin.PendingSignIn
import com.wutsi.ndopify.web.core.service.TenantContext
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ContractViewsTest {
    private val tenantContext = mock<TenantContext> {
        on { getTenant() } doReturn TENANT
    }
    private val views = ContractViews(tenantContext, Clock.fixed(NOW, ZoneOffset.UTC))
    private val pending = PendingSignIn(
        linkKey = "contract:cp-customer",
        email = "carine@example.com",
        expiresAt = NOW.toEpochMilli() + 300_000,
    )

    private val signed = CONTRACT.copy(
        status = ContractStatus.SIGNED,
        signedAt = Date.from(Instant.parse("2026-09-24T13:32:00Z")),
        validUntil = Date.from(Instant.parse("2027-03-24T13:32:00Z")),
        autoRenewal = true,
        renewalHistory = listOf(
            ContractRenewal(
                Date.from(Instant.parse("2026-09-24T13:32:00Z")),
                Date.from(Instant.parse("2027-03-24T13:32:00Z")),
            ),
            ContractRenewal(
                Date.from(Instant.parse("2027-03-24T13:32:00Z")),
                Date.from(Instant.parse("2027-09-24T13:32:00Z")),
            ),
        ),
    )

    @Test
    fun `intro carries nothing of the contract and the code step carries the masked address`() {
        val intro = views.intro()
        assertEquals(ContractView.STEP_INTRO, intro.step)
        assertNull(intro.contractType)
        assertNull(intro.contractNumber)
        assertNull(intro.validUntil)
        assertNull(intro.renewalHistory)

        val code = views.code(pending)
        assertEquals(ContractView.STEP_CODE, code.step)
        assertEquals("ca•••@example.com", code.maskedEmail)
        assertEquals("14:37", code.codeExpiresAt)
        assertNull(code.contractType)
        assertNull(code.contractNumber)
        assertNull(code.renewalHistory)
    }

    @Test
    fun `AC6 - a signed contract shows its type, reference, dates, renewal state and history`() {
        val view = views.build(signed)

        assertEquals(ContractView.STEP_CONTRACT, view.step)
        assertEquals("Mandat de recherche", view.contractType)
        assertEquals("MNDT-2026-000042", view.contractNumber)
        assertEquals(FORMATTER.date(signed.signedAt!!), view.signedAt)
        assertEquals(FORMATTER.date(signed.validUntil!!), view.validUntil)
        assertTrue(view.renewalActive)
        assertFalse(view.renewalEnded)
        assertEquals(
            "Renouvelé le ${FORMATTER.date(Date.from(Instant.parse("2026-09-24T13:32:00Z")))} jusqu'au " +
                "${FORMATTER.date(Date.from(Instant.parse("2027-03-24T13:32:00Z")))}\n" +
                "Renouvelé le ${FORMATTER.date(Date.from(Instant.parse("2027-03-24T13:32:00Z")))} jusqu'au " +
                "${FORMATTER.date(Date.from(Instant.parse("2027-09-24T13:32:00Z")))}",
            view.renewalHistory,
        )
    }

    @Test
    fun `AC6 - auto-renewal off and ended variants`() {
        val off = views.build(signed.copy(autoRenewal = false))
        assertFalse(off.renewalActive)
        assertFalse(off.renewalEnded)

        val ended = views.build(signed.copy(renewalEnded = true))
        assertFalse(ended.renewalActive)
        assertTrue(ended.renewalEnded)
    }

    @Test
    fun `AC6 - an unknown or unsigned contract is unavailable`() {
        for (contract in listOf(null, CONTRACT)) {
            val view = views.build(contract)

            assertEquals(ContractView.STEP_UNAVAILABLE, view.step)
            assertNull(view.contractType)
            assertNull(view.contractNumber)
            assertNull(view.validUntil)
            assertNull(view.renewalHistory)
            assertNull(view.maskedEmail)
        }
    }

    @Test
    fun `AC2 - a signed auto-renewal contract before its end date can stop`() {
        val contract = SignFixtures.signed().copy(
            status = ContractStatus.SIGNED,
            signedAt = Date.from(Instant.parse("2026-09-24T10:00:00Z")),
            validUntil = Date.from(Instant.parse("2027-03-24T10:00:00Z")),
            autoRenewal = true,
        )
        val view = views.build(contract)

        assertTrue(view.stopAvailable)
        assertNull(view.stop)
    }

    @Test
    fun `AC3 - an off, ended or past contract cannot stop`() {
        val signed = SignFixtures.signed().copy(
            status = ContractStatus.SIGNED,
            signedAt = Date.from(Instant.parse("2026-09-24T10:00:00Z")),
            validUntil = Date.from(Instant.parse("2027-03-24T10:00:00Z")),
            autoRenewal = true,
        )
        assertFalse(views.build(signed.copy(autoRenewal = false)).stopAvailable)
        assertFalse(views.build(signed.copy(renewalEnded = true)).stopAvailable)
        assertFalse(views.build(signed.copy(validUntil = Date.from(Instant.parse("2026-10-01T10:00:00Z")))).stopAvailable)
    }

    @Test
    fun `AC2 - the stop step is normalized and an unknown one ignored`() {
        val contract = SignFixtures.signed().copy(
            status = ContractStatus.SIGNED,
            signedAt = Date.from(Instant.parse("2026-09-24T10:00:00Z")),
            validUntil = Date.from(Instant.parse("2027-03-24T10:00:00Z")),
            autoRenewal = false,
        )
        assertEquals("done", views.build(contract, ContractView.STOP_DONE).stop)
        assertEquals("failed", views.build(contract, ContractView.STOP_FAILED).stop)
        assertNull(views.build(contract, "whatever").stop)
    }
}
