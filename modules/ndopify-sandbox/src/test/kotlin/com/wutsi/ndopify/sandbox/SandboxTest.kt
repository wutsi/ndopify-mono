package com.wutsi.ndopify.sandbox

import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.resttestclient.TestRestTemplate
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.ResponseEntity
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse

/**
 * The running mock on a random port, with a sign-in through `/sandbox/sign-in` and bearer-authenticated calls. Its inbox
 * is a port nothing listens on, so that no test writes to the inbox of a sandbox running on this machine.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = ["ndopify.sandbox.inbox.smtp-port=1"],
)
@AutoConfigureTestRestTemplate
abstract class SandboxTest {
    @Autowired
    protected lateinit var rest: TestRestTemplate

    @LocalServerPort
    protected var port: Int = 0

    private val http: HttpClient = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build()

    /** `GET /sandbox/sign-in?persona=<persona>`, without following its redirect. */
    protected fun signInResponse(persona: String): HttpResponse<String> =
        http.send(
            HttpRequest.newBuilder(URI("http://127.0.0.1:$port/sandbox/sign-in?persona=$persona")).GET().build(),
            HttpResponse.BodyHandlers.ofString(),
        )

    /** The sandbox token the sign-in link puts in the cookie of the persona's portal (Partner Central or e-signature). */
    protected fun signIn(persona: String): String =
        signInResponse(persona).headers().firstValue(HttpHeaders.SET_COOKIE).get()
            .substringAfter("=")
            .substringBefore(";")

    protected fun bearer(token: String?, body: Any? = null): HttpEntity<Any> =
        HttpEntity(body, HttpHeaders().apply { token?.let { setBearerAuth(it) } })

    protected fun <T : Any> get(path: String, token: String?, type: Class<T>): ResponseEntity<T> =
        rest.exchange(path, HttpMethod.GET, bearer(token), type)

    protected fun <T : Any> post(path: String, token: String?, body: Any?, type: Class<T>): ResponseEntity<T> =
        rest.exchange(path, HttpMethod.POST, bearer(token, body), type)
}
