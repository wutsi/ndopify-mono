package com.wutsi.ndopify.offer.dto

import com.wutsi.ndopify.mandate.dto.DocumentField
import com.wutsi.ndopify.mandate.dto.DocumentType
import java.time.LocalDate

/**
 * A mandate document an offer announces: its current type, title and extracted figures. The offer references the
 * document by id, so a document replaced or re-read later changes what the offer shows; a document that no longer
 * exists is left out. Never a page, a path nor a storage URL.
 */
data class OfferDocument(
    val type: DocumentType = DocumentType.UNKNOWN,
    val title: String = "",
    val fields: List<DocumentField> = emptyList(),
    val issuedAt: LocalDate? = null,
    val expiresAt: LocalDate? = null,
)
