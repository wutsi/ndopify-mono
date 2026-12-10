package com.wutsi.ndopify.esignature

import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.readLines
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// A plain HTML comment in a template is copied into every response: it weighs the page and shows how it is built.
// A developer comment is Thymeleaf's parser-level one (an opening `<!--` directly followed by a star and a slash),
// removed at render. The prototype-only forms start the same way and are not flagged.
// (Kotlin block comments nest, so this note stays in line comments: the literals would unbalance a KDoc.)
class TemplateCommentsTest {
    // `<template path>:<line>` to the reason that plain comment must reach the browser. Empty: none does.
    private val allowed = emptyMap<String, String>()

    @Test
    fun noPlainCommentReachesTheBrowser() {
        val root = Path.of("src/main/resources/templates")
        val found =
            Files.walk(root).use { paths ->
                paths.filter { it.toString().endsWith(".html") }.sorted().toList()
            }.flatMap { file ->
                plainCommentLines(file.readLines()).map { "${root.relativize(file)}:$it" }
            }.filterNot { it in allowed }

        assertTrue(
            found.isEmpty(),
            "A plain <!-- --> ships to the browser; write <!--/* ... */--> instead:\n" + found.joinToString("\n"),
        )
    }

    @Test
    fun scannerFlagsAPlainCommentAndSparesThymeleafOnes() {
        val lines =
            listOf(
                "<p>ok</p>",
                "<!-- plain -->", // 2
                "<!--/* parser-level */-->",
                "<!--/*--><p>prototype only</p><!--*/-->",
                "<!--/*/ <p>th</p> /*/-->",
                "<b>x</b> <!--/* a */--> <!-- b -->", // 6
                "<!--", // 7
            )
        assertEquals(listOf(2, 6, 7), plainCommentLines(lines))
    }

    private fun plainCommentLines(lines: List<String>): List<Int> =
        lines.mapIndexedNotNull { index, line -> (index + 1).takeIf { PLAIN_COMMENT.containsMatchIn(line) } }

    private companion object {
        // `<!--` not followed by `/*` (parser-level, or the prototype forms) or by `*/` (the prototype's closing form).
        val PLAIN_COMMENT = Regex("""<!--(?!/\*|\*/)""")
    }
}
