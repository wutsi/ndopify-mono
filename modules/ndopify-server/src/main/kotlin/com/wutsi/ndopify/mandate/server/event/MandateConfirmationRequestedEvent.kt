package com.wutsi.ndopify.mandate.server.event

/**
 * Published by `MandateService.create` when a public form's mandate waits for its customer to confirm the submitted
 * address. [token] is the one-time credential of the confirmation link: it is in-process only, never logged, and never
 * carried by an entity. [tenantId] is the mandate's tenant, since the listener runs on a thread that has none.
 */
data class MandateConfirmationRequestedEvent(
    val mandateId: Long,
    val tenantId: Long,
    val token: String,
)
