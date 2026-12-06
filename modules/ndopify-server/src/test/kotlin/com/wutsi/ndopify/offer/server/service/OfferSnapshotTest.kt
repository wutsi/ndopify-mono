package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.mandate.dto.DocumentField
import com.wutsi.ndopify.mandate.dto.DocumentType
import com.wutsi.ndopify.offer.dto.OfferDocument
import com.wutsi.ndopify.util.jpa.JsonHelper
import tools.jackson.databind.json.JsonMapper
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** The documents an offer froze at sending, kept as JSON: their projection only, never a file. */
class OfferSnapshotTest {
    private val json = JsonHelper(JsonMapper.builder().build())

    private val snapshot = OfferSnapshot(
        documents = listOf(
            OfferDocument(
                type = DocumentType.PAY_SLIP,
                title = "Bulletin de paie",
                fields = listOf(DocumentField(key = "grossSalary", value = "500000", confidence = 0.9)),
                issuedAt = LocalDate.of(2026, 8, 1),
                expiresAt = LocalDate.of(2027, 8, 1),
            ),
            OfferDocument(type = DocumentType.LAND_TITLE, title = "Titre foncier"),
        ),
    )

    @Test
    fun `round-trips the documents`() {
        val read = OfferSnapshot.read(snapshot.write(json), json)

        assertEquals(snapshot, read)
    }

    @Test
    fun `never serialises an id, a page, a path or a URL`() {
        val text = snapshot.write(json)

        listOf("\"id\"", "\"documentId\"", "\"pages\"", "\"path\"", "\"url\"", "\"data\"").forEach { key ->
            assertFalse(text.contains(key), key)
        }
    }

    @Test
    fun `no snapshot reads as null`() {
        assertNull(OfferSnapshot.read(null, json))
        assertNull(OfferSnapshot.read("", json))
    }
}
