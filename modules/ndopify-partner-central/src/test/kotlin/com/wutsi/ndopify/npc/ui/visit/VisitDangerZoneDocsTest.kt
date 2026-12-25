package com.wutsi.ndopify.npc.ui.visit

import org.jsoup.Jsoup
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Pins story #887's fold-back into the design rule and the standing v2 prototype: the danger-zone exception no longer
 * lists cancelling a visit, and the prototype shows the same danger zone and no-show-only problem chooser as the page.
 * Reads repository files; none of these is deployed, so nothing on TEST can check them.
 */
class VisitDangerZoneDocsTest {
    private fun repoFile(path: String): String = File("../..", path).readText()

    private fun assertNoOldCopy(path: String, text: String) {
        listOf(
            "Je ne peux pas assurer cette visite",
            "Annuler la visite…",
            "confirmed-cancel",
            "window-cancel",
            "close-title-cancel",
        ).forEach { assertFalse(text.contains(it), "$path still says: $it") }
    }

    @Test
    fun `AC7 - the design rule and standing prototype follow`() {
        val patterns = repoFile("docs/references/design/patterns.md")
        val dangerZone = patterns.substringAfter("### Danger zone (placement)").substringBefore("## Confirmations")
        assertFalse(dangerZone.contains("Annuler la visite"), "the danger-zone rule still excepts cancelling a visit")
        assertTrue(dangerZone.contains("*Refuser la demande*"), "Refuser la demande stays in the visit panel")
        assertTrue(dangerZone.contains("*Déclarer l'absence*"), "Déclarer l'absence stays in the visit panel")

        val htmlPath = "docs/prototype/partner-central/v2/visit.html"
        val html = repoFile(htmlPath)
        assertNoOldCopy(htmlPath, html)
        val page = Jsoup.parse(html)
        assertEquals(1, page.select("#cancel-title").size)
        val zone = page.selectFirst("[data-visit-cancel]")!!
        assertTrue(zone.hasClass("section") && zone.hasClass("mandate-close"))
        assertEquals("cancel-title", zone.attr("aria-labelledby"))
        assertEquals("Annuler la visite", zone.selectFirst("h2#cancel-title")?.text())
        assertEquals(
            "La visite sera annulée ; le client est prévenu par e-mail.",
            zone.selectFirst("[data-close-lead]")!!.text().replace('\u00a0', ' '),
        )
        val link = zone.selectFirst("[data-close-open=cancel]")!!
        assertEquals("btn btn--danger", link.className())
        assertEquals("Annuler la visite", link.text())
        assertEquals("visit.html?id=7004&close=cancel#cancel-title", link.attr("href"))
        assertEquals("visit-cancel-form", link.attr("aria-controls"))
        val form = zone.selectFirst("form#visit-cancel-form")!!
        assertTrue(form.hasClass("alert") && form.hasClass("alert--warning"))
        assertEquals("cancel-title", form.attr("aria-labelledby"))
        assertNull(form.selectFirst("h2, .alert__title"))
        assertEquals("/visits/7004/cancel", form.attr("action"))
        assertNotNull(form.selectFirst("textarea#visit-cancel-reason[name=reason]"))
        assertEquals("Retour", form.selectFirst("[data-close-back]")?.text())
        assertEquals("visit.html?id=7004", form.selectFirst("[data-close-back]")?.attr("href"))
        assertNull(zone.nextElementSibling(), "the danger zone is the page's last section")

        val window = page.selectFirst("[data-panel=WINDOW]")!!
        assertNull(window.selectFirst("[data-close-open=cancel]"))
        assertNull(window.selectFirst("form[data-cancel-form]"))
        val chooser = window.selectFirst("[data-problem-chooser]")!!
        assertEquals(1, chooser.select(".visit-problem__choice").size)
        assertEquals("noshow", chooser.selectFirst("[data-close-open]")?.attr("data-close-open"))
        assertTrue(chooser.text().contains("Le client est absent ou ne répond pas"))
        assertTrue(chooser.text().contains("Le client ne répond pas"))

        val jsPath = "docs/prototype/partner-central/v2/assets/js/visit.js"
        val js = repoFile(jsPath)
        assertNoOldCopy(jsPath, js)
        assertTrue(js.contains("[data-close-lead]"), "the lead hides and returns with the confirmation")
        assertTrue(js.contains("if (lead) lead.hidden = true"))
        assertTrue(js.contains("if (lead) lead.hidden = false"))
        assertTrue(js.contains("problemChooser.hidden = now < noShowAt || !noshowForm.hidden"))
        assertTrue(
            js.contains(
                """${'$'}("[data-visit-cancel]").hidden = panel !== "CONFIRMED" && panel !== "WINDOW"""",
            ),
            "the prototype shows the danger zone only for CONFIRMED and WINDOW",
        )
        assertTrue(js.contains("openCloseFromQuery"), "the prototype emulates the server's ?close= routes")

        val readmePath = "docs/prototype/partner-central/v2/README.md"
        val readme = repoFile(readmePath)
        assertNoOldCopy(readmePath, readme)
        assertTrue(readme.contains("| `visit.html`, `assets/js/visit.js`, `README.md` (#887) |"))
        assertTrue(readme.contains("Cancelling a visit moves to the danger zone"))
        assertTrue(readme.contains("CONFIRMED visit: the danger-zone « Annuler la visite » link"))
    }
}
