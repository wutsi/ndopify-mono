package com.wutsi.ndopify.sandbox.config

import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.mail.javamail.JavaMailSenderImpl

/**
 * The sandbox's only mail sender, to the local inbox `sandbox.sh` starts. A visitor may type a real address, so [HOST]
 * is a constant on purpose: no property and no environment variable can point the sandbox at a real mail server.
 */
@Configuration
class InboxConfiguration {
    companion object {
        const val HOST = "127.0.0.1"
        private const val FROM = "no-reply@demo.invalid"
        private const val TIMEOUT_MILLIS = "2000"
    }

    @Bean
    fun mailService(@Value("\${ndopify.sandbox.inbox.smtp-port}") smtpPort: Int): MailService {
        val sender = JavaMailSenderImpl().apply {
            host = HOST
            port = smtpPort
            defaultEncoding = Charsets.UTF_8.name()
            // Without it, JavaMail sends the developer's login and host name
            javaMailProperties["mail.smtp.from"] = FROM
            javaMailProperties["mail.smtp.connectiontimeout"] = TIMEOUT_MILLIS
            javaMailProperties["mail.smtp.timeout"] = TIMEOUT_MILLIS
            javaMailProperties["mail.smtp.writetimeout"] = TIMEOUT_MILLIS
        }
        return MailService(sender, FROM)
    }

    @Bean
    fun mailBodyResolver(): MailBodyResolver = MailBodyResolver.create()
}
