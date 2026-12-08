package com.wutsi.ndopify.mandate.server.mapper

import com.wutsi.ndopify.mandate.dto.DocumentStatus
import com.wutsi.ndopify.mandate.dto.DocumentType
import com.wutsi.ndopify.mandate.server.domain.MandateDocumentEntity
import com.wutsi.ndopify.mandate.server.service.document.DocumentData
import com.wutsi.ndopify.mandate.server.service.document.DocumentDataCodec
import com.wutsi.ndopify.mandate.server.service.document.LandTitle
import com.wutsi.ndopify.mandate.server.service.document.NationalId
import com.wutsi.ndopify.mandate.server.service.document.Passport
import com.wutsi.ndopify.util.jpa.JsonHelper
import tools.jackson.databind.json.JsonMapper
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Projects a mandate document's extracted data: an identity number is masked, every other field as read. */
class MandateDocumentMapperTest {
    private val codec = DocumentDataCodec(JsonHelper(JsonMapper.builder().build()))
    private val mapper = MandateDocumentMapper(codec)

    private fun document(type: DocumentType, data: DocumentData) = MandateDocumentEntity(
        type = type,
        status = DocumentStatus.EXTRACTED,
        data = codec.write(data),
        dataVersion = codec.version(),
    )

    @Test
    fun `toFields - an identity number is masked and keeps its confidence`() {
        val entity = document(
            DocumentType.NATIONAL_ID,
            NationalId(
                detectedType = "NATIONAL_ID", number = "AA 0000 6789", firstName = "Synthetic",
                lastName = "Person", valid = true, confidence = 0.9,
                fieldConfidences = mapOf("number" to 0.9),
            ),
        )
        val number = mapper.toMandateDocument(entity, emptyList()).fields.first { it.key == "number" }
        assertEquals("•••• 6789", number.value)
        assertEquals(0.9, number.confidence)
    }

    @Test
    fun `toFields - a passport number is masked`() {
        val entity = document(
            DocumentType.PASSPORT,
            Passport(
                detectedType = "PASSPORT", number = "AB 12345678", firstName = "Synthetic",
                lastName = "Person", valid = true,
            ),
        )
        assertEquals(
            "•••• 5678",
            mapper.toMandateDocument(entity, emptyList()).fields.first { it.key == "number" }.value,
        )
    }

    @Test
    fun `toFields - a short identity number is omitted`() {
        val entity = document(
            DocumentType.NATIONAL_ID,
            NationalId(
                detectedType = "NATIONAL_ID", number = "AA1", firstName = "Synthetic",
                lastName = "Person", valid = true,
            ),
        )
        assertTrue(mapper.toMandateDocument(entity, emptyList()).fields.none { it.key == "number" })
    }

    @Test
    fun `toFields - a land title's titleNumber is not masked`() {
        val entity = document(
            DocumentType.LAND_TITLE,
            LandTitle(detectedType = "LAND_TITLE", titleNumber = "TF-1", valid = true),
        )
        assertEquals(
            "TF-1",
            mapper.toMandateDocument(entity, emptyList()).fields.first { it.key == "titleNumber" }.value,
        )
    }
}
