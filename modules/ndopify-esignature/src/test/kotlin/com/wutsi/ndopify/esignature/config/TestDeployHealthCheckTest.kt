package com.wutsi.ndopify.esignature.config

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * `ndopify-esignature-main`'s `deploy-test` job must check the app answers `GET /actuator/health` with HTTP 200
 * after the Heroku deploy, so a deploy whose app fails to boot can no longer conclude green.
 */
class TestDeployHealthCheckTest {
    private val deployTest = File("../..", ".github/workflows/ndopify-esignature-main.yml")
        .readText()
        .substringAfter("\n    deploy-test:")

    @Test
    fun `AC3 - the TEST deploy fails when the e-signature portal does not boot`() {
        val deployer = deployTest.indexOf("heroku-jvm-application-deployer-4.0.14.jar")
        val check = deployTest.indexOf("wait-for-health.sh")
        assertTrue(deployer >= 0, "the deploy-test job does not run the Heroku deployer")
        assertTrue(check > deployer, "the health check does not run after the Heroku deploy")

        assertTrue(deployTest.contains("HEROKU_APP: ndopify-esignature-test"), "the job does not name the TEST app")
        assertTrue(
            deployTest.contains("heroku apps:info --app \"\$HEROKU_APP\" --json"),
            "the health check does not resolve the app URL from Heroku",
        )
        assertTrue(deployTest.contains("wait-for-health.sh \"\$url/actuator/health\""), "the polled URL is not /actuator/health")
        assertTrue(File("../..", ".github/scripts/wait-for-health.sh").isFile, "the shared wait script is missing")
    }

    private fun healthCheckUrl(webUrl: String): String {
        val script = deployTest.substringAfter("name: Health check")
            .substringAfter("run: |\n")
            .lines()
            .takeWhile { it.isBlank() || it.startsWith("                    ") }
            .joinToString("\n") { it.trimStart() }
        val dir = Files.createTempDirectory("health-check").toFile()
        try {
            val bin = File(dir, "bin").apply { mkdirs() }
            File(bin, "heroku").apply {
                writeText("#!/usr/bin/env bash\nprintf '%s\\n' '{\"app\":{\"web_url\":\"$webUrl\"}}'\n")
                setExecutable(true)
            }
            File(dir, ".github/scripts/wait-for-health.sh").apply {
                parentFile.mkdirs()
                writeText("#!/usr/bin/env bash\nprintf '%s\\n' \"\$1\"\n")
                setExecutable(true)
            }
            val process = ProcessBuilder("bash", "-e", "-c", script)
                .directory(dir)
                .redirectErrorStream(true)
                .apply { environment()["PATH"] = "${bin.absolutePath}:${System.getenv("PATH")}" }
                .start()
            val output = process.inputStream.bufferedReader().readText()
            assertEquals(0, process.waitFor(), output)
            return output.trim()
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `AC3 - the health check polls a single-slash actuator health URL when Heroku returns a trailing slash`() {
        assertEquals(
            "https://ndopify-esignature-test.herokuapp.com/actuator/health",
            healthCheckUrl("https://ndopify-esignature-test.herokuapp.com/"),
        )
    }
}
