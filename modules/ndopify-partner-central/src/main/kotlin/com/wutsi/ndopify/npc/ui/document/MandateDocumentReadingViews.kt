package com.wutsi.ndopify.npc.ui.document

import com.wutsi.ndopify.mandate.dto.DocumentStatus
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateDocument
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.npc.ui.common.ReviewRowView
import com.wutsi.ndopify.web.core.service.TenantFormatter
import java.time.LocalDate

/**
 * Builds what was read on a document from ndopify-server's [MandateDocument]: its fields (labelled by
 * [DocumentFieldLabels] and formatted by [DocumentFieldValues], never the raw JSON nor a confidence), the hint of a
 * document still waiting for its reading, one instruction per problem code of a FAILED one, and the notice of a piece
 * expired before [today]. Only an EXTRACTED document shows field rows: a waiting or failed one never does (#331's
 * criteria 5 and 6), even when its payload still carries fields.
 *
 * `DOCUMENT_EXPIRED` is a warning, not an instruction: the expiry notice is the same whether the piece was already
 * expired at extraction or has expired since, and the code never appears in [DocumentReadingView.problems].
 */
object MandateDocumentReadingViews {
    private const val WAITING_UPLOADED = "Document reçu. Sa lecture démarre d'elle-même ; ses données s'afficheront ici."
    private const val WAITING_EXTRACTING = "Lecture en cours : ses données s'afficheront ici."
    private const val FIND_A_VALID_ONE = "Remplacez ses pages par celles d'une pièce valide, ou supprimez-la."
    private const val CLOSED = "Mandat fermé : cette pièce reste consultable telle quelle."
    private const val CANCELLED = "Mandat annulé : cette pièce reste consultable telle quelle."

    private const val EXPIRED = "DOCUMENT_EXPIRED"

    fun of(
        mandate: Mandate,
        document: MandateDocument,
        formatter: TenantFormatter,
        labels: DocumentFieldLabels,
        today: LocalDate,
    ): DocumentReadingView {
        val currency = document.fields.firstOrNull { it.key == DocumentFieldValues.CURRENCY }?.value
        val rows = if (document.status == DocumentStatus.EXTRACTED) {
            document.fields
                .filter { it.key !in DocumentFieldValues.HIDDEN && !it.value.isNullOrBlank() }
                .map {
                    ReviewRowView(
                        label = labels.label(it.key),
                        value = DocumentFieldValues.of(it.key, it.value.orEmpty(), currency, formatter),
                    )
                }
        } else {
            emptyList()
        }
        val waiting = when (document.status) {
            DocumentStatus.UPLOADED -> WAITING_UPLOADED
            DocumentStatus.EXTRACTING -> WAITING_EXTRACTING
            else -> null
        }
        val expiry = document.expiresAt
            ?.takeIf { it.isBefore(today) }
            ?.let {
                DocumentExpiryView(date = formatter.date(it), wayOut = wayOut(mandate))
            }
        val problems = if (document.status == DocumentStatus.FAILED) {
            document.problemCodes
                .filter { it != EXPIRED }
                .map(labels::instruction)
                .ifEmpty { listOf(labels.instruction(null)) }
        } else {
            emptyList()
        }
        return DocumentReadingView(
            waiting = waiting,
            expiry = expiry,
            noData = rows.isEmpty() && problems.isEmpty() && waiting == null,
            problems = problems,
            rows = rows,
        )
    }

    /** What the agent can do about an expired piece; a closed or cancelled mandate offers no action of its own. */
    private fun wayOut(mandate: Mandate): String = when {
        MandateDocumentRules.writable(mandate) -> FIND_A_VALID_ONE
        mandate.status == MandateStatus.CANCELLED -> CANCELLED
        else -> CLOSED
    }
}
