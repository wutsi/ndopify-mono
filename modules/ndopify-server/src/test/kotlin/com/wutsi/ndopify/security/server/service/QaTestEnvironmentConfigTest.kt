package com.wutsi.ndopify.security.server.service

import org.yaml.snakeyaml.Yaml
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QaTestEnvironmentConfigTest {
    private val root = File("../..")
    private val profileText = File(root, ".agents/project-profile.yaml").readText()
    private val profile = Yaml().load<Map<String, Any?>>(profileText)
    private val test = map(map(profile["environment"])["test"])

    @Test
    fun `AC1 - the profile configures TEST with its URLs, origins, QA personas, data steps and viewports`() {
        assertFalse(profileText.contains("QA_SIGN_IN_SECRET"), "the profile names the sign-in secret")
        assertFalse(profileText.contains("QA_EMAIL_DOMAIN"), "the profile names the e-mail domain")
        assertEquals(false, test["mocked"])

        val urls = map(test["urls"])
        assertEquals("\${NDOPIFY_SERVER_URL}", urls["server"])
        assertEquals(PARTNER_CENTRAL, urls["partner-central"])
        assertEquals(E_SIGNATURE, urls["esignature"])
        assertEquals(PUBLIC_SITE, urls["web"])

        val origins = test["origins"] as List<*>
        listOf(
            "https://com-wutsi-ndopify-test.s3.amazonaws.com",
            "https://com-wutsi-ndopify-test.s3.us-east-1.amazonaws.com",
            "https://ik.imagekit.io",
            "https://fonts.googleapis.com",
            "https://fonts.gstatic.com",
            "https://cdn.jsdelivr.net",
        ).forEach { assertTrue(it in origins, "missing origin $it") }

        val personas = map(test["personas"])
        assertEquals(setOf("busy-agent", "new-agent", "rejected-agent", "contract-party", "visitor"), personas.keys)
        signIn(personas, "busy-agent", PARTNER_CENTRAL)
        signIn(personas, "new-agent", PARTNER_CENTRAL)
        signIn(personas, "rejected-agent", PARTNER_CENTRAL)
        signIn(personas, "contract-party", E_SIGNATURE)
        assertEquals(mapOf("type" to "none"), map(map(personas["visitor"])["auth"]))
        personas.forEach { (name, value) -> assertNull(map(value)["fresh"], "$name has a fresh command on TEST") }

        val setUp = map((test["before"] as List<*>).single())
        assertEquals("python3 scripts/qa-setup.py {story} \${NDOPIFY_SERVER_URL} $PARTNER_CENTRAL", setUp["run"])
        assertNull(setUp["background"])
        assertNull(setUp["ready"])
        val cleanUp = map((test["after"] as List<*>).single())
        assertEquals("python3 scripts/qa-cleanup.py {story} \${NDOPIFY_SERVER_URL} $PARTNER_CENTRAL", cleanUp["run"])
        assertNull(cleanUp["background"])
        assertNull(cleanUp["ready"])

        assertEquals(listOf("mobile", "desktop"), test["default_viewports"])
        assertEquals(setOf("mobile", "desktop"), map(test["viewports"]).keys)
    }

    @Test
    fun `AC2 - the sandbox stays and the kit floor carries bir#190`() {
        val sandbox = map(map(profile["environment"])["sandbox"])
        assertEquals(true, sandbox["mocked"])
        assertEquals("http://localhost:8081", map(sandbox["urls"])["partner-central"])
        assertEquals("modules/ndopify-sandbox/sandbox.sh all", map((sandbox["before"] as List<*>).single())["run"])
        assertTrue(map(sandbox["personas"]).keys.containsAll(setOf("busy-agent", "contract-party", "visitor")))

        val minVersion = map(profile["kit"])["min_version"] as String
        assertTrue(atLeast(minVersion, "0.4.28"), "kit.min_version $minVersion must carry wutsi/bir#190")
    }

    @Test
    fun `AC3 - the agent instructions tell how a check uses TEST and stay within budget`() {
        val agentsFile = File(root, "AGENTS.md")
        val agents = agentsFile.readText()
        val start = agents.indexOf("- **Verification on TEST**")
        assertTrue(start >= 0, "AGENTS.md has no Verification on TEST rule")
        val end = agents.indexOf("\n- **", start + 1).takeIf { it >= 0 } ?: agents.length
        val rule = agents.substring(start, end)
        listOf(
            "environment.test",
            "qa-setup.py",
            "qa-cleanup.py",
            "visitor",
            "deploy-test",
            "**Environment:** sandbox",
            "NDOPIFY_SERVER_URL",
            "QA_SIGN_IN_SECRET",
            "QA_EMAIL_DOMAIN",
        ).forEach { assertTrue(it in rule, "the Verification on TEST rule does not name $it") }
        assertTrue(agentsFile.readBytes().size <= 15_000, "AGENTS.md is over its 15,000 B budget")

        val contributing = File(root, "CONTRIBUTING.md").readText()
        listOf("NDOPIFY_SERVER_URL", "QA_SIGN_IN_SECRET", "QA_EMAIL_DOMAIN").forEach {
            assertTrue(it in contributing, "CONTRIBUTING.md does not name $it")
        }
    }

    private fun signIn(personas: Map<String, Any?>, name: String, portal: String) {
        val auth = map(map(personas[name])["auth"])
        assertEquals("command", auth["type"], name)
        assertEquals(
            "python3 scripts/qa-sign-in.py $name \${NDOPIFY_SERVER_URL} $portal {state}",
            auth["run"],
            name,
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun map(value: Any?): Map<String, Any?> = value as Map<String, Any?>

    private fun atLeast(version: String, floor: String): Boolean {
        val actual = version.split(".").map { it.toInt() }
        val required = floor.split(".").map { it.toInt() }
        for (i in 0 until maxOf(actual.size, required.size)) {
            val a = actual.getOrElse(i) { 0 }
            val b = required.getOrElse(i) { 0 }
            if (a != b) {
                return a > b
            }
        }
        return true
    }

    private companion object {
        const val PARTNER_CENTRAL = "https://ndopify-partner-central-test-1c1ff4528350.herokuapp.com"
        const val E_SIGNATURE = "https://ndopify-esignature-test-5e4fb3a7b0eb.herokuapp.com"
        const val PUBLIC_SITE = "https://ndopify-web-test-97e7bcf0539c.herokuapp.com"
    }
}
