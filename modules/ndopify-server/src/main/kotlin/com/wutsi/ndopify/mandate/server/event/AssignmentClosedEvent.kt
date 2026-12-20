package com.wutsi.ndopify.mandate.server.event

import com.wutsi.ndopify.mandate.dto.AssignmentStatus

/**
 * Published by `AssignmentService`, inside its transaction, when a PENDING assignment is DECLINED (or EXPIRED): its
 * mandate is then free to be offered to the next agent. Carries ids rather than the entity, so listeners reload what
 * they need. [tenantId] is the assignment's tenant, since listeners run on a thread that has none. [status] is the
 * assignment's new status, DECLINED or EXPIRED, logged by the re-dispatch as `closed_status`.
 */
data class AssignmentClosedEvent(
    val assignmentId: Long,
    val mandateId: Long,
    val tenantId: Long,
    val status: AssignmentStatus,
)
