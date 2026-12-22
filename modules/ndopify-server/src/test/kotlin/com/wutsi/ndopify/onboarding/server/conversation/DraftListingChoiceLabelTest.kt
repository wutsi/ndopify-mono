package com.wutsi.ndopify.onboarding.server.conversation

import kotlin.test.Test
import kotlin.test.assertEquals

class DraftListingChoiceLabelTest {
    @Test
    fun `AC1 and AC2 - the short choice label lists mandate number, compact price, owner first name and neighbourhood in order`() {
        assertEquals(
            "n° 203 · 150K · Étienne · Bastos",
            DraftListingChoiceLabel.of(203L, "150K", "Étienne", "Bastos"),
        )
        assertEquals(
            "n° 197 · 45M · Mireille · Bonapriso",
            DraftListingChoiceLabel.of(197L, "45M", "Mireille", "Bonapriso"),
        )
    }

    @Test
    fun `AC4 - a missing owner first name price or neighbourhood is omitted with its separator and the mandate number stays`() {
        assertEquals(
            "n° 203 · 150K · Bastos",
            DraftListingChoiceLabel.of(203L, "150K", null, "Bastos"),
        )
        assertEquals(
            "n° 204 · Étienne · Bastos",
            DraftListingChoiceLabel.of(204L, null, "Étienne", "Bastos"),
        )
        assertEquals(
            "n° 205 · 150K · Étienne",
            DraftListingChoiceLabel.of(205L, "150K", "Étienne", null),
        )
        assertEquals(
            "n° 206",
            DraftListingChoiceLabel.of(206L, " ", "", "  "),
        )
    }
}
