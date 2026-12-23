package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.mandate.dto.MandateType
import kotlin.test.Test
import kotlin.test.assertEquals

class MandateTypeEmojiTest {
    @Test
    fun `every mandate type maps to its approved emoji`() {
        assertEquals(
            mapOf(
                MandateType.UNKNOWN to "📋",
                MandateType.SEARCH to "🔍",
                MandateType.LISTING to "🔑",
            ),
            MandateType.entries.associateWith { MandateTypeEmoji.of(it) },
        )
    }
}
