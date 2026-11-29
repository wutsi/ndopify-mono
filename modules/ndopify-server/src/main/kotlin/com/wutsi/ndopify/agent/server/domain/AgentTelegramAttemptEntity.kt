package com.wutsi.ndopify.agent.server.domain

import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.util.Date

/**
 * The wrong-link counter of one Telegram chat (and of all of them together), and its lock.
 *
 * Deliberately not @TenantId-filtered, like [AgentTelegramEntity]: the bot's webhook has no token and no tenant. The
 * row with `chat_id = 0` is the global counter, which every chat's failure also increments; a missing row is created
 * on the first failure.
 *
 * The lock is policy, not an invariant: it only slows a guessing run, and the next attempt past [lockedUntil] starts
 * a fresh streak.
 */
@Entity
@Table(name = "T_AGENT_TELEGRAM_ATTEMPT")
data class AgentTelegramAttemptEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    /** The chat this counter belongs to, or 0 for the global one. */
    val chatId: Long = 0,

    val failedAttempts: Int = 0,

    /** Set once the streak reached its threshold; the chat is refused until it passes. */
    val lockedUntil: Date? = null,

    val lastAttemptAt: Date? = null,

    val createdAt: Date = Date(),
    val modifiedAt: Date = Date(),
)
