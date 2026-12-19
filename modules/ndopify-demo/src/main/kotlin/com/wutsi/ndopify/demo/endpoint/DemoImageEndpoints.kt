package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.demo.world.DemoListings
import org.springframework.core.io.ClassPathResource
import org.springframework.http.CacheControl
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RestController
import java.util.concurrent.TimeUnit

/**
 * The listings' photos, `GET /demo/images/{name}`: the generated pictures committed under `static/demo/images/`, and
 * nothing else (`404` for any other name). The browser loads them without a token, so the route is public
 * (`DemoAuthenticationFilter`). It is a controller and not Spring's static resources, which stay off
 * (`spring.web.resources.add-mappings: false`) so that every path the mock does not serve stays a `501`.
 */
@RestController
class DemoImageEndpoints {
    @GetMapping("/demo/images/{name}")
    fun image(@PathVariable name: String): ResponseEntity<ByteArray> {
        if (name !in DemoListings.IMAGE_FILES) return ResponseEntity.notFound().build()
        return ResponseEntity.ok()
            .contentType(MediaType.IMAGE_JPEG)
            .cacheControl(CacheControl.maxAge(1, TimeUnit.HOURS))
            .body(ClassPathResource("static/demo/images/$name").contentAsByteArray)
    }
}
