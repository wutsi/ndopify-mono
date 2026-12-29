package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.sandbox.world.SandboxMandates
import org.springframework.core.io.ClassPathResource
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RestController

/**
 * The contracts' content, `GET /sandbox/contracts/{name}`: the synthetic French documents committed under
 * `static/sandbox/contracts/` — the purchase mandate and the new lease agreements' texts, with the signed lease's
 * PDF copy — and nothing else (`404` for any other name). It stands for the file storage a real contract's
 * `contentUrl` / `signedContentUrl` points at: the e-signature portal downloads them without a token, so the route is
 * public (`SandboxAuthenticationFilter`), and hashes their bytes, which are the ones [SandboxMandates.contentHash] is
 * of.
 */
@RestController
class SandboxContractContentEndpoints {
    companion object {
        private val NAMES: Set<String> =
            setOf(SandboxMandates.CONTRACT_CONTENT_FILE) + SandboxMandates.LEASE_CONTENT_FILES
    }

    @GetMapping("/sandbox/contracts/{name}")
    fun content(@PathVariable name: String): ResponseEntity<ByteArray> {
        if (name !in NAMES) return ResponseEntity.notFound().build()
        val mediaType = if (name.endsWith(".pdf")) {
            MediaType.APPLICATION_PDF
        } else {
            MediaType("text", "html", Charsets.UTF_8)
        }
        return ResponseEntity.ok()
            .contentType(mediaType)
            .body(ClassPathResource("static/sandbox/contracts/$name").contentAsByteArray)
    }
}
