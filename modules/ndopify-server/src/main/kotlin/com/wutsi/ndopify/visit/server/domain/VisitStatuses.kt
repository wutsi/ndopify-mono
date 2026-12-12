package com.wutsi.ndopify.visit.server.domain

import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.visit.dto.VisitStatus

/**
 * The groups of [VisitStatus] the server's rules read, and the mandate statuses that end an agreement: its open
 * visits can't outlive it.
 */
object VisitStatuses {
    /** The statuses in which a match already has a visit: only one at a time. */
    val OPEN = setOf(VisitStatus.REQUESTED, VisitStatus.CONFIRMED, VisitStatus.CHECKED_IN)

    /** The visits an ended mandate makes moot; a CHECKED_IN visit is left alone. */
    val OPEN_TO_CANCEL = setOf(VisitStatus.REQUESTED, VisitStatus.CONFIRMED)

    /** The mandate statuses that end an agreement: its open visits can't outlive it. */
    val ENDED_MANDATE_STATUSES = setOf(MandateStatus.CLOSED, MandateStatus.CANCELLED)
}
