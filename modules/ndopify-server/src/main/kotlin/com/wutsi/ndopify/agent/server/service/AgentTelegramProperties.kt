package com.wutsi.ndopify.agent.server.service

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

/**
 * `ndopify.agent.telegram`: how long a connection link stays valid, and how many wrong links lock a chat (or every
 * chat). They are policy, not invariants: an environment may tune them without a rebuild.
 */
@ConfigurationProperties("ndopify.agent.telegram")
data class AgentTelegramProperties(
    /** How long the connection link stays valid. */
    val tokenTtlMinutes: Long = 15,
    /** Wrong links after which a chat is locked. */
    val maxFailedAttempts: Int = 5,
    /** How long the chat stays locked. */
    val lockDuration: Duration = Duration.ofHours(1),
    /** Wrong links across all chats that lock every chat. */
    val globalMaxFailedAttempts: Int = 50,
    /** How long the global lock lasts. */
    val globalLockDuration: Duration = Duration.ofMinutes(15),
)
