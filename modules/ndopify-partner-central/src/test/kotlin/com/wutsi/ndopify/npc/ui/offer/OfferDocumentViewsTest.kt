package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.mandate.dto.DocumentField
import com.wutsi.ndopify.mandate.dto.DocumentType
import com.wutsi.ndopify.npc.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.DOCUMENT
import com.wutsi.ndopify.offer.dto.OfferDocument
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class OfferDocumentViewsTest {
    @Test
    fun `a payslip reads its type, its title and its figures`() {
        val view = OfferDocumentViews.of(DOCUMENT, FORMATTER)

        assertEquals("Bulletin de paie", view.typeLabel)
        assertEquals("Bulletin de paie — octobre 2026", view.title)
        assertEquals(
            listOf("Mois de paie : Octobre 2026", "Salaire net : " + FORMATTER.compactMoney(450_000, "XAF")),
            view.figures,
        )
    }

    @Test
    fun `a hidden or blank field has no figure`() {
        val view = OfferDocumentViews.of(
            OfferDocument(
                type = DocumentType.OTHER,
                title = "Relevé bancaire",
                fields = listOf(
                    DocumentField("currency", "XAF"),
                    DocumentField("accountLast4", "0123"),
                    DocumentField("owners", "  "),
                    DocumentField("amount", "12000000"),
                ),
            ),
            FORMATTER,
        )

        assertEquals(
            listOf("Compte : •••• 0123", "Montant : " + FORMATTER.compactMoney(12_000_000, "XAF")),
            view.figures,
        )
    }

    @Test
    fun `a document without figures has none`() {
        val view = OfferDocumentViews.of(OfferDocument(type = DocumentType.OTHER, title = "Document"), FORMATTER)

        assertEquals(emptyList(), view.figures)
    }

    @Test
    fun `a form choice carries its id, its type and title and its figures`() {
        val view = OfferDocumentViews.choice(
            com.wutsi.ndopify.mandate.dto.MandateDocument(
                id = 7,
                type = DocumentType.PAY_SLIP,
                title = "octobre 2026",
                fields = listOf(
                    DocumentField("netSalary", "450000"),
                    DocumentField("currency", "XAF"),
                ),
            ),
            FORMATTER,
        )

        assertEquals(7L, view.id)
        assertEquals("Bulletin de paie — octobre 2026", view.label)
        assertEquals(listOf("Salaire net : " + FORMATTER.compactMoney(450_000, "XAF")), view.figures)
    }
}
