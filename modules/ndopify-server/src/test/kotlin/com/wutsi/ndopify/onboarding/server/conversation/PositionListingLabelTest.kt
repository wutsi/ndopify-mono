package com.wutsi.ndopify.onboarding.server.conversation

import kotlin.test.Test
import kotlin.test.assertEquals

class PositionListingLabelTest {
    @Test
    fun `AC2 - identity renders type, neighbourhood, mandate number, owner and compact price and omits missing fragments without null or ids`() {
        assertEquals(
            "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois",
            PositionListingLabel.identity(
                typeLabel = "Appartement",
                neighbourhood = "Bastos",
                mandateId = 203L,
                ownerName = "Étienne Nkoulou",
                price = "150K FCFA / mois",
            ),
        )
        assertEquals(
            "Maison, Bonapriso · mandat n° 197 · Mireille Ebongue · 45M FCFA",
            PositionListingLabel.identity(
                typeLabel = "Maison",
                neighbourhood = "Bonapriso",
                mandateId = 197L,
                ownerName = "Mireille Ebongue",
                price = "45M FCFA",
            ),
        )
        assertEquals(
            "Appartement · mandat n° 203 · Étienne Nkoulou",
            PositionListingLabel.identity(
                typeLabel = "Appartement",
                neighbourhood = null,
                mandateId = 203L,
                ownerName = "Étienne Nkoulou",
                price = null,
            ),
        )
        assertEquals(
            "Bastos · mandat n° 203 · 150K FCFA / mois",
            PositionListingLabel.identity(
                typeLabel = " ",
                neighbourhood = "Bastos",
                mandateId = 203L,
                ownerName = "",
                price = "150K FCFA / mois",
            ),
        )
        assertEquals(
            "mandat n° 203",
            PositionListingLabel.identity(
                typeLabel = null,
                neighbourhood = null,
                mandateId = 203L,
                ownerName = null,
                price = null,
            ),
        )
    }

    @Test
    fun `AC5 - choice labels carry the written position status`() {
        val identity = "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois"
        assertEquals(
            "$identity — position non enregistrée",
            PositionListingLabel.choiceLabel(identity, hasPosition = false),
        )
        assertEquals(
            "$identity — position enregistrée",
            PositionListingLabel.choiceLabel(identity, hasPosition = true),
        )
    }
}
