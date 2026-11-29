package com.wutsi.ndopify.npc.ui.telegram

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.npc.client.ndopify.NdAgentClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.service.security.SignInRequiredException
import com.wutsi.ndopify.npc.ui.profile.ProfileRules
import jakarta.servlet.http.HttpSession
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClientException
import org.springframework.web.servlet.mvc.support.RedirectAttributes
import java.time.Clock

/**
 * The Telegram connection page (`GET /telegram`), its link request (`POST /telegram/link`) and its disconnect
 * (`POST /telegram/disconnect`).
 *
 * The page explains the three steps and says whether the agent's chat is linked; its first step asks ndopify-server
 * for a link, which it e-mails — the page never shows the token. `GET /telegram?disconnect=1` on a connected agent
 * opens the confirmation; the action itself posts. Both actions go back through the page, with a flash attribute. The
 * redirect target is fixed, never a URL from the request.
 *
 * The pending state is kept twice: [TelegramRules.SENT] is the flash that confirms the send once, and
 * [TelegramRules.SENT_UNTIL] the session's expiry, which outlives it for the token's TTL so that a refresh still
 * knows a link is waiting.
 */
@Controller
@RequestMapping("/telegram")
class TelegramController(
    private val currentAgent: CurrentAgent,
    private val agentClient: NdAgentClient,
    private val clock: Clock,
    @Value("\${ndopify.telegram.token-ttl-minutes:15}") private val tokenTtlMinutes: Long,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(TelegramController::class.java)

        const val VIEW = "telegram"
        const val REDIRECT = "redirect:/telegram"
    }

    /**
     * Renders the page. [disconnect] is the prototype's `?disconnect=1`: taken as text since Spring refuses "1" as a
     * boolean, it only opens the confirmation, and only for a connected agent.
     */
    @GetMapping
    fun show(
        model: Model,
        session: HttpSession,
        @RequestParam(name = "disconnect", required = false) disconnect: String?,
    ): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()
        ProfileRules.header(agent, model)
        model.addAttribute("telegramConnected", agent.telegramConnected)
        model.addAttribute("telegramLinkPending", pending(model, session))
        model.addAttribute(TelegramRules.DISCONNECT, agent.telegramConnected && disconnect != null)
        model.addAttribute("telegramTokenTtlMinutes", tokenTtlMinutes)
        return VIEW
    }

    /**
     * Asks ndopify-server for a connection link. A 409 `AGENT_TELEGRAM_ALREADY_CONNECTED` says so; every other server
     * error is the generic send failure.
     */
    @PostMapping("/link")
    fun requestLink(redirect: RedirectAttributes, session: HttpSession): String {
        currentAgent.get() ?: throw SignInRequiredException()

        try {
            agentClient.requestTelegramLink()
            redirect.addFlashAttribute(TelegramRules.SENT, true)
            session.setAttribute(TelegramRules.SENT_UNTIL, clock.millis() + tokenTtlMinutes * 60_000)
        } catch (ex: HttpClientErrorException) {
            if (errorCode(ex) == ErrorCode.AGENT_TELEGRAM_ALREADY_CONNECTED) {
                redirect.addFlashAttribute(TelegramRules.ERROR, TelegramRules.ALREADY_CONNECTED)
            } else {
                LOGGER.error("Server error: ${ex.message}", ex)
                redirect.addFlashAttribute(TelegramRules.ERROR, TelegramRules.SEND_FAILED)
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Server error: ${ex.message}", ex)
            redirect.addFlashAttribute(TelegramRules.ERROR, TelegramRules.SEND_FAILED)
        }

        return REDIRECT
    }

    /** Removes the agent's link; any failure is the generic disconnect failure. */
    @PostMapping("/disconnect")
    fun disconnect(redirect: RedirectAttributes): String {
        currentAgent.get() ?: throw SignInRequiredException()

        try {
            agentClient.disconnectTelegram()
            redirect.addFlashAttribute(TelegramRules.OUTCOME, TelegramRules.DISCONNECTED)
        } catch (ex: RestClientException) {
            LOGGER.error("Server error: ${ex.message}", ex)
            redirect.addFlashAttribute(TelegramRules.ERROR, TelegramRules.DISCONNECT_FAILED)
        }

        return REDIRECT
    }

    /**
     * True while a link is pending: the flash covers the redirect right after the request, the session's expiry the
     * refreshes until the token itself expires. An expired entry is cleared, so step 1 becomes primary again.
     */
    private fun pending(model: Model, session: HttpSession): Boolean {
        if (model.getAttribute(TelegramRules.SENT) != null) {
            return true
        }

        val until = session.getAttribute(TelegramRules.SENT_UNTIL) as? Long ?: return false
        if (until > clock.millis()) {
            return true
        }
        session.removeAttribute(TelegramRules.SENT_UNTIL)
        return false
    }

    private fun errorCode(ex: HttpClientErrorException): String? =
        try {
            ex.getResponseBodyAs(ErrorResponse::class.java)?.error?.code
        } catch (ignored: Exception) {
            null
        }
}
