package com.wutsi.ndopify.web

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

/** Checks the one CSS and one JS bundle built from `src/main/assets/` by `build-assets.mjs`. */
class BundledAssetsTest {
    @Test
    fun cssBundleIsBuiltInOrder() {
        val css = resource("public/assets/dist/app.min.css")
        assertTrue(css.length > 10_000, "css bundle is ${css.length} bytes")
        assertTrue(css.contains(".site-header")) // styles.css, first
        assertTrue(css.contains(".audit-note")) // listing.css
        assertTrue(css.contains(".agent-card")) // proposal.css
        assertTrue(css.contains(".visit-address")) // visit.css
        assertTrue(css.contains(".review--reference")) // review.css
        assertTrue(css.contains(".confirm-panel")) // confirm-mandate.css, last
        assertTrue(css.indexOf(".site-header") < css.indexOf(".audit-note"))
        assertTrue(css.indexOf(".audit-note") < css.indexOf(".agent-card"))
        assertTrue(css.indexOf(".agent-card") < css.indexOf(".visit-address"))
        assertTrue(css.indexOf(".visit-address") < css.indexOf(".review--reference"))
        assertTrue(css.indexOf(".review--reference") < css.indexOf(".confirm-panel"))
    }

    @Test
    fun cssBundleHasTheVisitConfirmationRules() {
        val css = resource("public/assets/dist/app.min.css").replace(" ", "")
        assertTrue(css.contains(".proposal-next__visit{display:flex;flex:11100%;align-items:flex-start;gap:var(--space-md);margin:0}"))
        assertTrue(css.contains(".proposal-next__visit.icon{flex:none;margin-top:0.2em;color:var(--color-text-info)}") || css.contains(".proposal-next__visit.icon{flex:none;margin-top:.2em;color:var(--color-text-info)}"))
        assertTrue(css.contains(".answer-sheet.visit-request__fee{margin:0}"))
        val button = ".answer-sheet__btn{display:inline-flex;align-items:center;justify-content:center;gap:var(--space-sm)}"
        assertTrue(css.contains(button))
        // the later rule must not drop `width: 100%`
        assertTrue(css.indexOf(".answer-sheet__btn{width:100%}") < css.indexOf(button))
    }

    @Test
    fun jsBundleHasTheScriptsInOrder() {
        val js = resource("public/assets/dist/app.min.js")
        assertTrue(js.length > 10_000, "js bundle is ${js.length} bytes")
        assertTrue(js.contains("data-amount")) // main.js, first
        assertTrue(js.contains("data-lightbox")) // listing.js
        assertTrue(js.contains("data-visit-request-form")) // proposal.js
        assertTrue(js.contains("#cancel")) // visit.js, last
        assertTrue(js.indexOf("data-amount") < js.indexOf("data-lightbox"))
        assertTrue(js.indexOf("data-lightbox") < js.indexOf("data-visit-request-form"))
        assertTrue(js.indexOf("data-visit-request-form") < js.indexOf("#cancel"))
    }

    @Test
    fun `AC3 - the public listing's assistant replies speak of a bien`() {
        val js = resource("public/assets/dist/app.min.js")

        assertTrue(js.contains("Le bien a ses propres compteurs"))
        assertTrue(js.contains("Le bien est disponible"))
        assertFalse(js.contains("Le logement a ses propres compteurs"))
        assertFalse(js.contains("Le logement est disponible"))
    }

    @Test
    fun jsBundleRegistersTheServiceWorker() {
        assertTrue(resource("public/assets/dist/app.min.js").contains("serviceWorker"))
    }

    @Test
    fun `AC1 - a section has no own spacing and its section list owns the gap`() {
        val css = resource("public/assets/dist/app.min.css")
        val section = Regex("(?<![\\w.-])\\.section\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
        assertFalse(section.contains("padding:"), "no section padding: $section")
        assertFalse(section.contains("border"), "no section border: $section")
        val list = Regex("(?<![\\w.-])\\.section-list\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
        assertTrue(
            list.contains("display:flex") && list.contains("flex-direction:column") && list.contains("gap:var(--space-2xl)"),
            "the section list owns the 3rem gap: $list",
        )
        assertTrue(css.contains(".section>*+*{margin-top:var(--space-lg)}"), "the direct-child rhythm is space-lg")
        assertTrue(css.contains("[hidden]{display:none!important}"), "the global hidden rule ships")
        assertFalse(css.contains(".listing__section"), "no .listing__section rule remains")
        assertFalse(css.contains(".visit-block"), "no .visit-block rule remains")
    }

    @Test
    fun `AC3 - the section and sub-block headings share one scale`() {
        val css = resource("public/assets/dist/app.min.css")
        val h2 = Regex("(?<![\\w.-])h2\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
        val h3 = Regex("(?<![\\w.,-])h3(?:,[^{}]*)?\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
        assertTrue(h2.contains("font-size:var(--step-h3)"), "h2 at --step-h3: $h2")
        assertTrue(h3.contains("font-size:var(--step-h4)"), "h3 at --step-h4: $h3")
        listOf(".listing__section h2", ".listing__section h3", ".visit-state h2", ".visit-block h3").forEach {
            assertFalse(css.contains(it), "no override $it")
        }
    }

    @Test
    fun `AC6 - the marketing bands are renamed band and keep their look`() {
        val css = resource("public/assets/dist/app.min.css")
        val band = Regex("(?<![\\w.-])\\.band\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
        assertTrue(band.contains("padding:clamp("), "the band keeps its full-bleed padding: $band")
        assertTrue(band.contains("background:var(--color-bg-default)"), "the default band stays white")
        assertTrue(css.contains(".band--secondary{background:var(--color-bg-secondary)}"))
        assertTrue(css.contains(".band__head{margin-bottom:var(--space-xl)}"))
        assertTrue(css.contains(".band__head--prose{max-width:48rem}"))
        listOf(".section--default", ".section--secondary", ".section__head").forEach {
            assertFalse(css.contains(it), "no band rule keeps the old name $it")
        }
    }

    @Test
    fun `AC7 - the empty box and in-page section rules are ported`() {
        val css = resource("public/assets/dist/app.min.css")
        val empty = Regex("(?<![\\w.-])\\.section-empty\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
        assertTrue(
            empty.contains("padding:var(--space-xl)") &&
                empty.contains("background:var(--surface-low)") &&
                empty.contains("text-align:center"),
            "the empty box is the shared light box: $empty",
        )
        assertTrue(css.contains(".section-empty>*+*{margin-top:var(--space-md)}"))
        assertFalse(Regex("(?<![\\w.-])\\.answer\\{[^}]*border-top").containsMatchIn(css), "the answer has no border-top")
        val terms = Regex("(?<![\\w.-])\\.price-card__terms\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
        assertTrue(terms.contains("margin:0 0 var(--space-xl)"), "the price card terms keeps the answer spacing: $terms")
        assertTrue(css.contains(".visit-state .check-list .icon{color:var(--color-text-info)}"))
    }

    @Test
    fun `AC6 - the confirmation page styles are bundled on the shared tokens`() {
        val css = resource("public/assets/dist/app.min.css").replace(" ", "")
        assertTrue(css.contains(".confirm{max-width:42rem"))
        assertTrue(css.contains(".confirm-panel"))
        assertTrue(css.contains(".review--reference"))
        assertTrue(css.contains(".confirm-actions{display:flex;flex-direction:column-reverse"))
        assertTrue(css.contains("@media(min-width:640px){.confirm-actions{flex-direction:row"))
        assertTrue(css.contains(".confirmation__mark"))
        assertTrue(css.contains(".alert--warning{background:var(--color-bg-warning)"))
        assertTrue(css.contains(".alert--error{background:var(--color-bg-error)"))
        val hex = Regex("#[0-9a-fA-F]{3,8}\\b")
        listOf(
            Path.of("src/main/assets/css/confirm-mandate.css"),
            Path.of("src/main/assets/css/review.css"),
        ).forEach { file ->
            val text = Files.readString(file)
            assertFalse(hex.containsMatchIn(text), "no raw hex in $file: ${hex.find(text)?.value}")
        }
    }

    private fun resource(path: String): String =
        javaClass.classLoader.getResourceAsStream(path)?.use { it.readBytes().decodeToString() }
            ?: fail("missing classpath resource $path")
}
