package com.wutsi.ndopify.config.platform

import com.icegreen.greenmail.util.GreenMail
import com.icegreen.greenmail.util.ServerSetup
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.Receipient
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The server's own settings reach `ndopify-mail`'s sender; how a message is built is tested in that library. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("qa")
class MailSendingConfigurationTest {
    @Value("\${spring.mail.username}")
    private lateinit var username: String

    @Value("\${spring.mail.password}")
    private lateinit var password: String

    @Value("\${spring.mail.properties.mail.smtp.port}")
    private var smtpPort: Int = 0

    @Autowired
    private lateinit var service: MailService

    private lateinit var smtp: GreenMail

    @BeforeTest
    fun setUp() {
        smtp = GreenMail(ServerSetup(smtpPort, "127.0.0.1", ServerSetup.PROTOCOL_SMTP))
        smtp.setUser(username, password)
        smtp.start()
    }

    @AfterTest
    fun tearDown() {
        smtp.stop()
    }

    @Test
    fun `AC6 - the server sends through its configured port, from its configured address`() {
        service.send(
            Email(
                sender = Receipient(displayName = "Tenant1"),
                recipient = Receipient(email = "ray.sponsible@gmail.com"),
                subject = "Hello",
                body = "Yo man",
            ),
        )

        assertEquals("Tenant1 <no-reply@wutsi.com>", smtp.receivedMessages.single().from.single().toString())
    }
}
