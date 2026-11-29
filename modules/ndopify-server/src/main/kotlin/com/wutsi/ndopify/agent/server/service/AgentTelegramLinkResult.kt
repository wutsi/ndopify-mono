package com.wutsi.ndopify.agent.server.service

import java.util.Date

/**
 * The outcome of a chat opening a connection link, mapped to its French reply by `AgentTelegramStartCommand`.
 *
 * [InvalidLink] covers a token that is unknown, expired or already used; [ChatAlreadyLinked] a chat linked to
 * another account, with both links left untouched; [Locked] the retry time of a chat or global lock that refused the
 * attempt.
 */
sealed interface AgentTelegramLinkResult {
    data object Connected : AgentTelegramLinkResult

    data object InvalidLink : AgentTelegramLinkResult

    data object ChatAlreadyLinked : AgentTelegramLinkResult

    data class Locked(val retryAt: Date) : AgentTelegramLinkResult
}
