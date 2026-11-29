package com.wutsi.ndopify.agent.server.service

import com.wutsi.ndopify.agent.server.dao.AgentTelegramRepository
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.domain.AgentTelegramEntity
import com.wutsi.ndopify.agent.server.event.AgentTelegramLinkCreatedEvent
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.security.server.service.MembershipService
import jakarta.transaction.Transactional
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import java.time.Clock
import java.util.Date

@Service
@EnableConfigurationProperties(AgentTelegramProperties::class)
class AgentTelegramService(
    private val dao: AgentTelegramRepository,
    private val generator: TelegramTokenGenerator,
    private val attempts: AgentTelegramAttemptService,
    private val eventPublisher: ApplicationEventPublisher,
    private val clock: Clock,
    private val membershipService: MembershipService,
    private val properties: AgentTelegramProperties,
) {
    /**
     * Stores a new connection link token for the agent, replacing any previous one, and publishes it so that
     * `AgentTelegramLinkEventListener` e-mails its deep link.
     *
     * Only the token's SHA-256 digest is stored; the clear value lives only in the e-mail. An agent whose chat is
     * already linked gets 409 [ErrorCode.AGENT_TELEGRAM_ALREADY_CONNECTED] (it may disconnect first).
     */
    @Transactional(rollbackOn = [Exception::class])
    fun requestLink(agent: AgentEntity) {
        val existing = dao.findByAgentId(agent.id!!)
        if (existing?.chatId != null) {
            throw ConflictException(Error(ErrorCode.AGENT_TELEGRAM_ALREADY_CONNECTED))
        }

        val now = clock.millis()
        val token = generator.generate()
        val link = (existing ?: AgentTelegramEntity(tenantId = membershipService.currentTenantId(), agentId = agent.id!!))
            .copy(
                code = generator.hash(token),
                codeExpiresAt = Date(now + properties.tokenTtlMinutes * 60_000),
                modifiedAt = Date(now),
            )
        dao.save(link)

        eventPublisher.publishEvent(
            AgentTelegramLinkCreatedEvent(membershipService.currentTenantId(), agent.id!!, token, properties.tokenTtlMinutes)
        )
    }

    /**
     * Removes the agent's Telegram link, its pending token included: its notifications go back to e-mail, and it may
     * link another chat with a new link. Idempotent — an agent without a row is left as is.
     */
    @Transactional(rollbackOn = [Exception::class])
    fun disconnect(agent: AgentEntity) {
        val existing = dao.findByAgentId(agent.id!!) ?: return
        dao.save(
            existing.copy(
                chatId = null,
                linkedAt = null,
                code = null,
                codeExpiresAt = null,
                modifiedAt = Date(clock.millis()),
            ),
        )
    }

    /** True once the agent's chat is linked: a row with a pending token only isn't connected. */
    fun isConnected(agentId: Long): Boolean = chatId(agentId) != null

    /** The agent's linked chat, or null while it isn't linked. */
    fun chatId(agentId: Long): Long? = dao.findByAgentId(agentId)?.chatId

    /**
     * The link row of a chat: the global link table names its tenant and agent, which is what a Telegram update acts
     * in (it carries no JWT and no `X-Tenant-ID`).
     */
    fun findByChatId(chatId: Long): AgentTelegramEntity? = dao.findByChatId(chatId)

    /** True when the chat is linked to an agent account. */
    fun isLinked(chatId: Long): Boolean = dao.findByChatId(chatId) != null

    /**
     * Links the chat that opened [token] to the agent account that token was issued to.
     *
     * The bot's webhook has no token and no tenant: the row is found by the token's digest alone (a token of another
     * tenant links that agent). A chat already linked is answered before anything is consumed or counted: the valid
     * link of another agent is [AgentTelegramLinkResult.ChatAlreadyLinked], any other (its own agent's, an unknown,
     * expired or used one) [AgentTelegramLinkResult.AlreadyConnected]. Then a lock refuses it with its retry time. A
     * null, expired or already-used token is [AgentTelegramLinkResult.InvalidLink] and counts as a wrong attempt.
     * [`AgentTelegramRepository.link`] re-checks the digest in its own update, so a token used meanwhile links
     * nothing — the single-use guarantee.
     */
    @Transactional(rollbackOn = [Exception::class])
    fun connect(token: String, chatId: Long): AgentTelegramLinkResult {
        val linked = dao.findByChatId(chatId)
        if (linked != null) {
            val owner = dao.findByCode(generator.hash(token))
            return if (owner != null && owner.agentId != linked.agentId) {
                AgentTelegramLinkResult.ChatAlreadyLinked
            } else {
                AgentTelegramLinkResult.AlreadyConnected
            }
        }

        val state = attempts.lock(chatId)
        state.retryAt?.let {
            return AgentTelegramLinkResult.Locked(it)
        }

        val hash = generator.hash(token)
        val link = dao.findByCode(hash)
        if (link == null || link.chatId != null || link.codeExpiresAt == null || !link.codeExpiresAt.after(state.now)) {
            attempts.recordFailure(state)
            return AgentTelegramLinkResult.InvalidLink
        }

        return if (dao.link(hash, chatId, state.now) == 1) {
            attempts.reset(state)
            AgentTelegramLinkResult.Connected
        } else {
            attempts.recordFailure(state)
            AgentTelegramLinkResult.InvalidLink
        }
    }
}
