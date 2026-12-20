package com.wutsi.ndopify.npc

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Pins the wording of a mandate's dispatch: the glossary's **Assignment**, never an "offer" (an Offer is a buyer's
 * proposal on a property). Reads Partner Central's own comments, KDoc, templates, assets and test names; none of
 * these is deployed, so nothing on TEST can check them.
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
    fun `AC2 - partner central comments, KDoc, templates, assets and docs use Assignment, not offer, for a mandate's dispatch`() {
        assertWording(
            listOf(
                // modules/ndopify-partner-central/src/main/assets/css/home.css
                Wording("modules/ndopify-partner-central/src/main/assets/css/home.css", "#448: the offer's CTA row.", "#448: the assignment's CTA row."),
                Wording("modules/ndopify-partner-central/src/main/assets/css/home.css", "On an offer card the badge sits on the title's line", "On an assignment card the badge sits on the title's line"),
                Wording("modules/ndopify-partner-central/src/main/assets/css/home.css", "offer card's CTA row, never in the mandate header", "assignment card's CTA row, never in the mandate header"),

                // modules/ndopify-partner-central/src/main/assets/js/home.js
                Wording("modules/ndopify-partner-central/src/main/assets/js/home.js", "the time left of each offer counts down", "the time left of each assignment counts down"),
                Wording("modules/ndopify-partner-central/src/main/assets/js/home.js", "so a stale offer can't be posted;", "so a stale assignment can't be posted;"),

                // modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdAssignmentClient.kt
                Wording("modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdAssignmentClient.kt", "the offers of a mandate to an agent.", "the assignments of a mandate to an agent."),
                Wording("modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdAssignmentClient.kt", "Accept and decline are only for the offer's agent", "Accept and decline are only for the assignment's agent"),
                Wording("modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdAssignmentClient.kt", "The agent's open offers, newest first.", "The agent's open assignments, newest first."),
                Wording("modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdAssignmentClient.kt", "The offer, for its mandate id.", "The assignment, for its mandate id."),
                Wording("modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdAssignmentClient.kt", "answers it only to the offer's agent", "answers it only to the assignment's agent"),
                Wording("modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdAssignmentClient.kt", "The mandate's accepted offer, if it was assigned through one.", "The mandate's accepted assignment, if it was assigned through one."),

                // modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdMandateClient.kt
                Wording("modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdMandateClient.kt", "The mandates offered to the agent (a PENDING offer), in one call.", "The mandates offered to the agent (a PENDING assignment), in one call."),

                // modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/assignment/AssignmentController.kt
                Wording("modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/assignment/AssignmentController.kt", "Accepting or declining an offer of the Espace agent.", "Accepting or declining an assignment of the Espace agent."),
                Wording("modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/assignment/AssignmentController.kt", "Accepting reads the offer first for its mandate id", "Accepting reads the assignment first for its mandate id"),
                Wording("modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/assignment/AssignmentController.kt", "must not consume the offer — a failed", "must not consume the assignment — a failed"),
                Wording("modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/assignment/AssignmentController.kt", "[FAILED]) on the offers, `MandateController.OUTCOME`", "[FAILED]) on the assignments, `MandateController.OUTCOME`"),
                Wording("modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/assignment/AssignmentController.kt", "only lets the offer's agent (from the token) act on it", "only lets the assignment's agent (from the token) act on it"),
                Wording("modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/assignment/AssignmentController.kt", "* offer that's no longer open (expired", "* assignment that's no longer open (expired"),
                Wording("modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/assignment/AssignmentController.kt", "The outcome for a call that failed on offer [id]: [CLOSED] when the offer is no longer open", "The outcome for a call that failed on assignment [id]: [CLOSED] when the assignment is no longer open"),
                Wording("modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/assignment/AssignmentController.kt", "The outcome shows at the top of the offers, below the profile", "The outcome shows at the top of the assignments, below the profile"),

                // modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/AssignmentView.kt
                Wording("modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/AssignmentView.kt", "An offer, as its card on the Espace agent shows it.", "An assignment, as its card on the Espace agent shows it."),

                // modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/AssignmentViews.kt
                Wording("modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/AssignmentViews.kt", "Builds the offers' cards of the Espace agent", "Builds the assignments' cards of the Espace agent"),

                // modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/HomeController.kt
                Wording("modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/HomeController.kt", "for one of the listed offers only. A String,", "for one of the listed assignments only. A String,"),
                Wording("modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/HomeController.kt", "The agent's PENDING offers still open, soonest expiry first", "The agent's PENDING assignments still open, soonest expiry first"),
                Wording("modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/HomeController.kt", "The mandates of [open] offers (one search for all of them)", "The mandates of [open] assignments (one search for all of them)"),
                Wording("modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/HomeController.kt", "An offer whose mandate isn't returned", "An assignment whose mandate isn't returned"),

                // modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-kind.html
                Wording("modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-kind.html", "the Espace agent's offer and mandate cards", "the Espace agent's assignment and mandate cards"),

                // modules/ndopify-partner-central/src/main/resources/templates/index.html
                Wording("modules/ndopify-partner-central/src/main/resources/templates/index.html", "no section without any offer, nor an outcome", "no section without any assignment, nor an outcome"),
                Wording("modules/ndopify-partner-central/src/main/resources/templates/index.html", "\"assignments\" are the offers (AssignmentView)", "\"assignments\" are the assignments (AssignmentView)"),
                Wording("modules/ndopify-partner-central/src/main/resources/templates/index.html", "the id of the offer whose decline confirmation", "the id of the assignment whose decline confirmation"),

                // modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/AssignmentViewsTest.kt
                Wording("modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/AssignmentViewsTest.kt", "/** An offer of [MANDATE] to the agent of ProfileFixtures", "/** An assignment of [MANDATE] to the agent of ProfileFixtures"),
            ),
        )
    }
}
