package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.mandate.dto.DocumentStatus
import com.wutsi.ndopify.mandate.dto.DocumentType
import com.wutsi.ndopify.mandate.server.domain.MandateDocumentEntity
import com.wutsi.ndopify.mandate.server.service.MandateDocumentLabels
import com.wutsi.ndopify.mandate.server.service.MandateDocumentService
import com.wutsi.ndopify.mandate.server.service.document.DocumentDataCodec
import com.wutsi.ndopify.mandate.server.service.document.IdentityData
import org.springframework.stereotype.Component

@Component
class OfferPartyIdentityService(
    private val documents: MandateDocumentService,
    private val codec: DocumentDataCodec,
) {
    companion object {
        private val IDENTITY_TYPES = setOf(DocumentType.NATIONAL_ID, DocumentType.PASSPORT)
    }

    /**
     * The identity [mandateId] holds, as the final PDF prints it: the short type label and the last four
     * characters of the newest `EXTRACTED` national ID or passport that carries a number. Null when the mandate
     * holds none, when the document is not extracted, when its payload is unreadable, or when the number has
     * fewer than four characters. The full number never leaves this class.
     */
    fun identity(mandateId: Long): String? =
        documents.search(mandateId)
            .asSequence()
            .filter { it.status == DocumentStatus.EXTRACTED && it.type in IDENTITY_TYPES }
            .mapNotNull { document -> masked(document) }
            .firstOrNull()

    private fun masked(document: MandateDocumentEntity): String? {
        val data = codec.read(document.data, document.type, document.dataVersion) as? IdentityData
        val suffix = data?.number?.filterNot { it.isWhitespace() }?.takeLast(4)?.takeIf { it.length == 4 }
        return suffix?.let { last ->
            MandateDocumentLabels.identityTitle(document.type)?.let { label -> "$label •••• $last" }
        }
    }
}
