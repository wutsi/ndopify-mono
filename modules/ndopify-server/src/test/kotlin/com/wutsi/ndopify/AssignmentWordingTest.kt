package com.wutsi.ndopify

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Pins the wording of a mandate's dispatch: the glossary's **Assignment**, never an "offer" (an Offer is a buyer's
 * proposal on a property). Reads the repository's own comments, KDoc, docs, configuration comments, fixture
 * comments and test names; none of these is deployed, so nothing on TEST can check them.
 */
class AssignmentWordingTest {
    private data class Wording(val file: String, val before: String, val after: String)

    private fun assertWording(cases: List<Wording>) {
        cases.forEach { case ->
            val text = File("../..", case.file).readText()
            assertFalse(text.contains(case.before), "${case.file} still says: ${case.before}")
            assertTrue(text.contains(case.after), "${case.file} does not say: ${case.after}")
        }
    }

    @Test
    fun `AC1 - server comments, KDoc, config comments and docs use Assignment, not offer, for a mandate's dispatch`() {
        assertWording(
            listOf(
                // modules/ndopify-server/README.md
                Wording("modules/ndopify-server/README.md", "re-dispatches offers.", "re-dispatches assignments."),
                Wording("modules/ndopify-server/README.md", "KYC status, mandate offers", "KYC status, mandate"),
                Wording("modules/ndopify-server/README.md", "and assignments, contracts to sign", "assignments, contracts to sign"),

                // modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateOfferBotlet.kt
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateOfferBotlet.kt", "offer's expiry. The offer stays short on purpose", "assignment's expiry. The assignment stays short on purpose"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateOfferBotlet.kt", "which answer the offer, then a", "which answer the assignment, then a"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateOfferBotlet.kt", "to the offer's card on Partner Central's home page", "to the assignment's card on Partner Central's home page"),

                // modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramAssignmentCallbackHandler.kt
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramAssignmentCallbackHandler.kt", "Answers an offer from the chat: the tap", "Answers an assignment from the chat: the tap"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramAssignmentCallbackHandler.kt", "then edits the offer's message with the outcome.", "then edits the assignment's message with the outcome."),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramAssignmentCallbackHandler.kt", "only ever answers the offer of that agent", "only ever answers the assignment of that agent"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramAssignmentCallbackHandler.kt", "an unknown assignment or another agent's offer changes nothing", "an unknown assignment or another agent's assignment changes nothing"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramAssignmentCallbackHandler.kt", "mandate cancelled: the offer's buttons go", "mandate cancelled: the assignment's buttons go"),

                // modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramOfferCallback.kt
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramOfferCallback.kt", "The `callback_data` of an offer's buttons", "The `callback_data` of an assignment's buttons"),

                // modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/AssignmentRepository.kt
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/AssignmentRepository.kt", "/** Number of offers of an agent in a given status. */", "/** Number of assignments of an agent in a given status. */"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/AssignmentRepository.kt", "/** The offer's rank among its mandate's offers: 1 for the first. */", "/** The assignment's rank among its mandate's assignments: 1 for the first. */"),

                // modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/MandateRepository.kt
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/MandateRepository.kt", "without an offer in [assignmentStatus] (ex: waiting for an agent, without a PENDING offer:", "without an assignment in [assignmentStatus] (ex: waiting for an agent, without a PENDING assignment:"),

                // modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/domain/AssignmentEntity.kt
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/domain/AssignmentEntity.kt", "2 concurrent transitions of the same offer", "2 concurrent transitions of the same assignment"),

                // modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/AssignmentEndpoints.kt
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/AssignmentEndpoints.kt", "// Ex: an agent's pending offers: GET /v1/assignments?agent-id=12&status=PENDING", "// Ex: an agent's pending assignments: GET /v1/assignments?agent-id=12&status=PENDING"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/AssignmentEndpoints.kt", "// Expires the offer now, even before its TTL; the mandate goes to the next agent after commit", "// Expires the assignment now, even before its TTL; the mandate goes to the next agent after commit"),

                // modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt", "// The assigned agent or an admin; never the customer nor the offered agent", "// The assigned agent or an admin; never the customer nor the pending assignment's agent"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt", "// it already has a PENDING offer", "// it already has a PENDING assignment"),

                // modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentAcceptedEvent.kt
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentAcceptedEvent.kt", "once the agent accepted the offer and the mandate is", "once the agent accepted the assignment and the mandate is"),

                // modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentClosedEvent.kt
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentClosedEvent.kt", "when a PENDING offer is DECLINED (or EXPIRED)", "when a PENDING assignment is DECLINED (or EXPIRED)"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentClosedEvent.kt", "offer's new status, DECLINED or EXPIRED", "assignment's new status, DECLINED or EXPIRED"),

                // modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentEventListener.kt
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentEventListener.kt", "Offers the mandate of a declined or expired offer to the next agent, once the offer is committed", "Offers the mandate of a declined or expired assignment to the next agent, once the assignment is committed"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentEventListener.kt", "once the offer is committed, so nothing goes", "once the assignment is committed, so nothing goes"),

                // modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/MandateEventListener.kt
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/MandateEventListener.kt", "The offer runs on an executor thread once the mandate is committed", "The dispatch runs on an executor thread once the mandate is committed"),

                // modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/MandateManualAssignmentEvent.kt
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/MandateManualAssignmentEvent.kt", "Its offers expired `manual-after-expirations` times", "Its assignments expired `manual-after-expirations` times"),

                // modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/job/MandateJobs.kt
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/job/MandateJobs.kt", "/** Expires the offers past their TTL; their mandates go to the next agent. */", "/** Expires the assignments past their TTL; their mandates go to the next agent. */"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/job/MandateJobs.kt", "/** Offers the mandates waiting without an offer: came at night (first run after it), or had no candidate yet. */", "/** Offers the mandates waiting without an assignment: came at night (first run after it), or had no candidate yet. */"),

                // modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AnswerChannel.kt
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AnswerChannel.kt", "Where an agent answered an offer from", "Where an agent answered an assignment from"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AnswerChannel.kt", "a tap on the Telegram offer's buttons", "a tap on the Telegram assignment's buttons"),

                // modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentAccessService.kt
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentAccessService.kt", "Who may read an assignment (a mandate's offer to an agent), which is the offer's agent or an admin", "Who may read an assignment, which is the assignment's agent or an admin"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentAccessService.kt", "is the offer's, with a null party id", "is the assignment's, with a null party id"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentAccessService.kt", "restricted to its own offers (`agent-id` forced)", "restricted to its own assignments (`agent-id` forced)"),

                // modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentLog.kt
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentLog.kt", "Writes the lines of an offer's life after the dispatch", "Writes the lines of an assignment's life after the dispatch"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentLog.kt", "(a batch job's offers)", "(a batch job's assignments)"),

                // modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentOfferNotifier.kt
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentOfferNotifier.kt", "an offer is never lost", "an assignment is never lost"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentOfferNotifier.kt", "the offer's own deadline and re-dispatch", "the assignment's own deadline and re-dispatch"),

                // modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentService.kt
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentService.kt", "an agent's inbox shows its latest offers on top", "an agent's inbox shows its latest assignments on top"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentService.kt", "Accepts an offer on behalf of its agent.", "Accepts an assignment on behalf of its agent."),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentService.kt", "for another agent's offer → 409", "for another agent's assignment → 409"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentService.kt", "nothing about the offer. Once saved", "nothing about the assignment. Once saved"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentService.kt", "how many offers it took", "how many assignments it took"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentService.kt", "Declines an offer on behalf of its agent", "Declines an assignment on behalf of its agent"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentService.kt", "Expires a PENDING offer now, even before its TTL", "Expires a PENDING assignment now, even before its TTL"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentService.kt", "Expires the PENDING offers past their TTL", "Expires the PENDING assignments past their TTL"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentService.kt", "so one failing offer doesn't roll back the others. Each offer logs its own", "so one failing assignment doesn't roll back the others. Each assignment logs its own"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentService.kt", "waiting for an agent without a PENDING offer", "waiting for an agent without a PENDING assignment"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentService.kt", "counts this offer too", "counts this assignment too"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentService.kt", "someone else's offer is refused", "someone else's assignment is refused"),

                // modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/DispatchHours.kt
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/DispatchHours.kt", "no offer is made at night, and an offer's TTL only runs during the day", "no assignment is made at night, and an assignment's TTL only runs during the day"),

                // modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/DispatchResult.kt
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/DispatchResult.kt", "Why [MandateDispatcher.dispatch] made no offer.", "Why [MandateDispatcher.dispatch] made no assignment."),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/DispatchResult.kt", "let an offer on the mandate expire", "let an assignment on the mandate expire"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/DispatchResult.kt", "found the offered agent: the ranking", "found the assignment's agent: the ranking"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/DispatchResult.kt", "whose offer on the mandate expired", "whose assignment on the mandate expired"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/DispatchResult.kt", "The PENDING offer, or null when nothing was offered.", "The PENDING assignment, or null when nothing was offered."),

                // modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateAccessService.kt
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateAccessService.kt", "restricted to its own mandates, or to those offered", "restricted to its own mandates, or to those"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateAccessService.kt", "to it (`offered-to`, PENDING offers: the ones [ensureCanRead] lets it see). 403 if it asks for another agent's.", "dispatched to it (`offered-to`, PENDING assignments: the ones [ensureCanRead] lets it see). 403 if it asks for another agent's."),

                // modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcher.kt
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcher.kt", "source=fallback_expired offers and their acceptance", "source=fallback_expired assignments and their acceptance"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcher.kt", "already has a pending offer, is moved to MANUAL_ASSIGNMENT", "already has a pending assignment, is moved to MANUAL_ASSIGNMENT"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcher.kt", "expired offers), it's night, or it has no candidate left (nobody new, and nobody whose offer expired at most", "expired assignments), it's night, or it has no candidate left (nobody new, and nobody whose assignment expired at most"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcher.kt", "instead of only the offer. Called by", "instead of only the assignment. Called by"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcher.kt", "Offers that keep expiring (all agents together)", "Assignments that keep expiring (all agents together)"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcher.kt", "never while an offer is pending (ALREADY_PENDING above)", "never while an assignment is pending (ALREADY_PENDING above)"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcher.kt", "No offer at night, in the tenant's time zone", "No assignment at night, in the tenant's time zone"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcher.kt", "An expired offer isn't a refusal", "An expired assignment isn't a refusal"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcher.kt", "whose offer expired most recently", "whose assignment expired most recently"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcher.kt", "Each re-offer that expires counts toward manual-after-expirations", "Each re-assignment that expires counts toward manual-after-expirations"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcher.kt", "On offer, not on accept: an agent who ignores offers still moves down the rotation", "On assignment, not on accept: an agent who ignores assignments still moves down the rotation"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcher.kt", "at capacity or too many offers, it's dropped", "at capacity or too many assignments, it's dropped"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcher.kt", "The fallback's candidate: the agents whose offer on the mandate expired", "The fallback's candidate: the agents whose assignment on the mandate expired"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcher.kt", "Offers still unanswered: not flooded with more", "Assignments still unanswered: not flooded with more"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcher.kt", "0 right after an offer, back to 1 after FAIRNESS_WINDOW_HOURS", "0 right after an assignment, back to 1 after FAIRNESS_WINDOW_HOURS"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcher.kt", "PENDING offers aren't answered yet", "PENDING assignments aren't answered yet"),

                // modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt", "whatever its other offers", "whatever its other assignments"),
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt", "Its PENDING offer, if any, is expired", "Its PENDING assignment, if any, is expired"),

                // modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/endpoint/OpsEndpoint.kt
                Wording("modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/endpoint/OpsEndpoint.kt", "expiring an offer by hand", "expiring an assignment by hand"),

                // modules/ndopify-server/src/main/resources/application-prod.yml
                Wording("modules/ndopify-server/src/main/resources/application-prod.yml", "# Every hour: offers past their TTL go to the next agent", "# Every hour: assignments past their TTL go to the next agent"),

                // modules/ndopify-server/src/main/resources/application.yml
                Wording("modules/ndopify-server/src/main/resources/application.yml", "to accept an offer", "to accept its assignment"),
                Wording("modules/ndopify-server/src/main/resources/application.yml", "An agent with 3 offers unanswered", "An agent with 3 assignments unanswered"),
                Wording("modules/ndopify-server/src/main/resources/application.yml", "After 3 expired offers (any agents)", "After 3 expired assignments (any agents)"),
                Wording("modules/ndopify-server/src/main/resources/application.yml", "whose offer expired most recently", "whose assignment expired most recently"),
                Wording("modules/ndopify-server/src/main/resources/application.yml", "# No offer, and the TTL is paused", "# No assignment, and the TTL is paused"),
                Wording("modules/ndopify-server/src/main/resources/application.yml", "cron: \"0 */15 * * * ?\"     # Every 15 minutes: offers past their TTL go to the next agent", "cron: \"0 */15 * * * ?\"     # Every 15 minutes: assignments past their TTL go to the next agent"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/dao/AssignmentRepositoryTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/dao/AssignmentRepositoryTest.kt", "// PENDING offer", "// PENDING assignment"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/dao/AssignmentRepositoryTest.kt", "// DECLINED offer only", "// DECLINED assignment only"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/dao/AssignmentRepositoryTest.kt", "// Agent 20: offers 1, 4 PENDING, 3 ACCEPTED. Agent 30: offer 2 PENDING, 5 DECLINED", "// Agent 20: assignments 1, 4 PENDING, 3 ACCEPTED. Agent 30: assignment 2 PENDING, 5 DECLINED"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/DispatchMandateEndpointTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/DispatchMandateEndpointTest.kt", "// no new PENDING offer", "// no new PENDING assignment"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/DispatchMandateEndpointTest.kt", "// the offer e-mail runs on another thread", "// the assignment e-mail runs on another thread"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/ExpireAssignmentEndpointTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/ExpireAssignmentEndpointTest.kt", "agent 30, whose offer just expired, is offered it again", "agent 30, whose assignment just expired, is offered it again"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/GetMandateEndpointTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/GetMandateEndpointTest.kt", "Agent 30, only offered mandate 3", "Agent 30, only pending assignment on mandate 3"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/GetMandateOwnershipEndpointTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/GetMandateOwnershipEndpointTest.kt", "never the customer nor the offered agent.", "never the customer nor the pending assignment's agent."),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/SearchMandateEndpointTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/SearchMandateEndpointTest.kt", "// Admin, but for user 16: agent 30, offered mandate 1", "// Admin, but for user 16: agent 30, pending assignment on mandate 1"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentEventListenerTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentEventListenerTest.kt", "// --- Created: offer notification", "// --- Created: assignment notification"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt", "its 2nd offer, after a decline", "its 2nd assignment, after a decline"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt", "// Counted after the save, so the offer just expired is included", "// Counted after the save, so the assignment just expired is included"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateAccessServiceTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateAccessServiceTest.kt", "// Agent 30, PENDING offer: may read the mandate", "// Agent 30, PENDING assignment: may read the mandate"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt", "// --- The offer", "// --- The assignment"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt", "// --- Manual assignment after expired offers", "// --- Manual assignment after expired assignments"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt", "// --- Fallback: offered again to the agents whose offer expired", "// --- Fallback: offered again to the agents whose assignment expired"),

                // modules/ndopify-server/src/test/resources/application-qa.yml
                Wording("modules/ndopify-server/src/test/resources/application-qa.yml", "                cron: \"-\" # Never on its own: a run mid-suite would expire the fixtures' offers. Tests call MandateJobs", "                cron: \"-\" # Never on its own: a run mid-suite would expire the fixtures' assignments. Tests call MandateJobs"),

                // modules/ndopify-server/src/test/resources/db/test/mandate/CancelMandateEndpoint.sql
                Wording("modules/ndopify-server/src/test/resources/db/test/mandate/CancelMandateEndpoint.sql", "-- 1: waiting for an agent, with a PENDING offer   2: approved", "-- 1: waiting for an agent, with a PENDING assignment   2: approved"),

                // modules/ndopify-server/src/test/resources/db/test/mandate/DispatchMandateEndpoint.sql
                Wording("modules/ndopify-server/src/test/resources/db/test/mandate/DispatchMandateEndpoint.sql", "-- 11: 3 expired offers   12: 2 expired offers and 1 declined, under the limit", "-- 11: 3 expired assignments   12: 2 expired assignments and 1 declined, under the limit"),

                // modules/ndopify-server/src/test/resources/db/test/mandate/ExpireAssignmentEndpoint.sql
                Wording("modules/ndopify-server/src/test/resources/db/test/mandate/ExpireAssignmentEndpoint.sql", "-- 4, 5: expired offers of mandate 4   6: its 3rd offer, pending", "-- 4, 5: expired assignments of mandate 4   6: its 3rd assignment, pending"),
                Wording("modules/ndopify-server/src/test/resources/db/test/mandate/ExpireAssignmentEndpoint.sql", "-- 51: agent 20 declined mandate 5   52: its offer to agent 30, the only agent left (agent 20 has 3 PENDING offers)", "-- 51: agent 20 declined mandate 5   52: its assignment to agent 30, the only agent left (agent 20 has 3 PENDING assignments)"),

                // modules/ndopify-server/src/test/resources/db/test/mandate/SearchMandateEndpoint.sql
                Wording("modules/ndopify-server/src/test/resources/db/test/mandate/SearchMandateEndpoint.sql", "-- User 16: agent 30, offered mandate 1 (PENDING), whose customer is French (tenant: CM)", "-- User 16: agent 30, pending assignment on mandate 1, whose customer is French (tenant: CM)"),
            ),
        )
    }
}
