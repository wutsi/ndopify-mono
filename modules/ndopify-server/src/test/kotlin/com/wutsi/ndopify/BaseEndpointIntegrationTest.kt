package com.wutsi.ndopify

import com.icegreen.greenmail.util.GreenMail
import com.icegreen.greenmail.util.ServerSetup
import com.wutsi.ndopify.common.dto.HttpHeader
import jakarta.mail.Multipart
import jakarta.mail.internet.MimeMessage
import jakarta.persistence.EntityManagerFactory
import org.apache.commons.io.IOUtils
import org.hibernate.SessionFactory
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.resttestclient.TestRestTemplate
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpRequest
import org.springframework.http.client.ClientHttpRequestExecution
import org.springframework.http.client.ClientHttpRequestInterceptor
import org.springframework.http.client.ClientHttpResponse
import org.springframework.test.annotation.DirtiesContext
import org.springframework.test.context.ActiveProfiles
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.test.AfterTest
import kotlin.test.assertEquals

@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
@ActiveProfiles("qa")
@Import(AsyncTaskTrackerConfiguration::class)
abstract class BaseEndpointIntegrationTest : ClientHttpRequestInterceptor {
    companion object {
        const val DEVICE_ID = "device-test"
        const val ASYNC_TIMEOUT_MS = 5000L
    }

    @Value("\${spring.mail.username}")
    private lateinit var username: String

    @Value("\${spring.mail.password}")
    private lateinit var password: String

    @Value("\${spring.mail.properties.mail.smtp.port}")
    private var smtpPort: Int = 0

    protected lateinit var smtp: GreenMail

    @Autowired
    protected lateinit var rest: TestRestTemplate

    @Autowired
    private lateinit var asyncTasks: AsyncTaskTracker

    @Autowired
    private lateinit var entityManagerFactory: EntityManagerFactory

    private val folder = File(File(System.getProperty("user.home")), "__ndopify")

    override fun intercept(
        request: HttpRequest,
        body: ByteArray,
        execution: ClientHttpRequestExecution
    ): ClientHttpResponse {
        request.headers.remove(HttpHeader.DEVICE_ID)
        request.headers.add(HttpHeader.DEVICE_ID, DEVICE_ID)
        return execution.execute(request, body)
    }

    @BeforeEach
    fun setUp() {
        rest.restTemplate.interceptors.add(this)

        smtp = GreenMail(ServerSetup(smtpPort, "127.0.0.1", ServerSetup.PROTOCOL_SMTP))
        smtp.setUser(username, password)
        try {
            smtp.start()
        } catch (e: IllegalStateException) {
            throw IllegalStateException("Could not bind GreenMail SMTP on 127.0.0.1:$smtpPort", e)
        }
    }

    @AfterTest
    fun tearDown() {
        awaitAsyncTasks()
        if (smtp.isRunning) {
            smtp.stop()
        }
    }

    /**
     * E-mails are sent by @Async listeners: wait for the ones still running, or they'd be delivered to the next
     * test's SMTP server.
     */
    protected fun awaitAsyncTasks() {
        val deadline = System.currentTimeMillis() + ASYNC_TIMEOUT_MS
        while (asyncTasks.count() > 0 && System.currentTimeMillis() < deadline) {
            Thread.sleep(10)
        }
    }

    /**
     * The readable HTML body of a received e-mail: its inline part when the message is multipart (such as a visit
     * e-mail's HTML body beside its calendar part), the content itself otherwise.
     */
    protected fun mailBodyOf(message: MimeMessage): String {
        val content = message.content
        if (content is Multipart) {
            return (0 until content.count)
                .map { content.getBodyPart(it) }
                .first { it.isMimeType("text/html") }
                .content.toString()
        }
        return content.toString()
    }

    /**
     * The number of SQL statements [block] runs (Hibernate statistics, on in the `qa` profile), to catch N+1 queries.
     */
    protected fun countQueries(block: () -> Unit): Long {
        val statistics = entityManagerFactory.unwrap(SessionFactory::class.java).statistics
        check(statistics.isStatisticsEnabled) { "hibernate.generate_statistics is off" }
        statistics.clear()
        block()
        return statistics.prepareStatementCount
    }

    protected fun download(
        url: String,
        expectedStatusCode: Int,
        expectedFileName: String?,
        expectedContentType: String,
        accessToken: String? = null,
    ): File? {
        folder.mkdirs()
        val cnn = URL(url).openConnection() as HttpURLConnection
        try {
            if (accessToken != null) {
                cnn.setRequestProperty("Authorization", "Bearer $accessToken")
            }
            cnn.connect()

            assertEquals(expectedStatusCode, cnn.responseCode)

            if (expectedStatusCode == 200) {
                assertEquals(expectedContentType, cnn.contentType)
                assertEquals("attachment; filename=\"$expectedFileName\"", cnn.getHeaderField("Content-Disposition"))

                val file = File(folder, expectedFileName ?: "")
                val output = FileOutputStream(file)
                output.use {
                    IOUtils.copy(cnn.inputStream, output)
                }
                return file
            } else {
                return null
            }
        } finally {
            cnn.disconnect()
        }
    }
}
