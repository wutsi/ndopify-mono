package com.wutsi.ndopify.platform.mail

import com.github.mustachejava.DefaultMustacheFactory
import com.github.mustachejava.MustacheFactory
import com.github.mustachejava.resolver.ClasspathResolver
import com.wutsi.ndopify.platform.mail.filter.HtmlEscapeFilter
import dev.jcputney.mjml.ClasspathIncludeResolver
import dev.jcputney.mjml.MjmlConfiguration
import dev.jcputney.mjml.MjmlRenderer
import java.io.FileNotFoundException
import java.io.StringReader
import java.io.StringWriter

class MailBodyResolver(
    private val renderer: MjmlRenderer,
    private val mustache: MustacheFactory,
    private val filters: List<MailFilter>,
) {
    companion object {
        /** The renderer every sender uses, so that an e-mail is the same whichever application sends it. */
        fun create(): MailBodyResolver {
            val config = MjmlConfiguration.builder()
                .direction("ltr")
                .includeResolver(ClasspathIncludeResolver())
                .sanitizeOutput(true)
                .build()
            return MailBodyResolver(
                renderer = MjmlRenderer.create(config),
                // ClasspathResolver: the templates share partials (the agent's signature footer)
                mustache = DefaultMustacheFactory(ClasspathResolver()),
                filters = listOf(HtmlEscapeFilter()),
            )
        }
    }

    fun resolve(path: String, context: Map<String, Any?>): String {
        val mjml = read(path)
        val css = read("/mail/mail.css")
        val xmjml = apply(mjml, context + mapOf("__css__" to css))
            .replace("&#10;", "\n")
        val html = renderer.renderTemplate(xmjml).html()

        return filter(html)
    }

    private fun read(path: String): String =
        this::class.java.getResourceAsStream(path)?.use { it.reader().readText() }
            ?: throw FileNotFoundException(path)

    private fun apply(text: String, data: Map<String, Any?>): String {
        val reader = StringReader(text)
        val writer = StringWriter()
        mustache.compile(reader, "text")
            .execute(writer, data)
        return writer.toString()
    }

    private fun filter(html: String): String {
        var result = html
        filters.forEach { filter ->
            result = filter.filter(result)
        }
        return result
    }
}
