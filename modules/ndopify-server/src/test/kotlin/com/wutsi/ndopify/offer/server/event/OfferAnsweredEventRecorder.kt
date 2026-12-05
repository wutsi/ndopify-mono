package com.wutsi.ndopify.offer.server.event

import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import java.util.Collections

/**
 * Records the [OfferAnsweredEvent]s the server publishes, whatever the thread: the endpoint tests' requests run on the
 * embedded server's threads, which `@RecordApplicationEvents` doesn't see.
 */
@Component
class OfferAnsweredEventRecorder {
    val events: MutableList<OfferAnsweredEvent> = Collections.synchronizedList(mutableListOf())

    @EventListener
    fun onAnswered(event: OfferAnsweredEvent) {
        events.add(event)
    }
}
