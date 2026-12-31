package com.wutsi.ndopify.npc

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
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
            Regex("\\[data-page=[\"']?offer-form[\"']?\\][^{]*\\.choices__legend").containsMatchIn(css),
            "the offer form's fieldset legends stay scoped to the offer form",
        )
        assertFalse(css.contains(".offer-form__section-title"))
        assertFalse(css.contains(".offer-form__section-value"))
    }

    @Test
    fun `AC1 - a section has no own spacing and its section list owns the gap`() {
        val css = resource("public/assets/dist/app.min.css")
        val section = Regex("(?<![\\w.-])\\.section\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
        assertTrue(
            section.contains("margin:0") && section.contains("padding:0") && section.contains("border:0"),
            "a section has no margin, padding or border of its own: $section",
        )
        val list = Regex("(?<![\\w.-])\\.section-list\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
        assertTrue(
            list.contains("display:flex") && list.contains("flex-direction:column") && list.contains("gap:var(--space-5)"),
            "the section list owns the 3rem gap: $list",
        )
        assertTrue(css.contains(".section>*+*{margin-top:var(--space-3)}"), "the direct-child rhythm stays")
        assertFalse(css.contains(".home-section"), "no .home-section rule remains")
        assertFalse(
            Regex("\\[data-page=[\"']?agent-home[\"']?\\]\\s*\\.home-section").containsMatchIn(css),
            "no agent-home hidden-sibling workaround",
        )
        assertFalse(
            Regex("\\[data-page=[\"']?agent[\"']?\\]\\s*\\.section\\s*\\{").containsMatchIn(css),
            "no per-page section spacing override",
        )
    }

    @Test
    fun `AC3 - the section and sub-block headings share one scale`() {
        val css = resource("public/assets/dist/app.min.css")
        val h2 = Regex("(?<![\\w.-])h2\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
        val h3 = Regex("(?<![\\w.,-])h3(?:,[^{}]*)?\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
        assertTrue(h2.contains("font-size:var(--step-h3)"), "h2 is the section label at --step-h3: $h2")
        assertTrue(h3.contains("font-size:var(--step-h4)"), "h3 is the sub-block title at --step-h4: $h3")
        listOf(
            "\\[data-page=[\"']?agent[\"']?\\]\\s*\\.section\\s*>\\s*h2",
            "\\[data-page=[\"']?agent-home[\"']?\\]\\s*\\.home-section\\s*>\\s*h2",
            "\\.performance-card\\s*>\\s*h2",
            "\\.listing-publication__title",
            "\\.listing-verification\\s*>\\s*section\\s*>\\s*h2",
            "\\.listing-sheet__block\\s*>\\s*h3",
            "\\.offer-sheet h2",
            "\\.offer-sheet h3",
            "\\.visit-panel__title",
            "\\.visit-form__title",
            "\\.visit-group__title",
            "\\.home-offers__title",
            "\\.matches__group-title\\s*\\{",
            "\\.offer-form__section-title",
            "\\.doc-manage__title",
        ).forEach { selector ->
            assertFalse(Regex(selector).containsMatchIn(css), "no heading override $selector")
        }
    }

    @Test
    fun `AC5 - one empty state box replaces assignments__empty`() {
        val css = resource("public/assets/dist/app.min.css")
        val empty = Regex("(?<![\\w.-])\\.section-empty\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
        assertTrue(
            empty.contains("padding:var(--space-4)") &&
                empty.contains("background:var(--color-surface-alt)") &&
                empty.contains("text-align:center"),
            "the empty box is the shared light box: $empty",
        )
        assertTrue(css.contains(".section-empty>*+*{margin-top:var(--space-2)}"), "its paragraphs keep a small rhythm")
        assertFalse(css.contains(".assignments__empty"), "no .assignments__empty rule remains")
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
    fun `AC7 - the mandate toolbar keeps its two controls inline and vertically aligned`() {
        val css = resource("public/assets/dist/app.min.css")
        val toolbar = Regex("(?<![\\w.-])\\.page-toolbar\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
        assertTrue(toolbar.contains("flex-wrap:nowrap"), "the toolbar never wraps its two controls")
        assertTrue(toolbar.contains("align-items:center"), "the controls share one vertical centre")
        assertTrue(
            toolbar.contains("justify-content:space-between") &&
                toolbar.contains("gap:var(--space-2) var(--space-3)") &&
                toolbar.contains("margin-bottom:var(--space-3)"),
            "the back link's bottom margin moves to the toolbar",
        )
        assertTrue(Regex("\\.page-toolbar \\.back-link\\{margin-bottom:0\\}").containsMatchIn(css))
        assertTrue(
            Regex("\\.page-toolbar \\.back-link a,\\.page-toolbar \\.btn\\{white-space:nowrap\\}").containsMatchIn(css),
            "the back link and the button never wrap",
        )
        assertFalse(css.contains(".page-toolbar .back-link, .btn"), "no unscoped rule")
        assertTrue(
            Regex("(?<![\\w.-])\\.back-link\\{margin-bottom:var\\(--space-3\\)\\}").containsMatchIn(css),
            "other pages keep the back link's own margin",
        )
    }

    @Test
    fun `AC7 - Partner Central no longer carries the confirmation page styles`() {
        val css = resource("public/assets/dist/app.min.css")
        assertFalse(css.contains("confirm-mandate"), "the page-scoped confirmation styles are removed")
        assertTrue(css.contains("--column: 34rem"), "the shared column token is unchanged")
    }

    @Test
    fun `AC2 - the WhatsApp action is ported from the approved prototype`() {
        val css = resource("public/assets/dist/app.min.css")
        val rules = Regex("\\.agent-hero__contact\\{([^}]*)\\}").findAll(css).map { it.groupValues[1] }.toList()
        assertTrue(
            rules.any {
                it.contains("grid-column:2") && it.contains("grid-row:5") &&
                    it.contains("width:100%") && it.contains("white-space:nowrap")
            },
            "the WhatsApp action is the identity column's row 5, full width on phones",
        )
        assertTrue(
            rules.any { it.contains("justify-self:start") && it.contains("width:auto") },
            "from 640px the action is left-aligned at its natural width",
        )
    }

    @Test
    fun `AC2 - the contract preview duration clause and auto-renewal follow the form in CSS`() {
        val css = resource("public/assets/dist/app.min.css")
        assertTrue(css.contains(".preview-clause__months{display:inline-grid"), "the month values stack in one cell")
        assertTrue(
            css.contains("body:has(#autoRenewal:checked) [data-preview-clause] [data-renewal=on]{visibility:visible}"),
            "ticking auto-renewal reveals the renewal sentence without script",
        )
        assertTrue(
            css.contains("body:has(#contractDuration option[value=\"12\"]:checked) [data-preview-clause] [data-duration=\"12\"]"),
            "the selected duration shows its month value",
        )
    }

    @Test
    fun `AC4 - the listings list keeps the section heading gap`() {
        val css = resource("public/assets/dist/app.min.css")
        val listings = Regex("(?<![\\w.-])\\.agent-listings\\{([^}]*)\\}").find(css)?.groupValues?.get(1)
        assertTrue(
            listings != null && listings.contains("margin:var(--space-3) 0 0"),
            "the Annonces heading keeps the --space-3 gap before the first listing card",
        )
    }

    @Test
    fun `AC9 - the Lease agreement CSS ships its phone layout and fieldset rhythm`() {
        val css = resource("public/assets/dist/app.min.css")
        assertTrue(
            Regex(
                "@media\\(max-width:639\\.98px\\)\\{\\.lease-head__actions\\{flex-basis:100%\\}\\}",
            ).containsMatchIn(css),
            "the mandate section's actions take their own full-width row under 640px",
        )
        val actions = Regex("(?<![\\w.-])\\.lease-actions\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
        assertTrue(
            actions.contains("display:flex") && actions.contains("flex-direction:column-reverse"),
            "the form actions stack with the primary on top on a phone: $actions",
        )
        assertTrue(
            Regex(
                "@media\\(min-width:640px\\)\\{\\.lease-actions\\{([^}]*)\\}[^@]*\\}",
            ).find(css)?.groupValues?.get(1)?.contains("flex-direction:row") == true,
            "from 640px the form actions sit in a row",
        )
        assertTrue(
            Regex(
                "@media\\(max-width:639\\.98px\\)\\{\\.lease-actions \\.btn\\{width:100%\\}\\}",
            ).containsMatchIn(css),
            "below 640px both form buttons are full width",
        )
        assertTrue(
            Regex("\\.lease-fieldset__legend\\{[^}]*font-family:var\\(--font-heading\\)").containsMatchIn(css),
            "the fieldset legends use the heading font",
        )
        assertTrue(
            css.contains("[data-lease-form] .section>*+*{margin-top:var(--space-4)}"),
            "the Lease agreement form keeps its section rhythm",
        )
        assertTrue(
            Regex("(?<![\\w.-])\\.lease-send-form\\{display:contents\\}").containsMatchIn(css),
            "the send and resend POST forms keep their buttons in the panel actions row",
        )
        assertEquals(
            1,
            Regex("\\.field__hint\\{font-size:var\\(--step-hint\\);line-height:1\\.5\\}").findAll(css).count(),
            "the base .field__hint rule is not duplicated",
        )
    }

    @Test
    fun `AC4 - the mandate tracker's current step has a green border and a half-filled mark`() {
        val css = resource("public/assets/dist/app.min.css")
        val current = Regex("\\.mandate-steps li\\[data-state=current\\] \\.tracker__mark\\{([^}]*)\\}")
            .find(css)?.groupValues?.get(1).orEmpty()
        assertTrue(current.contains("border-color:var(--color-success-fg)"), "the current step's border turns green: $current")
        assertTrue(
            current.contains("background:linear-gradient(90deg,var(--color-success-fg) 50%,var(--color-bg) 50%)"),
            "the current step's mark is half filled in green: $current",
        )
        assertTrue(
            Regex("\\.tracker \\[data-state=current\\] \\.tracker__mark\\{border-color:var\\(--color-accent\\)\\}").containsMatchIn(css),
            "the shared tracker's current mark stays blue",
        )
    }

    @Test
    fun `AC5 - a skipped step feeds the mandate tracker's green connector`() {
        val css = resource("public/assets/dist/app.min.css")
        assertTrue(
            Regex("\\.tracker \\[data-state=skipped\\] \\.tracker__mark\\{border-color:var\\(--color-success-fg\\);background:var\\(--color-success-fg\\)\\}")
                .containsMatchIn(css),
            "the skipped mark is filled green like done",
        )
        assertTrue(
            Regex("\\.mandate-steps li\\[data-state=skipped\\]:has\\(\\+li:not\\(\\[data-state=todo\\]\\)\\):after\\{background:var\\(--color-success-fg\\)\\}")
                .containsMatchIn(css),
            "a skipped step turns the phone connector green like a done step",
        )
    }

    private fun resource(path: String): String =
        javaClass.classLoader.getResourceAsStream(path)?.use { it.readBytes().decodeToString() }
            ?: fail("missing classpath resource $path")
}
