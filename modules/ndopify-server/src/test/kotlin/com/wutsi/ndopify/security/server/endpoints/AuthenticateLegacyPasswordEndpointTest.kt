package com.wutsi.ndopify.security.server.endpoints

import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.refdata.dto.AuthType
import com.wutsi.ndopify.security.dto.AuthenticateRequest
import com.wutsi.ndopify.security.dto.AuthenticateResponse
import com.wutsi.ndopify.security.server.service.AuthFactorService
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A password row written before #359 (salted MD5) still signs in once, and is re-hashed to BCrypt. */
@Sql(value = ["/db/test/clean.sql", "/db/test/security/AuthenticateLegacyPasswordEndpoint.sql"])
class AuthenticateLegacyPasswordEndpointTest : TenantAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var authFactorService: AuthFactorService

    @Test
    fun `a legacy md5 password verifies once and is re-hashed`() {
        val before = authFactorService.findById(1L)
        assertFalse(before.data.startsWith("\$2")) // the fixture really is an MD5 value

        val response = login("secret")
        assertEquals(HttpStatus.OK, response.statusCode)

        val after = authFactorService.findById(1L)
        assertTrue(after.data.startsWith("\$2"))
        assertNull(after.salt)
        assertNotNull(after.lastLoggedInAt)
    }

    @Test
    fun `the re-hashed password still signs in`() {
        assertEquals(HttpStatus.OK, login("secret").statusCode)
        assertEquals(HttpStatus.OK, login("secret").statusCode)
    }

    private fun login(secret: String) = rest.postForEntity(
        "/v1/auth",
        AuthenticateRequest(
            email = "legacy-password@gmail.com",
            secret = secret,
            applicationCode = ApplicationCode.PUBLIC_PORTAL,
            authType = AuthType.PASSWORD,
        ),
        AuthenticateResponse::class.java,
    )
}
