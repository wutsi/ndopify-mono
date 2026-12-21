package com.wutsi.ndopify.npc

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Every editable money input carries the shared `data-kind="amount"` marker (#845): the page scripts' shared
 * formatter binds only marked inputs, so an unmarked money field would ship unformatted. A money input is an input
 * inside `.input-unit` whose suffix is not a surface (`m²`) or a percentage (`%`, or `input-unit--percent`).
 */
class MoneyFieldsTest {
    private val templates = Path.of("src/main/resources/templates")

    @Test
    fun `AC3 - every editable money input carries the amount marker`() {
        val missing =
            Files.walk(templates).use { paths ->
                paths.filter { it.toString().endsWith(".html") }.sorted().toList()
            }.flatMap { file ->
                unmarkedMoneyFields(Jsoup.parse(file.toFile(), "UTF-8"))
                    .map { "${templates.relativize(file)}:$it" }
            }

        assertTrue(
            missing.isEmpty(),
            "An editable money input is missing data-kind=\"amount\":\n" + missing.joinToString("\n"),
        )
    }

    @Test
    fun `AC3 - the marker check flags an unmarked money field and spares a surface and a percentage`() {
        val html =
            """
            <div class="input-unit"><input id="price" inputmode="numeric"><span class="input-unit__suffix">FCFA</span></div>
            <div class="input-unit"><input id="rent" inputmode="numeric" data-kind="amount"><span class="input-unit__suffix">FCFA / mois</span></div>
            <div class="input-unit"><input id="area" inputmode="numeric"><span class="input-unit__suffix">m²</span></div>
            <div class="input-unit input-unit--percent"><input id="rate" inputmode="numeric"><span class="input-unit__suffix">%</span></div>
            """.trimIndent()

        assertEquals(listOf("price"), unmarkedMoneyFields(html))
    }

    private fun unmarkedMoneyFields(html: String): List<String> =
        unmarkedMoneyFields(Jsoup.parseBodyFragment(html))

    private fun unmarkedMoneyFields(page: Document): List<String> =
        page.select("div.input-unit")
            .filter { !it.hasClass("input-unit--percent") }
            .mapNotNull { unit ->
                val input = unit.selectFirst("input") ?: return@mapNotNull null
                val suffix = unit.selectFirst(".input-unit__suffix")?.text()?.trim().orEmpty()
                val money = !suffix.contains("m²") && !suffix.contains("%")
                input.id().ifEmpty { input.attr("name") }.takeIf { money && input.attr("data-kind") != "amount" }
            }
}
