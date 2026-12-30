package com.wutsi.ndopify.security.dto

/**
 * Request of the TEST-only QA persona sign-in (`POST /v1/qa/sign-in`): the persona's fixed key (`busy-agent`,
 * `new-agent`, `rejected-agent` or `contract-party`), never an e-mail address.
 */
data class QaSignInRequest(
    val persona: String = "",
)
