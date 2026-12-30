package com.wutsi.ndopify.security.server.endpoint

import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The Python QA helpers (`scripts/qa_common.py`) behaviour that needs no server. */
class QaCommonScriptTest {
    @Test
    fun `accept_match tolerates a match auto-proposed between its read and propose`() {
        val code = """
            import sys
            sys.path.insert(0, "../../scripts")
            import qa_common

            qa_common.POLL_INTERVAL_SECONDS = 0
            calls = []
            state = {"status": "ACTIVE"}

            def fake_api(base_url, method, path, token=None, body=None, timeout=15):
                calls.append((method, path))
                if method == "GET" and path.startswith("/v1/matches?"):
                    return {"matches": [{"id": 61, "listingId": 1013, "status": state["status"]}]}
                if method == "POST" and path == "/v1/matches/61/propose":
                    state["status"] = "PROPOSED"
                    raise qa_common.ApiError(409, "urn:wutsi:ndopify:error:match:not-active")
                if method == "POST" and path == "/v1/matches/61/accept":
                    state["status"] = "ACCEPTED"
                    return None
                if method == "GET" and path == "/v1/matches/61":
                    return {"match": {"id": 61, "status": state["status"]}}
                raise AssertionError("unexpected call: %s %s" % (method, path))

            qa_common.api = fake_api
            match_id = qa_common.accept_match(
                "http://example.invalid",
                {"busy-agent": ("agent-token", 1401)},
                "buyer-token",
                930,
                1013,
            )
            assert match_id == 61, match_id
            assert ("POST", "/v1/matches/61/accept") in calls, calls
            print("OK")
        """.trimIndent()
        val process = ProcessBuilder("python3", "-c", code)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        assertTrue(process.waitFor(60, TimeUnit.SECONDS), "the python check timed out")
        assertEquals(0, process.exitValue(), output)
        assertTrue(output.contains("OK"), output)
    }
}
