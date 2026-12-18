package com.wutsi.ndopify.esignature.ui

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

/** Checks the served `esignature.css`, which is not bundled (the build copies it to `public/assets/css/`). */
class SectionStylesTest {
    private fun css(): String =
        javaClass.classLoader.getResourceAsStream("public/assets/css/esignature.css")?.use { it.readBytes().decodeToString() }
            ?: fail("missing classpath resource public/assets/css/esignature.css")

    private fun block(css: String, selector: String): String =
        Regex("${Regex.escape(selector)}\\s*\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()

    @Test
    fun `AC1 - a section has no own spacing and its section list owns the gap`() {
        val css = css()
        val section = block(css, ".section")
        assertTrue(section.contains("margin: 0") && section.contains("padding: 0") && section.contains("border: 0"), section)
        val list = block(css, ".section-list")
        assertTrue(list.contains("display: flex") && list.contains("flex-direction: column") && list.contains("gap: var(--space-5)"), list)
        assertTrue(block(css, ".section > * + *").contains("margin-top: var(--space-3)"))
    }

    @Test
    fun `AC3 - the section and sub-block headings share one scale`() {
        val css = css()
        assertTrue(block(css, "h2").contains("font-size: var(--step-h3)"))
        assertTrue(block(css, "h3").contains("font-size: var(--step-h4)"))
        listOf(".confirmation h2", ".offer-sheet h2", ".offer-sheet h3", ".sign-block__title").forEach {
            assertFalse(css.contains(it), "no override $it")
        }
        assertTrue(block(css, ".contract h3").contains("font-size: var(--step-h3)"), "contract legal HTML keeps its scale")
        assertTrue(css.contains("h2.alert__title"), "alert titles keep their body-size rule")
    }

    @Test
    fun `AC5 - the empty state box is the shared section-empty`() {
        val css = css()
        val empty = block(css, ".section-empty")
        assertTrue(
            empty.contains("padding: var(--space-4)") &&
                empty.contains("background: var(--color-surface-alt)") &&
                empty.contains("text-align: center"),
            empty,
        )
        assertTrue(block(css, ".section-empty > * + *").contains("margin-top: var(--space-2)"))
    }
}
