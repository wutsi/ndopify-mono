package com.wutsi.ndopify.mandate.server

import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import javax.sql.DataSource
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * The mandate-only e-mail verification policy and its `ClientIp` plumbing are gone (#717); the platform verification
 * port and `T_EMAIL_ADDRESS` stay for a future use.
 */
@SpringBootTest
@ActiveProfiles("qa")
class MandateEmailVerificationRemovalTest {
    @Autowired
    private lateinit var dataSource: DataSource

    @Test
    fun `AC4 - the mandate-only e-mail verification classes and ClientIp are gone`() {
        listOf(
            "com.wutsi.ndopify.email.server.service.EmailVerificationService",
            "com.wutsi.ndopify.email.server.dao.EmailAddressRepository",
            "com.wutsi.ndopify.email.server.domain.EmailAddressEntity",
            "com.wutsi.ndopify.platform.util.http.ClientIp",
        ).forEach { name ->
            assertFailsWith<ClassNotFoundException>("$name should be deleted") {
                Class.forName(name)
            }
        }
    }

    @Test
    fun `AC4 - the platform verification port and its table stay`() {
        listOf(
            "com.wutsi.ndopify.platform.mail.verification.EmailVerifier",
            "com.wutsi.ndopify.platform.mail.verification.EmailVerifierNone",
            "com.wutsi.ndopify.platform.mail.verification.EmailVerifierSES",
            "com.wutsi.ndopify.platform.mail.verification.SesEmailVerifierHealthIndicator",
            "com.wutsi.ndopify.platform.mail.verification.EmailAddress",
            "com.wutsi.ndopify.platform.mail.verification.EmailSyntax",
            "com.wutsi.ndopify.platform.mail.verification.EmailVerificationThrottle",
            "com.wutsi.ndopify.platform.mail.verification.Verdict",
            "com.wutsi.ndopify.platform.mail.verification.VerificationReason",
            "com.wutsi.ndopify.platform.mail.verification.EmailVerification",
        ).forEach { name ->
            Class.forName(name)
        }

        dataSource.connection.use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery("SELECT COUNT(*) FROM T_EMAIL_ADDRESS").use { result ->
                    assertTrue(result.next())
                }
            }
        }
    }
}
