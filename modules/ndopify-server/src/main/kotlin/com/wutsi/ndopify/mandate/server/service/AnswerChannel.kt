package com.wutsi.ndopify.mandate.server.service

/**
 * Where an agent answered an assignment from: the API (Partner Central) or a tap on the Telegram assignment's buttons. Only
 * logged (`channel=api|telegram` on the `ACCEPTED` / `DECLINED` lines), never stored.
 */
enum class AnswerChannel {
    API,
    TELEGRAM,
    ;

    /** The value logged: `api` or `telegram`. */
    val logValue: String get() = name.lowercase()
}
