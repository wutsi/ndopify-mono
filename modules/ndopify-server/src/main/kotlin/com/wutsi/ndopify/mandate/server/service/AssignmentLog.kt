package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.mandate.server.domain.AssignmentEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.platform.logger.KVLogger
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import java.util.Date

/**
 * Writes the lines of an assignment's life after the dispatch, in `MandateDispatcher`'s format:
 * `>>> Mandate#<m> Assignment#<a> - <EVENT> key=value ...` (or `>>> Mandate#<m> - <EVENT> ...` for the mandate), one
 * event per line, fields in the given order, null values skipped. The INFO lines also copy their fields to the
 * thread's [KVLogger]; DEBUG lines never do.
 *
 * Only ids, statuses, counts, scores and minutes go in the fields: never a name, an e-mail, a phone or a Telegram chat
 * id. Callers decide what to log and when; this class only formats. It never adds the ids to the [KVLogger] by
 * itself, because `DefaultKVLogger` appends a repeated key instead of overwriting it: [context] adds them, once, where
 * the thread's logger doesn't have them yet.
 */
@Component
class AssignmentLog(private val logger: KVLogger) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(AssignmentLog::class.java)
        private const val MINUTE = 60_000L

        /** Whole wall-clock minutes from [from] to [now], floored, never negative. */
        fun minutesSince(from: Date, now: Date): Long = ((now.time - from.time) / MINUTE).coerceAtLeast(0)
    }

    /** Adds `assignment_id`, `mandate_id` and `assignment_status` to the [KVLogger]. */
    fun context(assignment: AssignmentEntity) {
        logger.add("assignment_id", assignment.id)
        logger.add("mandate_id", assignment.mandate.id)
        logger.add("assignment_status", assignment.status)
    }

    /** Logs [event] at INFO, and adds its fields to the [KVLogger] unless [kv] is false (a batch job's assignments). */
    fun info(assignment: AssignmentEntity, event: String, fields: Map<String, Any?>, kv: Boolean = true) {
        LOGGER.info(line(prefix(assignment), event, fields))
        if (kv) {
            addAll(fields, emptySet())
        }
    }

    /** Logs [event] at DEBUG: an expected race, not an outcome. The [KVLogger] is left alone. */
    fun debug(assignment: AssignmentEntity, event: String, fields: Map<String, Any?>) {
        if (LOGGER.isDebugEnabled) {
            LOGGER.debug(line(prefix(assignment), event, fields))
        }
    }

    /** Logs a mandate-level [event] at INFO, and adds its fields to the [KVLogger] except the keys in [kvExcept]. */
    fun infoMandate(
        mandate: MandateEntity,
        event: String,
        fields: Map<String, Any?>,
        kvExcept: Set<String> = emptySet(),
    ) {
        LOGGER.info(line("Mandate#${mandate.id}", event, fields))
        addAll(fields, kvExcept)
    }

    private fun prefix(assignment: AssignmentEntity) = "Mandate#${assignment.mandate.id} Assignment#${assignment.id}"

    private fun line(prefix: String, event: String, fields: Map<String, Any?>): String =
        (listOf(">>> $prefix - $event") + fields.mapNotNull { (key, value) -> value?.let { "$key=$it" } })
            .joinToString(" ")

    private fun addAll(fields: Map<String, Any?>, except: Set<String>) {
        fields.filterKeys { it !in except }.forEach { (key, value) -> logger.add(key, value) }
    }
}
