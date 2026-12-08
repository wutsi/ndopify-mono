package com.wutsi.ndopify.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ReadsTest {
    @Test
    fun `search - filters, page and pretty`() {
        val request = assertIs<ReadRequest.Search>(
            ReadParser.parse(
                listOf(
                    "search", "mandates", "--status", "APPROVED", "--id", "1", "--id", "2",
                    "--limit", "5", "--offset", "10", "--pretty",
                ),
            ),
        )
        assertEquals("mandates", request.entity.name)
        assertEquals(linkedMapOf("status" to listOf("APPROVED"), "id" to listOf("1", "2")), request.filters)
        assertEquals(5, request.limit)
        assertEquals(10, request.offset)
        assertTrue(request.pretty)
    }

    @Test
    fun `search - the page defaults and its errors`() {
        val request = assertIs<ReadRequest.Search>(ReadParser.parse(listOf("search", "mandates", "--limit", "20")))
        assertEquals(0, request.offset)
        assertFalse(request.pretty)
        assertEquals(
            "missing --limit: 1..100",
            assertFailsWith<CliException> { ReadParser.parse(listOf("search", "mandates")) }.message,
        )
        listOf("0", "101", "x").forEach { value ->
            assertEquals(
                "invalid --limit: $value",
                assertFailsWith<CliException> {
                    ReadParser.parse(listOf("search", "mandates", "--limit", value))
                }.message,
            )
        }
        assertEquals(
            "invalid --offset: -1",
            assertFailsWith<CliException> {
                ReadParser.parse(listOf("search", "mandates", "--limit", "5", "--offset", "-1"))
            }.message,
        )
    }

    @Test
    fun `search - an unknown filter, a bad repeat and a bad entity`() {
        assertEquals(
            "unknown filter for mandates: --foo",
            assertFailsWith<CliException> {
                ReadParser.parse(listOf("search", "mandates", "--limit", "5", "--foo", "1"))
            }.message,
        )
        assertEquals(
            "duplicate filter: --mandate-type",
            assertFailsWith<CliException> {
                ReadParser.parse(
                    listOf(
                        "search", "mandates", "--limit", "5",
                        "--mandate-type", "SEARCH", "--mandate-type", "LISTING",
                    ),
                )
            }.message,
        )
        assertEquals(
            "users cannot be searched",
            assertFailsWith<CliException> {
                ReadParser.parse(listOf("search", "users", "--limit", "5"))
            }.message,
        )
        assertEquals(
            "unknown entity: foo",
            assertFailsWith<CliException> {
                ReadParser.parse(listOf("search", "foo", "--limit", "5"))
            }.message,
        )
    }

    @Test
    fun `parser - duplicate options, a missing value and an unexpected argument`() {
        fun message(vararg args: String): String =
            assertFailsWith<CliException> { ReadParser.parse(args.toList()) }.message.orEmpty()

        assertEquals("unknown command: foo", message("foo"))
        assertEquals("duplicate option: --limit", message("search", "mandates", "--limit", "5", "--limit", "6"))
        assertEquals(
            "duplicate option: --offset",
            message("search", "mandates", "--limit", "5", "--offset", "1", "--offset", "2"),
        )
        assertEquals(
            "duplicate option: --pretty",
            message("search", "mandates", "--limit", "5", "--pretty", "--pretty"),
        )
        assertEquals("duplicate option: --pretty", message("get", "mandates", "1", "--pretty", "--pretty"))
        assertEquals("unknown option: --foo", message("get", "mandates", "1", "--foo"))
        assertEquals("unexpected argument: extra", message("search", "mandates", "--limit", "5", "extra"))
        assertEquals("unexpected argument: extra", message("get", "mandates", "1", "extra"))
        assertEquals("missing value for --limit", message("search", "mandates", "--limit"))
        assertEquals("unknown entity: ", message("search"))
    }

    @Test
    fun `get - a numeric entity, an opaque contract id and the errors`() {
        assertEquals("42", assertIs<ReadRequest.Get>(ReadParser.parse(listOf("get", "mandates", "42"))).id)
        assertEquals("c-1", assertIs<ReadRequest.Get>(ReadParser.parse(listOf("get", "contracts", "c-1"))).id)
        assertEquals(
            "invalid id: abc",
            assertFailsWith<CliException> { ReadParser.parse(listOf("get", "mandates", "abc")) }.message,
        )
        assertEquals(
            "missing id: the record's id",
            assertFailsWith<CliException> { ReadParser.parse(listOf("get", "mandates")) }.message,
        )
        assertEquals(
            "parties cannot be read by id",
            assertFailsWith<CliException> { ReadParser.parse(listOf("get", "parties", "1")) }.message,
        )
    }

    @Test
    fun `views - the API body verbatim, or the same values indented`() {
        val body = """{"contract":{"id":"c-1","signedAt":1700000000000}}"""
        assertEquals(body, ReadViews.render(body, pretty = false))
        assertEquals(
            "{\n  \"contract\" : {\n    \"id\" : \"c-1\",\n    \"signedAt\" : 1700000000000\n  }\n}",
            ReadViews.render(body, pretty = true),
        )
        assertEquals(
            "the server returned a body that is not JSON",
            assertFailsWith<CliException> { ReadViews.render("not json", pretty = true) }.message,
        )
        assertEquals(
            "the server returned an empty body",
            assertFailsWith<CliException> { ReadViews.render(" ", pretty = false) }.message,
        )
    }
}
