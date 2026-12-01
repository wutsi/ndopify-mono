package com.wutsi.ndopify.npc.ui.mandate

import java.text.Collator
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NationalitiesTest {
    private val collator = Collator.getInstance(Locale.FRENCH)

    @Test
    fun `options lists the tenant country first`() {
        assertEquals(Nationalities.Option("CM", "Cameroun"), Nationalities.options("CM").first())
    }

    @Test
    fun `options ignores the case of the tenant country`() {
        assertEquals("CM", Nationalities.options("cm").first().code)
    }

    @Test
    fun `options sorts the others in French order`() {
        val names = Nationalities.options("CM").drop(1).map { it.name }

        assertEquals(names.sortedWith(collator), names)
        assertTrue(names.indexOf("Afrique du Sud") < names.indexOf("Algérie"))
        assertTrue(names.indexOf("Égypte") < names.indexOf("Espagne"))
        assertTrue(names.indexOf("Égypte") < names.indexOf("Zimbabwe"))
    }

    @Test
    fun `options lists every ISO country once`() {
        val codes = Nationalities.options("CM").map { it.code }

        assertEquals(Locale.getISOCountries().toSet(), codes.toSet())
        assertEquals(Locale.getISOCountries().size, codes.size)
    }

    @Test
    fun `options without a tenant country`() {
        val options = Nationalities.options("")

        assertEquals(Locale.getISOCountries().size, options.size)
        assertEquals(options.map { it.name }.sortedWith(collator), options.map { it.name })
        assertEquals(options, Nationalities.options(null))
        assertEquals(options, Nationalities.options("XX"))
    }

    @Test
    fun name() {
        assertEquals("France", Nationalities.name("FR"))
        assertEquals("France", Nationalities.name("fr"))
        assertEquals("Cameroun", Nationalities.name(" CM "))
        assertNull(Nationalities.name("XX"))
        assertNull(Nationalities.name(""))
        assertNull(Nationalities.name(null))
    }

    @Test
    fun normalize() {
        assertEquals("FR", Nationalities.normalize(" fr"))
        assertNull(Nationalities.normalize(" "))
        assertNull(Nationalities.normalize(null))
    }

    @Test
    fun error() {
        assertNull(Nationalities.error("CM"))
        assertNull(Nationalities.error("fr"))
        listOf(null, "", "XX", "FRA").forEach {
            assertEquals("Indiquez votre nationalité.", Nationalities.error(it), "for $it")
        }
    }
}
