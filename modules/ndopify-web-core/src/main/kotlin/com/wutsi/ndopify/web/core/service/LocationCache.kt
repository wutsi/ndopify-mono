package com.wutsi.ndopify.web.core.service

import com.wutsi.ndopify.refdata.dto.Location
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap

/**
 * A TTL-bounded, in-memory cache of the global location reference data (cities, neighbourhoods), by id.
 *
 * A caller passes the ids it needs and the loader that reads the rest; only the ids the cache cannot answer reach
 * the loader, so a page asks the server once per location it has never seen. A location imported or renamed after it
 * was cached is read again once its entry expires. An id the loader does not return is not remembered, so a later
 * call asks again and a newly imported location is never hidden by a negative entry. Locations are global reference
 * data: the cache is not tenant-scoped.
 */
@Service
class LocationCache(
    private val clock: Clock,
) {
    companion object {
        /** How long a cached location is trusted. Matches the `/locations` proxy's browser cache. */
        val TTL: Duration = Duration.ofHours(1)
    }

    private val entries = ConcurrentHashMap<Long, Entry>()

    /**
     * The locations of [ids] the cache still holds, plus the ones [loader] returns for the rest. The result is keyed
     * by id; the loader is called once, with only the missing ids, in the order they were first asked for.
     */
    fun lookup(ids: Collection<Long>, loader: (List<Long>) -> List<Location>): Map<Long, Location> {
        val now = clock.millis()
        val found = HashMap<Long, Location>()
        val missing = ArrayList<Long>()
        for (id in ids.distinct()) {
            val entry = entries[id]
            if (entry != null && entry.expiresAt > now) {
                found[id] = entry.location
            } else {
                if (entry != null) entries.remove(id, entry)
                missing.add(id)
            }
        }
        if (missing.isNotEmpty()) {
            val expiresAt = now + TTL.toMillis()
            for (location in loader(missing)) {
                entries[location.id] = Entry(location, expiresAt)
                found[location.id] = location
            }
        }
        return found
    }

    private data class Entry(val location: Location, val expiresAt: Long)
}
