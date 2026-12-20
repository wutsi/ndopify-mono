package com.wutsi.ndopify.npc.ui.assignment

import com.wutsi.ndopify.npc.client.ndopify.NdAssignmentClient
import com.wutsi.ndopify.npc.ui.mandate.MandateController
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClientException
import org.springframework.web.servlet.mvc.support.RedirectAttributes

/**
 * Accepting or declining an assignment of the Espace agent.
 *
 * Accepting reads the assignment first for its mandate id and only then accepts: the agent lands on the mandate it just
 * took (its contact details and its next step), so a page we cannot route to must not consume the assignment — a failed
 * read leaves it untouched. The two outcomes live under different flash keys because they show on different pages:
 * [OUTCOME] (`declined`, [CLOSED], [FAILED]) on the assignments, `MandateController.OUTCOME` (`accepted`) on the mandate.
 *
 * The assignment id comes from the URL: ndopify-server only lets the assignment's agent (from the token) act on it. An
 * assignment that's no longer open (expired, already answered: 409; someone else's: 403; gone: 404) is [CLOSED], not an
 * error: the page it was on was just stale.
 */
@Controller
@RequestMapping("/assignments")
class AssignmentController(
    private val client: NdAssignmentClient,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(AssignmentController::class.java)

        const val OUTCOME = "assignment"
        const val DECLINED = "declined"
        const val CLOSED = "closed"
        const val FAILED = "error"

        private val CLOSED_STATUSES = setOf(403, 404, 409)
    }

    @PostMapping("/{id}/accept")
    fun accept(@PathVariable id: Long, redirect: RedirectAttributes): String {
        val mandateId =
            try {
                client.get(id).mandateId
            } catch (ex: RestClientException) {
                return offers(failure(id, "readable", ex), redirect)
            }
        if (mandateId <= 0) {
            LOGGER.warn("Offer $id carries no mandate")
            return offers(FAILED, redirect)
        }

        try {
            client.accept(id)
        } catch (ex: RestClientException) {
            return offers(failure(id, "accepted", ex), redirect)
        }
        redirect.addFlashAttribute(MandateController.OUTCOME, MandateController.ACCEPTED)
        return "redirect:/mandates/$mandateId"
    }

    @PostMapping("/{id}/decline")
    fun decline(@PathVariable id: Long, redirect: RedirectAttributes): String {
        try {
            client.decline(id)
        } catch (ex: RestClientException) {
            return offers(failure(id, "declined", ex), redirect)
        }
        return offers(DECLINED, redirect)
    }

    /** The outcome for a call that failed on assignment [id]: [CLOSED] when the assignment is no longer open, [FAILED] otherwise. */
    private fun failure(id: Long, action: String, ex: RestClientException): String {
        if (ex is HttpClientErrorException) {
            LOGGER.warn("Offer $id not $action: ${ex.statusCode}")
            return if (ex.statusCode.value() in CLOSED_STATUSES) CLOSED else FAILED
        }
        LOGGER.error("Offer $id not $action", ex)
        return FAILED
    }

    private fun offers(outcome: String, redirect: RedirectAttributes): String {
        redirect.addFlashAttribute(OUTCOME, outcome)
        // The outcome shows at the top of the assignments, below the profile: land there, not at the top of the page.
        return "redirect:/#assignments-title"
    }
}
