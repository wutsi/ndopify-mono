package com.wutsi.ndopify.offer.server.event

import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import java.util.Collections

/**
 * Records the [OfferHandedOffEvent]s the server publishes, whatever the thread: the endpoint tests' requests run on
 * the embedded server's threads, which `@RecordApplicationEvents` doesn't see.
 */
@Component
class OfferHandedOffEventRecorder {
    val events: MutableList<OfferHandedOffEvent> = Collections.synchronizedList(mutableListOf())

    @EventListener
    fun onHandedOff(event: OfferHandedOffEvent) {
        events.add(event)
    }
}
