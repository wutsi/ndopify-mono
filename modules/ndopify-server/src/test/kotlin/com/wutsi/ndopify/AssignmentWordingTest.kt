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

    @Test
    fun `AC4 - server test names use Assignment, not offer, for a mandate's dispatch`() {
        assertWording(
            listOf(
                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/customer/server/endpoint/GetCustomerEndpointTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/customer/server/endpoint/GetCustomerEndpointTest.kt", "fun `offered agent - forbidden`()", "fun `pending assignment's agent - forbidden`()"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateOfferBotletTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateOfferBotletTest.kt", "fun `AC3 - a mandate offer sends the event line, the mandate line, the purchase detail and the expiry`()", "fun `AC3 - a mandate's assignment sends the event line, the mandate line, the purchase detail and the expiry`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateOfferBotletTest.kt", "fun `AC1 - the mandate offer stays a plain text message with its callback rows`()", "fun `AC1 - a mandate's assignment stays a plain text message with its callback rows`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateOfferBotletTest.kt", "fun `the offer's third button opens its card on Partner Central`()", "fun `the assignment's third button opens its card on Partner Central`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateOfferBotletTest.kt", "fun `a land purchase offer carries its financing and its documents`()", "fun `a land purchase assignment carries its financing and its documents`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateOfferBotletTest.kt", "fun `a listing offer is short - no details line and no ownership documents`()", "fun `a listing assignment is short - no details line and no ownership documents`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateOfferBotletTest.kt", "fun `a building sale offer is short too`()", "fun `a building sale assignment is short too`()"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramAssignmentCallbackHandlerTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramAssignmentCallbackHandlerTest.kt", "fun `accept answers the offer and edits it with the mandate link`()", "fun `accept answers the assignment and edits it with the mandate link`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramAssignmentCallbackHandlerTest.kt", "fun `decline answers the offer and edits the message, without a button`()", "fun `decline answers the assignment and edits the message, without a button`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramAssignmentCallbackHandlerTest.kt", "fun `an offer that is no longer pending says so and drops the buttons`()", "fun `an assignment that is no longer pending says so and drops the buttons`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramAssignmentCallbackHandlerTest.kt", "fun `another agent's offer changes nothing and reveals nothing`()", "fun `another agent's assignment changes nothing and reveals nothing`()"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/AcceptAssignmentEndpointTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/AcceptAssignmentEndpointTest.kt", "fun `offer of another agent`()", "fun `assignment of another agent`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/AcceptAssignmentEndpointTest.kt", "fun `offer of another agent no longer pending is forbidden, not conflict`()", "fun `assignment of another agent no longer pending is forbidden, not conflict`()"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/CancelMandateEndpointTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/CancelMandateEndpointTest.kt", "fun `the pending offer is expired`()", "fun `the pending assignment is expired`()"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/DeclineAssignmentEndpointTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/DeclineAssignmentEndpointTest.kt", "fun `offer of another agent`()", "fun `assignment of another agent`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/DeclineAssignmentEndpointTest.kt", "fun `offer of another agent no longer pending is forbidden, not conflict`()", "fun `assignment of another agent no longer pending is forbidden, not conflict`()"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/DispatchMandateEndpointTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/DispatchMandateEndpointTest.kt", "fun `the agent is e-mailed the offer`()", "fun `the agent is e-mailed the assignment`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/DispatchMandateEndpointTest.kt", "fun `too many expired offers - moved to manual assignment`()", "fun `too many expired assignments - moved to manual assignment`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/DispatchMandateEndpointTest.kt", "fun `expired and declined offers under the limit - offered`()", "fun `expired and declined assignments under the limit - offered`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/DispatchMandateEndpointTest.kt", "fun `nobody new left - offered again to the agent whose offer expired`()", "fun `nobody new left - offered again to the agent whose assignment expired`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/DispatchMandateEndpointTest.kt", "fun `re-offers used up - nothing offered`()", "fun `re-assignments used up - nothing offered`()"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/ExpireAssignmentEndpointTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/ExpireAssignmentEndpointTest.kt", "fun `the third expired offer - moved to manual assignment`()", "fun `the third expired assignment - moved to manual assignment`()"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/GetMandateEndpointTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/GetMandateEndpointTest.kt", "fun `hides the nationality from the offered agent`()", "fun `hides the nationality from the pending assignment's agent`()"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateAccessEndpointTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateAccessEndpointTest.kt", "fun `agent gets the mandate offered to it`()", "fun `agent gets the mandate of its pending assignment`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateAccessEndpointTest.kt", "fun `agent searches the mandates offered to it`()", "fun `agent searches the mandates of its pending assignments`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateAccessEndpointTest.kt", "fun `agent can't search the mandates offered to another agent`()", "fun `agent can't search the mandates of another agent's pending assignments`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateAccessEndpointTest.kt", "fun `admin searches the mandates offered to an agent`()", "fun `admin searches the mandates of an agent's pending assignments`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateAccessEndpointTest.kt", "fun `agent can't update the mandate offered to it`()", "fun `agent can't update the mandate of its pending assignment`()"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateConfirmationEndpointsTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateConfirmationEndpointsTest.kt", "fun `a used link - 409, and no second offer`()", "fun `a used link - 409, and no second assignment`()"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentEventListenerTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentEventListenerTest.kt", "fun `closed - a declined offer's re-dispatch logs closed_status next to new_assignment_id`()", "fun `closed - a declined assignment's re-dispatch logs closed_status next to new_assignment_id`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentEventListenerTest.kt", "fun `closed - an expired offer's re-dispatch logs closed_status=EXPIRED`()", "fun `closed - an expired assignment's re-dispatch logs closed_status=EXPIRED`()"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateListingTemplateTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateListingTemplateTest.kt", "fun offer()", "fun assignment()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateListingTemplateTest.kt", "fun `offer of a sale - the owner wants to sell`()", "fun `assignment of a sale - the owner wants to sell`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateListingTemplateTest.kt", "fun `offer without area nor availability`()", "fun `assignment without area nor availability`()"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateOfferMailetTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateOfferMailetTest.kt", "fun `send the offer to the agent`()", "fun `send the assignment to the agent`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateOfferMailetTest.kt", "fun `the offer opens the agent's conversation`()", "fun `the assignment opens the agent's conversation`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateOfferMailetTest.kt", "fun `a later offer e-mail continues the conversation`()", "fun `a later assignment e-mail continues the conversation`()"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateOfferTemplateTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateOfferTemplateTest.kt", "fun `an offer without ownership documents has no document line`()", "fun `an assignment without ownership documents has no document line`()"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentAccessServiceTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentAccessServiceTest.kt", "fun `the offer's agent may read it`()", "fun `the assignment's agent may read it`()"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt", "fun `expireDue - the offers past their TTL are expired, and their mandate re-dispatched`()", "fun `expireDue - the assignments past their TTL are expired, and their mandate re-dispatched`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt", "fun `expireDue - a failing offer doesn't stop the others`()", "fun `expireDue - a failing assignment doesn't stop the others`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt", "fun `expireDue - logs EXPIRED per offer with overdue_minutes and agent_expired_on_mandate`()", "fun `expireDue - logs EXPIRED per assignment with overdue_minutes and agent_expired_on_mandate`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt", "fun `sendOfferNotification - a pending offer goes to the notifier`()", "fun `sendOfferNotification - a pending assignment goes to the notifier`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt", "fun `sendOfferNotification - a closed offer is not notified`()", "fun `sendOfferNotification - a closed assignment is not notified`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt", "fun `sendOfferNotification - a non-pending offer logs NOTIFY_SKIPPED at DEBUG`()", "fun `sendOfferNotification - a non-pending assignment logs NOTIFY_SKIPPED at DEBUG`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt", "fun `sendAssignedEmail - a non-accepted offer logs NOTIFY_SKIPPED at DEBUG`()", "fun `sendAssignedEmail - a non-accepted assignment logs NOTIFY_SKIPPED at DEBUG`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt", "fun `acceptForAgent - accepts the offer of that agent`()", "fun `acceptForAgent - accepts the assignment of that agent`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt", "fun `acceptForAgent - another agent's offer is forbidden, before the status`()", "fun `acceptForAgent - another agent's assignment is forbidden, before the status`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt", "fun `acceptForAgent - an offer past its TTL is not pending`()", "fun `acceptForAgent - an assignment past its TTL is not pending`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt", "fun `declineForAgent - declines the offer of that agent`()", "fun `declineForAgent - declines the assignment of that agent`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt", "fun `acceptForAgent - logs ASSIGNED with the mandate's offer counts`()", "fun `acceptForAgent - logs ASSIGNED with the mandate's assignment counts`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt", "fun `an answer to a declined offer logs reason=ALREADY_DECLINED, even past the TTL`()", "fun `an answer to a declined assignment logs reason=ALREADY_DECLINED, even past the TTL`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt", "fun `accepting an offer whose mandate is cancelled logs reason=MANDATE_CANCELLED`()", "fun `accepting an assignment whose mandate is cancelled logs reason=MANDATE_CANCELLED`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt", "fun `another agent's offer logs no ANSWER_REFUSED and no assignment field`()", "fun `another agent's assignment logs no ANSWER_REFUSED and no assignment field`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt", "fun `a forced expiry of a non-pending offer logs no ANSWER_REFUSED`()", "fun `a forced expiry of a non-pending assignment logs no ANSWER_REFUSED`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt", "fun `dispatchPending - the mandates waiting without an offer are dispatched`()", "fun `dispatchPending - the mandates waiting without an assignment are dispatched`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt", "fun `dispatchPending - the mandates without an offer are not counted`()", "fun `dispatchPending - the mandates without an assignment are not counted`()"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt", "fun `candidates - an agent with too many offers unanswered is excluded`()", "fun `candidates - an agent with too many assignments unanswered is excluded`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt", "fun `candidates - one offer below the max unanswered - still a candidate`()", "fun `candidates - one assignment below the max unanswered - still a candidate`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt", "fun `candidates - only the unanswered offers count, not the answered nor ignored ones`()", "fun `candidates - only the unanswered assignments count, not the answered nor ignored ones`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt", "fun `candidates - every agent with too many offers unanswered - nothing offered`()", "fun `candidates - every agent with too many assignments unanswered - nothing offered`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt", "fun `responsiveness - ignored offers count as unanswered ones`()", "fun `responsiveness - ignored assignments count as unanswered ones`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt", "fun `responsiveness - pending offers are not answered yet`()", "fun `responsiveness - pending assignments are not answered yet`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt", "fun `offer - the best scoring agent gets a PENDING offer for the TTL`()", "fun `assignment - the best scoring agent gets a PENDING assignment for the TTL`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt", "fun `offer - the agent moves down the rotation`()", "fun `assignment - the agent moves down the rotation`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt", "fun `offer - the agent is notified after commit`()", "fun `assignment - the agent is notified after commit`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt", "fun `offer - the mandate itself is not changed`()", "fun `assignment - the mandate itself is not changed`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt", "fun `offer - the TTL only runs during the day`()", "fun `assignment - the TTL only runs during the day`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt", "fun `manual - a pending offer is never interrupted`()", "fun `manual - a pending assignment is never interrupted`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt", "fun `max expirations - a pending offer is never interrupted`()", "fun `max expirations - a pending assignment is never interrupted`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt", "fun `dispatch result - too many expired offers`()", "fun `dispatch result - too many expired assignments`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt", "fun `dispatch result - the mandate already has a pending offer`()", "fun `dispatch result - the mandate already has a pending assignment`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt", "fun `dispatch result - an offer reports the excluded candidates`()", "fun `dispatch result - an assignment reports the excluded candidates`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt", "fun `dispatch result - a declined agent with an expired offer is reported as DECLINED`()", "fun `dispatch result - a declined agent with an expired assignment is reported as DECLINED`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt", "fun `dispatch result - capacity is reported before the pending offers`()", "fun `dispatch result - capacity is reported before the pending assignments`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt", "fun `fallback - re-offers used up, the next expiry is offered`()", "fun `fallback - re-assignments used up, the next expiry is offered`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt", "fun `fallback - the most recent expiry with too many offers unanswered is skipped`()", "fun `fallback - the most recent expiry with too many assignments unanswered is skipped`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt", "fun `fallback - disabled, an agent past its re-offers is still reported as EXPIRED`()", "fun `fallback - disabled, an agent past its re-assignments is still reported as EXPIRED`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt", "fun `fallback - a re-offer is logged with source=fallback_expired`()", "fun `fallback - a re-assignment is logged with source=fallback_expired`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt", "fun `fallback - a first-pass offer is logged with source=primary`()", "fun `fallback - a first-pass assignment is logged with source=primary`()"),

                // modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/telegram/TelegramAssignmentCallbackEndpointTest.kt
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/telegram/TelegramAssignmentCallbackEndpointTest.kt", "fun `accept answers the offer`()", "fun `accept answers the assignment`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/telegram/TelegramAssignmentCallbackEndpointTest.kt", "fun `a tap from another tenant's chat answers that tenant's offer`()", "fun `a tap from another tenant's chat answers that tenant's assignment`()"),
                Wording("modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/telegram/TelegramAssignmentCallbackEndpointTest.kt", "fun `a tap on an expired offer changes nothing`()", "fun `a tap on an expired assignment changes nothing`()"),
            ),
        )
    }
}
