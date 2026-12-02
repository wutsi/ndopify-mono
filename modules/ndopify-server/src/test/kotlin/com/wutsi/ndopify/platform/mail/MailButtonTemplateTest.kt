package com.wutsi.ndopify.platform.mail

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Every mail template takes its styles and button classes from the one shared head fragment, so a button's colours
 * cannot depend on a per-template copy.
 */
class MailButtonTemplateTest {
    // target/classes/mail: the mail.css anchor keeps the scan on the main resources, never the test ones
    private val mailDir: Path = Path.of(requireNotNull(javaClass.getResource("/mail/mail.css")).toURI()).parent

    private fun mjml(): List<Path> =
        Files.walk(mailDir).use { paths ->
            paths.filter { it.toString().endsWith(".mjml") }.sorted().toList()
        }

    private fun templates(): List<Path> = mjml().filterNot { it.startsWith(mailDir.resolve("fragments")) }

    @Test
    fun `every template includes the shared head`() {
        templates().forEach { file ->
            assertTrue(
                Files.readString(file).contains("{{> mail/fragments/styles.mjml}}"),
                "$file: the shared head fragment is missing",
            )
        }
    }
}
