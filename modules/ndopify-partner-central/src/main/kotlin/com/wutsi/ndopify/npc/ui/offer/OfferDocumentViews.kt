package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.mandate.dto.DocumentField
import com.wutsi.ndopify.mandate.dto.MandateDocument
import com.wutsi.ndopify.npc.ui.document.DocumentFieldLabels
import com.wutsi.ndopify.npc.ui.document.DocumentFieldValues
import com.wutsi.ndopify.npc.ui.document.MandateDocumentLabels
import com.wutsi.ndopify.offer.dto.OfferDocument
import com.wutsi.ndopify.web.core.service.TenantFormatter
import org.springframework.context.support.ResourceBundleMessageSource

/** One document an offer announces: its type, its title and its figures, never a file, a page, a path or a URL. */
data class OfferDocumentView(
    val typeLabel: String,
    val title: String,
    /** "Salaire net : 450K FCFA": each field's French label and formatted value, in the server's order. */
    val figures: List<String>,
)

/**
 * One document the offer form offers: the mandate document's id, its type and title ("Bulletin de paie — octobre
 * 2026") and the figures the AI read, never its file, pages or path.
 */
data class OfferDocumentChoiceView(
    val id: Long,
    /** The type's name, then the agent's title when it differs: "Bulletin de paie — octobre 2026". */
    val label: String,
    val figures: List<String>,
)

/**
 * Builds an announced document's view from ndopify-server's [OfferDocument], and a form choice from the mandate's
 * [MandateDocument]. The figures are the fields the AI read, labelled by [DocumentFieldLabels] and formatted by
 * [DocumentFieldValues]; the document's own text and path never reach the page (the DTO carries neither), and its
 * currency is the amounts' unit, never a row. The labels read the module's own `messages` bundle, the same one the
 * document pages use.
 */
object OfferDocumentViews {
    private val labels: DocumentFieldLabels by lazy {
        DocumentFieldLabels(
            ResourceBundleMessageSource().apply {
                setBasename("messages")
                setDefaultEncoding("UTF-8")
            },
        )
    }

    fun of(document: OfferDocument, formatter: TenantFormatter): OfferDocumentView =
        OfferDocumentView(
            typeLabel = MandateDocumentLabels.type(document.type),
            title = document.title,
            figures = figures(document.fields, formatter),
        )

    fun choice(document: MandateDocument, formatter: TenantFormatter): OfferDocumentChoiceView {
        val type = MandateDocumentLabels.type(document.type)
        val title = document.title.trim()
        return OfferDocumentChoiceView(
            id = document.id,
            label = if (title.isEmpty() || title == type) type else "$type — $title",
            figures = figures(document.fields, formatter),
        )
    }

    private fun figures(fields: List<DocumentField>, formatter: TenantFormatter): List<String> {
        val currency = fields.firstOrNull { it.key == DocumentFieldValues.CURRENCY }?.value
        return fields
            .filter { it.key !in DocumentFieldValues.HIDDEN && !it.value.isNullOrBlank() }
            .map {
                "${labels.label(it.key)} : ${DocumentFieldValues.of(it.key, it.value.orEmpty(), currency, formatter)}"
            }
    }
}
