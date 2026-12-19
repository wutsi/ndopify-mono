package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.demo.world.DemoMandates
import org.springframework.core.io.ClassPathResource
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RestController

/**
 * The purchase contract's content, `GET /demo/contracts/{name}`: the synthetic French mandate committed under
 * `static/demo/contracts/`, and nothing else (`404` for any other name). It stands for the file storage a real
 * contract's `contentUrl` points at: the e-signature portal downloads it without a token, so the route is public
 * (`DemoAuthenticationFilter`), and hashes its bytes, which are the ones [DemoMandates.contractContentHash] is of.
 */
@RestController
class DemoContractContentEndpoints {
    @GetMapping("/demo/contracts/{name}")
    fun content(@PathVariable name: String): ResponseEntity<ByteArray> {
        if (name != DemoMandates.CONTRACT_CONTENT_FILE) return ResponseEntity.notFound().build()
        return ResponseEntity.ok()
            .contentType(MediaType("text", "html", Charsets.UTF_8))
            .body(ClassPathResource(DemoMandates.CONTRACT_CONTENT_PATH).contentAsByteArray)
    }
}
