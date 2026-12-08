package com.wutsi.ndopify.cli

/** A test transport: answers each request with the given block, so no test reaches the network. */
class FakeTransport(private val respond: (HttpRequest) -> HttpResponse) : HttpTransport {
    override fun execute(request: HttpRequest): HttpResponse = respond(request)
}
