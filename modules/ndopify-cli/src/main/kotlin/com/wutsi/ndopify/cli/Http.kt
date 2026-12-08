package com.wutsi.ndopify.cli

import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest.BodyPublishers
import java.net.http.HttpResponse.BodyHandlers
import java.time.Duration
import java.net.http.HttpRequest as JdkRequest

/** One HTTP call: its method, absolute URL, headers and optional JSON body. */
data class HttpRequest(
    val method: String,
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val body: String? = null,
)

/** One HTTP response, whatever its status: the client maps a non-2xx to an [ApiCallException]. */
data class HttpResponse(val status: Int, val body: String)

/** The transport the client sends through; tests substitute a fake, the CLI uses [JdkHttpTransport]. */
fun interface HttpTransport {
    fun execute(request: HttpRequest): HttpResponse
}

/**
 * The JDK transport. Every call sets an explicit connect timeout (10 s) and request timeout (30 s); a network failure
 * becomes an [UnreachableException], so a caller reports one plain line, never a stack trace (OPS-1).
 */
class JdkHttpTransport : HttpTransport {
    private val client: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build()

    override fun execute(request: HttpRequest): HttpResponse {
        try {
            val builder = JdkRequest.newBuilder()
                .uri(URI.create(request.url))
                .timeout(Duration.ofSeconds(30))
                .method(
                    request.method,
                    request.body?.let { BodyPublishers.ofString(it) } ?: BodyPublishers.noBody(),
                )
            request.headers.forEach { (name, value) -> builder.header(name, value) }
            val response = client.send(builder.build(), BodyHandlers.ofString())
            return HttpResponse(response.statusCode(), response.body())
        } catch (ex: IOException) {
            throw UnreachableException(request.url, ex)
        } catch (ex: InterruptedException) {
            Thread.currentThread().interrupt()
            throw UnreachableException(request.url, ex)
        }
    }
}

/** The server could not be reached: reported as one plain line, with its URL and the transport's cause. */
class UnreachableException(val serverUrl: String, cause: Throwable) :
    RuntimeException("could not reach $serverUrl", cause)

/** The server refused the call; [code] is its `ErrorResponse.error.code`, or null when the body was not an error. */
class ApiCallException(val code: String?, val status: Int) : RuntimeException()

/** A usage or configuration error: its message is the one `ndopify: …` line the CLI prints. */
class CliException(message: String) : RuntimeException(message)
