package com.wutsi.ndopify.mandate.server.mail

import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.server.service.CoBrokerageEstimates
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

    @Test
    fun `AC3 - the co-brokerage line carries the rounded estimate`() {
        val offer = CoBrokerageEstimates.of(50, 8.33, 2_940_000, "XAF")

        assertEquals(
            "Co-courtage de l'agent du bien : 50 % — 123K FCFA",
            MandateMailLabels.coBrokerage(offer, formatter),
        )
    }

    @Test
    fun `AC1 - a mandate subject ends with its mandate number`() {
        assertEquals(
            "Votre visite du 12/01/2027 est confirmée · mandat 12",
            MandateMailLabels.mandateSubject("Votre visite du 12/01/2027 est confirmée", 12L),
        )
    }

    @Test
    fun `AC6 - a digest subject lists every distinct mandate number once in ascending order`() {
        assertEquals(
            "Ndopify: 2 nouveaux biens correspondent à vos recherches · mandats 12, 16",
            MandateMailLabels.mandateSubject(
                "Ndopify: 2 nouveaux biens correspondent à vos recherches",
                listOf(16L, 12L, 16L),
            ),
        )
        assertEquals(
            "Ndopify: 1 nouveau bien correspond à vos recherches · mandat 12",
            MandateMailLabels.mandateSubject(
                "Ndopify: 1 nouveau bien correspond à vos recherches",
                listOf(12L),
            ),
        )
    }
}
