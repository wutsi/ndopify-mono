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
        val link = Regex("\\.activity-stats--link\\{([^}]*)\\}").find(css)?.groupValues?.get(1)
        assertTrue(
            link != null && link.contains("align-items:center") && link.contains("white-space:nowrap"),
            "the card's linked activity line centres its icon on one line of text",
        )
        assertTrue(
            Regex("\\.activity-stats--link>a\\{[^}]*text-overflow:ellipsis").containsMatchIn(css),
            "the linked activity line cuts its text with an ellipsis",
        )
        assertTrue(
            Regex("\\.mandate-card__activity-stats\\{[^}]*z-index:1").containsMatchIn(css),
            "the card's activity line stacks above the card's stretched link",
        )
    }

    @Test
    fun theMandatePageBandCardsAndFactsShipScoped() {
        val css = resource("public/assets/dist/app.min.css")
        val band = Regex("(?<![\\w\\]-])\\.activity-stats\\{([^}]*)\\}").find(css)?.groupValues?.get(1)
        assertTrue(
            band != null && band.contains("max-width:none") && band.contains("background:var(--color-surface-alt)"),
            "the activity line is a band the full width of its container, on every page",
        )
        assertFalse(Regex("\\[data-page=mandate\\] \\.activity-stats").containsMatchIn(css), "no per-page band override")
        assertFalse(css.contains(".search-stats"), "no .search-stats rule remains")
        assertFalse(css.contains(".listing-stats"), "no .listing-stats rule remains")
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
            Regex("\\.listing-card \\.listing-facts\\{[^}]*border:0").containsMatchIn(css),
            "the listing card's facts lose the box",
        )
    }

    @Test
    fun `AC7 - the listing card is ported from the approved prototype`() {
        val css = resource("public/assets/dist/app.min.css")
        val card = Regex("(?<![\\w.-])\\.listing-card\\{([^}]*)\\}").find(css)?.groupValues?.get(1)
        assertTrue(
            card != null &&
                card.contains("position:relative") &&
                card.contains("display:grid") &&
                card.contains("padding:0") &&
                card.contains("overflow:hidden"),
            "the listing card is a bordered grid with no inset of its own",
        )
        assertTrue(
            css.contains(".listing-card__link:after{content:\"\";position:absolute;inset:0}"),
            "the title link covers the whole card",
        )
        assertTrue(
            css.contains(".listing-card:has(.listing-card__link:focus-visible){outline:2px solid"),
            "keyboard focus draws the ring on the card",
        )
        val hover = Regex("\\.listing-card:hover\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
        assertTrue(hover.contains("border-color:var(--color-fg)"), "hovering the card turns its keyline ink")
        assertFalse(
            hover.contains("background") || hover.contains("transform") || hover.contains("box-shadow"),
            "no fill change and no lift on hover",
        )
        assertTrue(
            Regex("\\.listing-card:hover \\.listing-card__link\\{[^}]*text-decoration:underline").containsMatchIn(css),
            "hovering the card underlines its title",
        )
        val media = Regex("(?<![\\w.-])\\.listing-card__media\\{([^}]*)\\}").find(css)?.groupValues?.get(1)
        assertTrue(media != null && media.contains("aspect-ratio:3 / 2"), "the media is 3/2")
        val img = Regex("\\.listing-card__media img\\{([^}]*)\\}").find(css)?.groupValues?.get(1)
        assertTrue(img != null && img.contains("object-fit:cover"), "the photo is cropped to its frame")
        val price = Regex("(?<![\\w.-])\\.listing-card__price\\{([^}]*)\\}").find(css)?.groupValues?.get(1)
        assertTrue(price != null && price.contains("white-space:nowrap"), "the price never wraps")
        val desktop = Regex(
            "@media\\(min-width:640px\\)\\{\\.listing-card\\{([^}]*)\\}[^@]*\\.listing-card__media\\{([^}]*)\\}",
        ).find(css)
        assertTrue(
            desktop != null &&
                desktop.groupValues[1].contains("grid-template-columns:14rem minmax(0,1fr)") &&
                desktop.groupValues[2].contains("min-height:calc(14rem * 2 / 3)"),
            "from 640px the photo fills a 14rem column edge to edge",
        )
        assertFalse(css.contains(".listing-summary"), "no .listing-summary rule remains")
        assertFalse(css.contains(".agent-listing{"), "no .agent-listing rule remains")
        assertFalse(css.contains(".visit-listing"), "no .visit-listing rule remains")
    }

    @Test
    fun `AC13 - below 640px the listing card is stacked with the photo on top`() {
        val css = resource("public/assets/dist/app.min.css")
        val card = Regex("(?<![\\w.-])\\.listing-card\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
        assertTrue(
            card.contains("grid-template-columns:minmax(0,1fr)") &&
                card.contains("grid-template-areas:\"media\" \"body\" \"aside\""),
            "a phone stacks the media above the body and aside",
        )
        val media = Regex("(?<![\\w.-])\\.listing-card__media\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
        assertTrue(media.contains("grid-area:media") && media.contains("aspect-ratio:3 / 2"), "the media is full width, 3/2")
    }

    @Test
    fun `AC14 - from 640px the photo fills a 14rem column edge to edge`() {
        val css = resource("public/assets/dist/app.min.css")
        val desktop = Regex(
            "@media\\(min-width:640px\\)\\{\\.listing-card\\{([^}]*)\\}[^@]*\\.listing-card__media\\{([^}]*)\\}",
        ).find(css)
        assertTrue(
            desktop != null &&
                desktop.groupValues[1].contains("grid-template-columns:14rem minmax(0,1fr)") &&
                desktop.groupValues[2].contains("align-self:stretch") &&
                desktop.groupValues[2].contains("min-height:calc(14rem * 2 / 3)"),
            "from 640px the photo fills its 14rem column top to bottom",
        )
    }

    @Test
    fun `AC15 - the price, Meuble and badge row wraps as one row`() {
        val css = resource("public/assets/dist/app.min.css")
        val aside = Regex("(?<![\\w.-])\\.listing-card__aside\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
        assertTrue(
            aside.contains("display:flex") && aside.contains("flex-wrap:wrap"),
            "the price, Meuble and badge share one wrapping row",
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
    fun `AC1 - the home offer card is covered by its title link`() {
        val css = resource("public/assets/dist/app.min.css")
        assertTrue(
            Regex("\\.mandate-card__link::?after\\{[^}]*inset:0").containsMatchIn(css),
            "the title link covers the card",
        )
    }

    @Test
    fun `AC2 - hovering a home offer card turns its keyline ink and underlines its title`() {
        val css = resource("public/assets/dist/app.min.css")
        val hover = Regex("\\.mandate-card:hover\\{([^}]*)\\}").find(css)?.groupValues?.get(1) ?: ""
        assertTrue(hover.contains("border-color:var(--color-fg)"), "the keyline turns ink")
        assertFalse(
            hover.contains("background") || hover.contains("transform") || hover.contains("box-shadow"),
            "no fill change and no lift",
        )
        assertTrue(
            Regex("\\.mandate-card:hover \\.mandate-card__link\\{[^}]*text-decoration:underline").containsMatchIn(css),
            "the title underlines on card hover",
        )
    }

    @Test
    fun `AC3 - keyboard focus draws the focus ring on the home offer card`() {
        val css = resource("public/assets/dist/app.min.css")
        assertTrue(css.contains(".mandate-card:has(.mandate-card__link:focus-visible)"), "the focus ring is on the card")
    }

    @Test
    fun `AC5 - the home offer card keeps its space-3 inset under the interactive card`() {
        val css = resource("public/assets/dist/app.min.css")
        assertTrue(
            Regex("\\[data-page=\"?agent-home\"?\\] \\.home-offers \\.offer-row\\{padding:var\\(--space-3\\)\\}")
                .containsMatchIn(css),
            "the home offer card keeps its space-3 inset over .mandate-card's",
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

    @Test
    fun `AC3 - the confirm-mandate heading treatment is page-scoped and keeps the shared tokens`() {
        val css = resource("public/assets/dist/app.min.css")
        assertTrue(
            Regex("body\\[data-page=[\"']?confirm-mandate[\"']?\\] \\.column\\{max-width:42rem\\}").containsMatchIn(css),
            "the confirmation page widens its column to 42rem so the H1 stays on one line",
        )
        assertTrue(
            Regex(
                "body\\[data-page=[\"']?confirm-mandate[\"']?\\] \\.page-intro h1\\{[^}]*font-size:max\\(var\\(--step-h1\\),var\\(--step-h3\\)\\)",
            ).containsMatchIn(css),
            "the confirmation H1 keeps at least the h3 step",
        )
        assertTrue(
            Regex(
                "body\\[data-page=[\"']?confirm-mandate[\"']?\\] \\[data-confirm-state\\]>h2\\{[^}]*font-size:clamp\\(var\\(--step-h4\\),0?\\.95rem \\+ 1vw,var\\(--step-h3\\)\\)",
            ).containsMatchIn(css),
            "the state H2 takes the fluid h3-h4 scale",
        )
        assertTrue(css.contains("--column: 34rem"), "the shared column token is unchanged")
        assertTrue(css.contains("--step-h1: clamp(1.25rem, 7.5vw - .25rem, 2.5rem)"), "the shared H1 token is unchanged")
        assertTrue(css.contains("--step-h2: clamp(var(--h3-size), 1.2rem + 1.5vw, var(--h2-size))"), "the shared H2 token is unchanged")
        assertFalse(css.contains("}.column{max-width:42rem}") || css.startsWith(".column{max-width:42rem}"), "no unscoped column override")
    }

    private fun resource(path: String): String =
        javaClass.classLoader.getResourceAsStream(path)?.use { it.readBytes().decodeToString() }
            ?: fail("missing classpath resource $path")
}
