package com.wutsi.ndopify.config.platform

import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.resttestclient.TestRestTemplate
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.HttpStatus
import org.springframework.test.context.ActiveProfiles
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
@ActiveProfiles("qa")
class StorageServletLocalRouteTest {
    @Autowired
    private lateinit var rest: TestRestTemplate

    @Value("\${ndopify.storage.local.directory}")
    private lateinit var directory: String

    @Test
    fun `local storage - the file is served without a token`() {
        val file = File(directory, "route-test.txt").apply {
            parentFile.mkdirs()
            writeText("served")
        }
        try {
            val response = rest.getForEntity("/storage/route-test.txt", String::class.java)

            assertEquals(HttpStatus.OK, response.statusCode)
            assertEquals("served", response.body)
        } finally {
            file.delete()
        }
    }
}
