package com.wutsi.ndopify

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse

/**
 * Pins the glossary's **Assignment**: no identifier of `ndopify-server` calls a mandate's dispatch an "offer" any more.
 * Sources are not deployed, so nothing on TEST can check the names.
 */
class AssignmentIdentifierTest {
    @Test
    fun `AC2 - the six old assignment identifiers are gone from the server code`() {
        val oldNames = listOf(
            "OfferSource",
            "AssignmentOfferNotifier",
            "MandateOfferBotlet",
            "MandateOfferMailet",
            "TelegramOfferCallback",
            "sendOfferNotification",
            "offerNotifier",
        )
        val self = "AssignmentIdentifierTest.kt"
        val extensions = setOf("kt", "yml", "yaml", "sql", "mjml", "html", "properties", "txt", "xml")
        File("../..", "modules/ndopify-server/src").walkTopDown()
            .filter { it.isFile && it.name != self && it.extension.lowercase() in extensions }
            .forEach { file ->
                val text = file.readText()
                oldNames.forEach { name ->
                    assertFalse(text.contains(name), "${file.path} still names: $name")
                }
            }
    }
}
