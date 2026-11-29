package com.wutsi.ndopify.agent.server.service

import com.wutsi.ndopify.agent.server.dao.AgentTelegramAttemptRepository
import com.wutsi.ndopify.agent.server.domain.AgentTelegramAttemptEntity
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.stereotype.Service
import java.time.Clock
import java.util.Date

/**
 * One connect call's two counters, locked for the rest of its transaction. [retryAt] is set while a lock refuses.
 */
data class AgentTelegramAttemptState(
    val chatId: Long,
    val now: Date,
    val global: AgentTelegramAttemptEntity,
    val chat: AgentTelegramAttemptEntity?,
    val retryAt: Date?,
)

/**
 * Counts a chat's wrong connection links, and every chat's together, and answers when a lock refuses.
 *
 * Both counters are global (the bot's webhook carries no tenant); the global one is the row with `chat_id = 0`. They
 * are read `FOR UPDATE` — the global row first, then the chat's — for the caller's transaction, so a wrong link
 * counts once and a link is never accepted past a lock. The lock is policy, not an invariant: an expired one starts
 * a fresh streak.
 */
@Service
@EnableConfigurationProperties(AgentTelegramProperties::class)
class AgentTelegramAttemptService(
    private val dao: AgentTelegramAttemptRepository,
    private val clock: Clock,
    private val properties: AgentTelegramProperties,
) {
    companion object {
        /** The chat id of the global counter: every chat's failure also counts there. */
        const val GLOBAL_CHAT_ID = 0L
    }

    /**
     * Locks both counters and reports the later lock still in force: [AgentTelegramAttemptState.retryAt] is null when
     * no lock refuses this chat. A missing global row is created here, so the first connect never fails on it.
     */
    fun lock(chatId: Long): AgentTelegramAttemptState {
        val now = Date(clock.millis())
        val global = dao.findByChatIdForUpdate(GLOBAL_CHAT_ID)
            ?: dao.save(AgentTelegramAttemptEntity(chatId = GLOBAL_CHAT_ID, createdAt = now, modifiedAt = now))
        val chat = if (chatId == GLOBAL_CHAT_ID) null else dao.findByChatIdForUpdate(chatId)

        val retryAt = listOfNotNull(global.lockedUntil, chat?.lockedUntil)
            .filter { it.after(now) }
            .maxOrNull()
        return AgentTelegramAttemptState(chatId = chatId, now = now, global = global, chat = chat, retryAt = retryAt)
    }

    /**
     * Counts one wrong link on both counters, creating the chat's row if it is its first. A streak whose lock has
     * passed starts over at this failure; a counter that reaches its threshold is locked for its duration.
     */
    fun recordFailure(state: AgentTelegramAttemptState) {
        val chat = state.chat ?: AgentTelegramAttemptEntity(chatId = state.chatId, createdAt = state.now, modifiedAt = state.now)
        if (state.chatId != GLOBAL_CHAT_ID) {
            dao.save(failed(chat, properties.maxFailedAttempts, properties.lockDuration, state.now))
        }
        dao.save(failed(state.global, properties.globalMaxFailedAttempts, properties.globalLockDuration, state.now))
    }

    /**
     * Clears the chat's streak after a success. The global counter is left alone: a valid link does not account for
     * the wrong ones of every other chat.
     */
    fun reset(state: AgentTelegramAttemptState) {
        val chat = state.chat ?: return
        if (chat.failedAttempts == 0 && chat.lockedUntil == null) {
            return
        }
        dao.save(
            chat.copy(
                failedAttempts = 0,
                lockedUntil = null,
                modifiedAt = state.now,
            ),
        )
    }

    private fun failed(
        counter: AgentTelegramAttemptEntity,
        maxAttempts: Int,
        lockDuration: java.time.Duration,
        now: Date,
    ): AgentTelegramAttemptEntity {
        val attempts = if (counter.lockedUntil != null) 1 else counter.failedAttempts + 1
        return counter.copy(
            failedAttempts = attempts,
            lockedUntil = if (attempts >= maxAttempts) Date(now.time + lockDuration.toMillis()) else null,
            lastAttemptAt = now,
            modifiedAt = now,
        )
    }
}
