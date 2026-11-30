package com.wutsi.ndopify.mandate.server.mail

import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import kotlin.test.Test
import kotlin.test.assertEquals

/** The co-brokerage line of the match e-mail: the listing agent's share and, when it can be computed, its estimate. */
class MandateMailLabelsTest {
    private val formatter = TenantFormatter(
        TenantEntity(
            id = 1L,
            locales = listOf("fr-CM"),
            currencyCode = "XAF",
            currencySymbol = "FCFA",
            timeZone = "Africa/Douala",
        ),
    )

    @Test
    fun `coBrokerage reads the listing agent's share and estimate`() {
        assertEquals(
            "Co-courtage de l'agent du bien : 50 % — 150K FCFA",
            MandateMailLabels.coBrokerage(CoBrokerage(50, Money(150_000, "XAF"), Money(1_500_000, "XAF")), formatter),
        )
        assertEquals(
            "Co-courtage de l'agent du bien : 50 %",
            MandateMailLabels.coBrokerage(CoBrokerage(50), formatter),
        )
    }
}
