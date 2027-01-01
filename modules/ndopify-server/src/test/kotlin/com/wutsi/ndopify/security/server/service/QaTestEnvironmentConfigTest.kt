package com.wutsi.ndopify.security.server.service

import org.yaml.snakeyaml.Yaml
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QaTestEnvironmentConfigTest {
    private val root = File("../..")
    private val profileText = File(root, ".agents/project-profile.yaml").readText()
    private val profile = Yaml().load<Map<String, Any?>>(profileText)
    private val environment = map(profile["environment"])
    private val test = map(environment["test"])
    private val sandbox = map(environment["sandbox"])

    @Test
    fun `AC1 - the profile configures TEST with its URLs, origins, QA personas, data steps and viewports`() {
        // #982: TEST declares the QA variables the scripts read in requires.env, for bir doctor and the preflight.
        assertEquals(
            listOf(
                "HEROKU_API_KEY",
                "QA_SIGN_IN_SECRET",
                "QA_EMAIL_DOMAIN",
                "MAILPIT_SERVER_URL",
                "MAILPIT_USER",
                "MAILPIT_PASSWORD",
            ),
            map(test["requires"])["env"],
        )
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
        assertEquals(
            setOf(
                "busy-agent",
                "new-agent",
                "rejected-agent",
                "second-agent",
                "contract-party",
                "buyer",
                "visitor",
            ),
            personas.keys,
        )
        signIn(personas, "busy-agent", PARTNER_CENTRAL)
        signIn(personas, "new-agent", PARTNER_CENTRAL)
        signIn(personas, "rejected-agent", PARTNER_CENTRAL)
        signIn(personas, "second-agent", PARTNER_CENTRAL)
        signIn(personas, "contract-party", E_SIGNATURE)
        signIn(personas, "buyer", E_SIGNATURE)
        assertEquals(mapOf("type" to "none"), map(map(personas["visitor"])["auth"]))
        personas.forEach { (name, value) -> assertNull(map(value)["fresh"], "$name has a fresh command on TEST") }

        val before = test["before"] as List<*>
        assertEquals(2, before.size, "the TEST set-up must warm the apps up before the QA set-up")
        val setUp = map(before[1])
        assertEquals("python3 scripts/qa-setup.py {story} \${NDOPIFY_SERVER_URL} $PARTNER_CENTRAL", setUp["run"])
        assertEquals(1800, setUp["timeout"])
        assertNull(setUp["background"])
        assertNull(setUp["ready"])
        val cleanUp = map((test["after"] as List<*>).single())
        assertEquals(
            "python3 scripts/qa-cleanup.py {story} \${NDOPIFY_SERVER_URL} $PARTNER_CENTRAL",
            cleanUp["run"],
        )
        assertNull(cleanUp["background"])
        assertNull(cleanUp["ready"])

        assertEquals(listOf("mobile"), test["default_viewports"])
        assertEquals(map(sandbox["viewports"]), map(test["viewports"]))
    }

    @Test
    fun `AC1 - the TEST set-up warms every TEST app before the QA set-up runs`() {
        val before = test["before"] as List<*>
        assertEquals(2, before.size)
        val warmUp = map(before[0])
        val setUp = map(before[1])
        val warmUpRun = warmUp["run"].toString()
        assertTrue(warmUpRun.startsWith("python3 scripts/qa-warmup.py \${NDOPIFY_SERVER_URL} "), warmUpRun)
        assertEquals(360, warmUp["timeout"])
        assertNull(warmUp["background"])
        assertNull(warmUp["ready"])
        assertTrue(setUp["run"].toString().startsWith("python3 scripts/qa-setup.py "), setUp["run"].toString())
    }

    @Test
    fun `AC3 - the TEST set-up's warm-up names Partner Central's TEST app`() {
        assertTrue(warmUpRun().contains(PARTNER_CENTRAL), warmUpRun())
    }

    @Test
    fun `AC4 - the TEST set-up's warm-up names the E-signature portal's TEST app`() {
        assertTrue(warmUpRun().contains(E_SIGNATURE), warmUpRun())
    }

    @Test
    fun `AC5 - the TEST set-up's warm-up names the public site's TEST app`() {
        assertTrue(warmUpRun().contains(PUBLIC_SITE), warmUpRun())
    }

    private fun warmUpRun(): String = map((test["before"] as List<*>)[0])["run"].toString()

    @Test
    fun `AC7 - the profile lists the second-agent persona and names the two verified Agents of Ville Test Occupée`() {
        val personas = map(test["personas"])
        val second = map(personas["second-agent"])
        val busy = map(personas["busy-agent"])
        val newAgent = map(personas["new-agent"])
        assertTrue(second["description"].toString().contains("Ville Test Occupée"), second["description"].toString())
        assertTrue(busy["description"].toString().contains("Ville Test Occupée"), busy["description"].toString())
        val newAgentDescription = newAgent["description"].toString()
        assertTrue(newAgentDescription.contains("alone"), newAgentDescription)
        assertTrue(newAgentDescription.contains("Ville Test Nouvelle"), newAgentDescription)
        assertNull(second["fresh"])
    }

    @Test
    fun `AC2 - the sandbox stays and the kit floor carries bir#190`() {
        assertEquals(true, sandbox["mocked"])
        assertEquals(
            mapOf(
                "partner-central" to "http://localhost:8081",
                "esignature" to "http://localhost:8083",
                "web" to "http://localhost:8082",
            ),
            map(sandbox["urls"]),
        )
        assertEquals(
            listOf("http://localhost:8090", "http://localhost:8026"),
            sandbox["origins"],
        )
        val setUp = map((sandbox["before"] as List<*>).single())
        assertEquals("modules/ndopify-sandbox/sandbox.sh all", setUp["run"])
        assertEquals(true, setUp["background"])
        assertEquals("http://localhost:8082/actuator/health", setUp["ready"])
        assertEquals(900, setUp["timeout"])
        val personas = map(sandbox["personas"])
        assertEquals(
            setOf("new-agent", "rejected-agent", "busy-agent", "contract-party", "visitor"),
            personas.keys,
        )
        listOf("new-agent", "rejected-agent", "busy-agent", "contract-party").forEach { name ->
            val auth = map(map(personas[name])["auth"])
            assertEquals("link", auth["type"], name)
            assertEquals("http://localhost:8090/sandbox/sign-in?persona=$name", auth["url"], name)
        }
        assertEquals(mapOf("type" to "none"), map(map(personas["visitor"])["auth"]))
        assertEquals(listOf("mobile"), sandbox["default_viewports"])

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

    @Test
    fun `AC3 - TEST inherits the base Listing crons and raises the new-search cap`() {
        val base = yaml("application.yml")
        val test = yaml("application-test.yml")
        val prod = yaml("application-prod.yml")
        val qa = yaml("application-qa.yml")

        assertEquals("0 */15 * * * ?", value(base, "ndopify", "listing", "verify", "cron"))
        assertEquals("0 */15 * * * ?", value(base, "ndopify", "listing", "publish", "cron"))
        assertEquals(3, value(base, "ndopify", "mandate", "max-new-searches-per-day"))

        assertNull(value(test, "ndopify", "listing", "verify", "cron"), "TEST overrides the verify cron")
        assertNull(value(test, "ndopify", "listing", "publish", "cron"), "TEST overrides the publish cron")
        assertEquals(200, value(test, "ndopify", "mandate", "max-new-searches-per-day"))

        assertEquals("0 15 */1 * * ?", value(prod, "ndopify", "listing", "verify", "cron"))
        assertEquals("0 0 */1 * * ?", value(prod, "ndopify", "listing", "publish", "cron"))
        assertNull(value(prod, "ndopify", "mandate", "max-new-searches-per-day"))

        assertEquals("-", value(qa, "ndopify", "listing", "verify", "cron"))
        assertEquals("-", value(qa, "ndopify", "listing", "publish", "cron"))
        assertNull(value(qa, "ndopify", "mandate", "max-new-searches-per-day"))
    }

    private fun yaml(name: String): Map<String, Any?> =
        Yaml().load(requireNotNull(javaClass.classLoader.getResource(name)).readText())

    private fun value(map: Map<String, Any?>, vararg keys: String): Any? =
        keys.fold(map as Any?) { current, key -> (current as? Map<*, *>)?.get(key) }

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
