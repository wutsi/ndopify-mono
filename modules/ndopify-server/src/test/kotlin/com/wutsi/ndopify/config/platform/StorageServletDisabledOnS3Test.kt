package com.wutsi.ndopify.config.platform

import com.wutsi.ndopify.platform.storage.local.StorageServletLocal
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.resttestclient.TestRestTemplate
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.web.servlet.ServletRegistrationBean
import org.springframework.context.ApplicationContext
import org.springframework.http.HttpStatus
import org.springframework.test.context.ActiveProfiles
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = ["ndopify.storage.default-type=s3"],
)
@AutoConfigureTestRestTemplate
@ActiveProfiles("qa")
class StorageServletDisabledOnS3Test {
    @Autowired
    private lateinit var rest: TestRestTemplate

    @Autowired
    private lateinit var context: ApplicationContext

    @Test
    fun `no local file is served`() {
        val response = rest.getForEntity("/storage/route-test.txt", String::class.java)

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
    }

    @Test
    fun `no storage servlet is registered`() {
        assertTrue(
            context.getBeansOfType(ServletRegistrationBean::class.java).values
                .none { it.servlet is StorageServletLocal },
        )
    }
}
