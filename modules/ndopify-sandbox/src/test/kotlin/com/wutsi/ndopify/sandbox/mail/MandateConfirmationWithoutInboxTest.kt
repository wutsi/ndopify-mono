package com.wutsi.ndopify.sandbox.mail

import com.wutsi.ndopify.mandate.dto.CreateMandateResponse
import com.wutsi.ndopify.sandbox.SandboxTest
import com.wutsi.ndopify.sandbox.config.InboxConfiguration
import org.junit.jupiter.api.assertTimeoutPreemptively
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.boot.test.system.CapturedOutput
import org.springframework.boot.test.system.OutputCaptureExtension
import java.net.InetAddress
import java.net.ServerSocket
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** The form when the inbox is stopped ([SandboxTest]'s port, where nothing listens) or silent. */
@ExtendWith(OutputCaptureExtension::class)
class MandateConfirmationWithoutInboxTest : SandboxTest() {
    @Test
    fun `AC5 - without an inbox the form still answers and one line says so, without the address nor the link`(output: CapturedOutput) {
        val response = post("/v1/mandates", null, ConfirmationRequests.SEARCH, CreateMandateResponse::class.java)

        assertEquals(200, response.statusCode.value())
        val line = output.all.lines().single { "mail-not-sent" in it }
        assertFalse("visiteur" in line.lowercase(), line)
        assertFalse("token" in line.lowercase(), line)
    }

    @Test
    fun `AC5 - an inbox that never answers delays the form by a few seconds only`() {
        ServerSocket(0, 1, InetAddress.getByName(InboxConfiguration.HOST)).use { silent ->
            val configuration = InboxConfiguration()
            val mailet = MandateConfirmationMailet(
                configuration.mailService(silent.localPort),
                configuration.mailBodyResolver(),
            )

            assertTimeoutPreemptively(Duration.ofSeconds(10)) { mailet.send(ConfirmationRequests.SEARCH, "abc") }
        }
    }
}
