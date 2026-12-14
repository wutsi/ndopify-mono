package com.wutsi.ndopify.npc.ui.performance

import com.wutsi.ndopify.npc.client.ndopify.NdAgentClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.service.security.SignInRequiredException
import com.wutsi.ndopify.npc.ui.profile.ProfileRules
import com.wutsi.ndopify.web.core.service.TenantContext
import com.wutsi.ndopify.web.core.service.TenantFormatter
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.client.RestClientException

/**
 * *Ma performance* (`GET /performance`), the signed-in agent's own page. The agent comes only from [CurrentAgent]:
 * no id parameter is honoured, and a caller without an agent goes to sign-in through [SignInRequiredException].
 *
 * The `?period=` value is mapped by [PerformanceRules.period] (`all` = all time, else trailing 12 months). A failed
 * performance read degrades the page to its unavailable view with a retry link to the same period while the header
 * and account menu stay; the log names only the agent id and the error message.
 */
@Controller
class PerformanceController(
    private val currentAgent: CurrentAgent,
    private val agentClient: NdAgentClient,
    private val tenantContext: TenantContext,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(PerformanceController::class.java)
        const val VIEW = "performance"
    }

    @GetMapping("/performance")
    fun show(
        @RequestParam(required = false) period: String?,
        model: Model,
    ): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()
        ProfileRules.header(agent, model)
        model.addAttribute("accountCurrent", "performance")

        val requested = PerformanceRules.period(period)
        val formatter = TenantFormatter(tenantContext.getTenant())
        val performances = try {
            agentClient.performance(agent.id, requested).performances
        } catch (ex: RestClientException) {
            LOGGER.warn("Performance of agent ${agent.id} unavailable: ${ex.message}")
            null
        }
        model.addAttribute("view", PerformanceViews.of(performances, requested, formatter))
        return VIEW
    }
}
