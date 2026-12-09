package com.wutsi.ndopify.npc

import org.junit.jupiter.api.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

/** Checks the classpath bundles built by `build-assets.mjs` during `generate-resources`. */
class BundledAssetsTest {
    @Test
    fun cssBundleIsBuiltInOrder() {
        val css = resource("public/assets/dist/app.min.css")
        assertTrue(css.length > 10_000, "css bundle is ${css.length} bytes")
        assertTrue(css.contains(".site-header")) // partner-central.css, first
        assertTrue(css.contains(".connect-steps")) // telegram.css, last
        assertTrue(css.indexOf(".site-header") < css.indexOf(".connect-steps"))
        assertTrue(css.contains(".co-brokerage")) // home.css: the mandate page's co-brokerage section
    }

    @Test
    fun alertTitlesAreBodySizeWhateverTheirHeadingLevel() {
        val css = resource("public/assets/dist/app.min.css")
        assertTrue(Regex("\\.alert__title\\{[^}]*--step-body").containsMatchIn(css), "the .alert__title rule is body-size")
        assertFalse(Regex("h[12]\\.alert__title").containsMatchIn(css), "no heading-level alert-title size override")
    }

    @Test
    fun theMandateCardActivityLineCentresItsIconOnTheText() {
        val css = resource("public/assets/dist/app.min.css")
        assertTrue(
            Regex("\\.mandate-card__search-stats[^{}]*\\{[^}]*align-items:center").containsMatchIn(css),
            "the card's activity line centres its icon on its text",
        )
        assertTrue(
            Regex("\\.search-stats>a[^{}]*\\{[^}]*min-height:var\\(--target\\)").containsMatchIn(css),
            "the activity line's link keeps its 44px tap target",
        )
    }

    @Test
    fun theMandatePageBandCardsAndFactsShipScoped() {
        val css = resource("public/assets/dist/app.min.css")
        val band = Regex("\\[data-page=mandate\\] \\.listing-stats\\{([^}]*)\\}").find(css)?.groupValues?.get(1)
        assertTrue(
            band != null && band.contains("max-width:none") && band.contains("background:var(--color-surface-alt)"),
            "the activity band is scoped to the mandate page and spans its section",
        )
        val plain = Regex("(?<![\\w\\]\\s-])\\.listing-stats\\{([^}]*)\\}").findAll(css).map { it.groupValues[1] }.toList()
        assertTrue(plain.isNotEmpty() && plain.none { it.contains("background") }, "the plain activity line keeps no band")
        assertTrue(css.contains(".match,.proposal-card{"), "the client card shares the match card's box")
        assertTrue(
            Regex("\\.match__title,\\.proposal-card \\.assignment__type\\{[^}]*--step-body").containsMatchIn(css),
            "the client card's title takes the match card's type scale",
        )
        assertTrue(
            Regex("\\.proposal-card__meta\\{[^}]*--step-hint").containsMatchIn(css),
            "the client card's sent line takes the search card's hint size",
        )
        assertFalse(css.contains("[data-proposals-list] .assignment+.assignment"), "the cards keep the shared spacing")
        assertTrue(
            Regex("\\.listing-summary \\.listing-facts\\{[^}]*border:0").containsMatchIn(css),
            "the listing card's facts lose the box",
        )
    }

    @Test
    fun stateSectionsGiveTheirActionsTheFullWidthOnAPhone() {
        val css = resource("public/assets/dist/app.min.css")
        assertTrue(css.contains(".alert>div{flex:1;min-width:0}"), "the alert content fills the alert")
        assertTrue(css.contains(".alert .btn{width:100%}"), "the mobile rule makes an alert CTA full width")
        assertFalse(css.contains(".doc-manage .alert>div"), "no doc-manage alert-content one-off")
        assertFalse(css.contains(".assignment__confirm>div"), "no assignment-confirm alert-content one-off")
    }

    @Test
    fun theOfferFormDeltaShipsWithItsTonesAndScopedTitles() {
        val css = resource("public/assets/dist/app.min.css")
        assertTrue(css.contains(".field__reference"), "the ask/delta row ships")
        assertTrue(
            Regex("\\.field__delta--below\\{[^}]*--color-error-fg").containsMatchIn(css),
            "a below-ask delta reads in the error tone",
        )
        assertTrue(
            Regex("\\.field__delta--above\\{[^}]*--color-success-fg").containsMatchIn(css),
            "an above-ask delta reads in the success tone",
        )
        assertTrue(
            Regex("\\[data-page=[\"']?offer-form[\"']?\\][^{]*\\.offer-form__section-title").containsMatchIn(css),
            "the section titles stay scoped to the offer form",
        )
    }

    @Test
    fun jsBundleHasTheSharedScripts() {
        val js = resource("public/assets/dist/app.min.js")
        assertTrue(js.length > 10_000, "js bundle is ${js.length} bytes")
        assertTrue(js.contains("NdDirectUpload"))
        assertTrue(js.contains("data-page"))
        assertTrue(js.indexOf("NdDirectUpload") < js.indexOf("data-page"))
    }

    @Test
    fun jsBundleRegistersTheServiceWorker() {
        assertTrue(resource("public/assets/dist/app.min.js").contains("serviceWorker"))
    }

    private fun resource(path: String): String =
        javaClass.classLoader.getResourceAsStream(path)?.use { it.readBytes().decodeToString() }
            ?: fail("missing classpath resource $path")
}
