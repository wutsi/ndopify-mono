package com.wutsi.ndopify.sandbox

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Pins the wording of a mandate's dispatch: the glossary's **Assignment**, never an "offer" (an Offer is a buyer's
 * proposal on a property). Reads the sandbox's own comments, KDoc and test names; none of these is deployed, so nothing
 * on TEST can check them.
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
    fun `AC3 - sandbox comments and KDoc use Assignment, not offer, for a mandate's dispatch`() {
        assertWording(
            listOf(
                // modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/endpoint/AssignmentEndpoints.kt
                Wording("modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/endpoint/AssignmentEndpoints.kt", "The offers of a mandate to an agent (`/v1/assignments`)", "The assignments of a mandate to an agent (`/v1/assignments`)"),
                Wording("modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/endpoint/AssignmentEndpoints.kt", "the offer stays pending, and a restart brings back the same world", "the assignment stays pending, and a restart brings back the same world"),

                // modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/world/SandboxMandates.kt
                Wording("modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/world/SandboxMandates.kt", "its customers, its mandates, their offers to agents (assignments),", "its customers, its mandates, their assignments to agents,"),
                Wording("modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/world/SandboxMandates.kt", "* offer pending. Who may read what is decided by the endpoints", "* assignment pending. Who may read what is decided by the endpoints"),
                Wording("modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/world/SandboxMandates.kt", "/** The offer's life: it expires within a day of the start", "/** The assignment's life: it expires within a day of the start"),
                Wording("modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/world/SandboxMandates.kt", "/** The offer the mandate was assigned through, accepted the day after it was made. */", "/** The assignment the mandate was assigned through, accepted the day after it was made. */"),

                // modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/world/Personas.kt
                Wording("modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/world/Personas.kt", "whose offer, mandates and contracts are in [SandboxMandates]", "whose assignment, mandates and contracts are in [SandboxMandates]"),
            ),
        )
    }

    @Test
    fun `AC4 - sandbox test names use Assignment, not offer, for a mandate's dispatch`() {
        assertWording(
            listOf(
                // modules/ndopify-sandbox/src/test/kotlin/com/wutsi/ndopify/sandbox/endpoint/AssignmentEndpointsTest.kt
                Wording("modules/ndopify-sandbox/src/test/kotlin/com/wutsi/ndopify/sandbox/endpoint/AssignmentEndpointsTest.kt", "fun `AC2 - the busy agent's pending offer`()", "fun `AC2 - the busy agent's pending assignment`()"),
                Wording("modules/ndopify-sandbox/src/test/kotlin/com/wutsi/ndopify/sandbox/endpoint/AssignmentEndpointsTest.kt", "fun `AC7 - the empty personas still have no offer`()", "fun `AC7 - the empty personas still have no assignment`()"),

                // modules/ndopify-sandbox/src/test/kotlin/com/wutsi/ndopify/sandbox/endpoint/CustomerEndpointsTest.kt
                Wording("modules/ndopify-sandbox/src/test/kotlin/com/wutsi/ndopify/sandbox/endpoint/CustomerEndpointsTest.kt", "fun `AC7 - the offered mandate's customer is not the busy agent's to read`()", "fun `AC7 - the customer of a mandate with a pending assignment is not the busy agent's to read`()"),

                // modules/ndopify-sandbox/src/test/kotlin/com/wutsi/ndopify/sandbox/endpoint/MandateEndpointsTest.kt
                Wording("modules/ndopify-sandbox/src/test/kotlin/com/wutsi/ndopify/sandbox/endpoint/MandateEndpointsTest.kt", "fun `AC2 - the offered mandate`()", "fun `AC2 - the mandate with a pending assignment`()"),

                // modules/ndopify-sandbox/src/test/kotlin/com/wutsi/ndopify/sandbox/endpoint/MandatePageReadsTest.kt
                Wording("modules/ndopify-sandbox/src/test/kotlin/com/wutsi/ndopify/sandbox/endpoint/MandatePageReadsTest.kt", "fun `AC3 - the offered mandate's page answers after an accept`()", "fun `AC3 - the pending assignment's mandate page answers after an accept`()"),

                // modules/ndopify-sandbox/src/test/kotlin/com/wutsi/ndopify/sandbox/world/SandboxMandatesTest.kt
                Wording("modules/ndopify-sandbox/src/test/kotlin/com/wutsi/ndopify/sandbox/world/SandboxMandatesTest.kt", "fun `AC8 - the offered mandate has no agent and one pending assignment to the busy agent`()", "fun `AC8 - the mandate waiting for an agent has no agent and one pending assignment to the busy agent`()"),
            ),
        )
    }
}
