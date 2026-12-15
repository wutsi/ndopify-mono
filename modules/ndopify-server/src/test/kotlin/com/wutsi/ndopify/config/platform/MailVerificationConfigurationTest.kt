package com.wutsi.ndopify.config.platform

import com.wutsi.ndopify.platform.mail.verification.EmailVerifier
import com.wutsi.ndopify.platform.mail.verification.EmailVerifierNone
import com.wutsi.ndopify.platform.mail.verification.EmailVerifierSES
import com.wutsi.ndopify.platform.mail.verification.SesEmailVerifierHealthIndicator
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.env.YamlPropertySourceLoader
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.ApplicationContext
import org.springframework.core.io.ClassPathResource
import org.springframework.test.context.ActiveProfiles
import software.amazon.awssdk.services.sesv2.SesV2Client
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Every profile runs `ndopify.mail.verification.provider: none` since #717: the default boot creates no SES client,
 * verifier or health bean, and the shipped TEST and PROD profiles carry no override.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("qa")
class MailVerificationConfigurationTest {
    @Autowired
    private lateinit var context: ApplicationContext

    @Value("\${ndopify.mail.verification.provider}")
    private lateinit var provider: String

    @Test
    fun `AC1 - the default boot creates no SES client, verifier or health bean`() {
        assertEquals("none", provider)
        assertTrue(context.getBeanNamesForType(SesV2Client::class.java).isEmpty())
        assertTrue(context.getBeanNamesForType(EmailVerifierSES::class.java).isEmpty())
        assertTrue(context.getBeanNamesForType(SesEmailVerifierHealthIndicator::class.java).isEmpty())
        assertTrue(context.getBean(EmailVerifier::class.java) is EmailVerifierNone)
    }

    @Test
    fun `AC1 - the shipped TEST and PROD profiles override no SES provider`() {
        val loader = YamlPropertySourceLoader()
        listOf("application-test.yml", "application-prod.yml").forEach { name ->
            val profile = loader.load(name, ClassPathResource(name)).single()
            assertNull(profile.getProperty("ndopify.mail.verification.provider"), "$name overrides the provider")
        }
        val base = loader.load("application.yml", ClassPathResource("application.yml")).single()
        assertEquals("none", base.getProperty("ndopify.mail.verification.provider"))
    }
}
