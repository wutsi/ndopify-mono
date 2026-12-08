package com.wutsi.ndopify.security.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.refdata.dto.AuthType
import com.wutsi.ndopify.refdata.dto.RoleCode
import com.wutsi.ndopify.security.dto.ApiKeyScope
import com.wutsi.ndopify.security.dto.AuthenticateRequest
import com.wutsi.ndopify.security.dto.AuthenticateResponse
import com.wutsi.ndopify.security.dto.CreateApiKeyRequest
import com.wutsi.ndopify.security.dto.CreateApiKeyResponse
import com.wutsi.ndopify.security.server.service.AccessTokenService
import com.wutsi.ndopify.security.server.service.UserService
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.core.io.ClassPathResource
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.init.ScriptUtils
import org.springframework.test.context.jdbc.Sql
import javax.sql.DataSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Sql(
    value = [
        "/db/test/clean.sql",
        "/db/test/security/OperatorAdminSeed.sql",
        "/db/migration/seed/V40_1__operator-admin.sql",
    ],
)
class OperatorAdminSeedEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired private lateinit var tokenService: AccessTokenService

    @Autowired private lateinit var userService: UserService

    @Autowired private lateinit var jdbc: JdbcTemplate

    @Autowired private lateinit var dataSource: DataSource

    private fun request(secret: String) = AuthenticateRequest(
        email = "admin@ndopify.com",
        applicationCode = ApplicationCode.ADMIN_CONSOLE,
        authType = AuthType.PASSWORD,
        secret = secret,
    )

    /** Anonymous, as the CLI signs in. */
    private fun signIn(secret: String = "admin"): ResponseEntity<AuthenticateResponse> {
        anonymousUser = true
        return try {
            rest.postForEntity("/v1/auth", request(secret), AuthenticateResponse::class.java)
        } finally {
            anonymousUser = false
        }
    }

    private fun userId(): Long =
        jdbc.queryForObject("SELECT id FROM T_USER WHERE email = 'admin@ndopify.com'", Long::class.java)!!

    @Test
    fun `the seeded admin signs in`() {
        val response = signIn()

        assertEquals(HttpStatus.OK, response.statusCode)
        val principal = tokenService.decode(response.body!!.accessToken)
        assertEquals("admin@ndopify.com", userService.findById(principal.getUserId()).email)
        assertEquals(TENANT_ID, principal.getTenantId())
        assertEquals(ApplicationCode.ADMIN_CONSOLE, principal.getApplication())
        assertEquals(listOf(RoleCode.ADMIN), principal.getRoles().toList())
        assertNull(principal.getPartyId())
    }

    @Test
    fun `the seeded admin mints a read-only key`() {
        val token = signIn().body!!.accessToken

        val response = `as`(token) {
            rest.postForEntity(
                "/v1/api-keys",
                CreateApiKeyRequest(label = "operator", scope = ApiKeyScope.READ_ONLY),
                CreateApiKeyResponse::class.java,
            )
        }

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(1L, response.body!!.key.tenantId)
        assertTrue(response.body!!.apiKey.matches(Regex("""ndk_1\.[A-Za-z0-9_-]{43}""")))
    }

    @Test
    fun `another password is refused`() {
        anonymousUser = true
        val response = try {
            rest.postForEntity("/v1/auth", request("wrong"), ErrorResponse::class.java)
        } finally {
            anonymousUser = false
        }

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.AUTH_INVALID_CREDENTIALS, response.body?.error?.code)
    }

    @Test
    fun `re-applying the seed keeps one account and the rotated password`() {
        val adminId = userId()
        jdbc.update("UPDATE T_AUTH_FACTOR SET data = 'rotated' WHERE user_id = ? AND auth_type = 'PASSWORD'", adminId)

        dataSource.connection.use { connection ->
            ScriptUtils.executeSqlScript(connection, ClassPathResource("db/migration/seed/V40_1__operator-admin.sql"))
        }

        assertEquals(
            1,
            jdbc.queryForObject("SELECT COUNT(*) FROM T_USER WHERE email = 'admin@ndopify.com'", Int::class.java),
        )
        assertEquals(
            "rotated",
            jdbc.queryForObject(
                "SELECT data FROM T_AUTH_FACTOR WHERE user_id = ? AND auth_type = 'PASSWORD'",
                String::class.java,
                adminId,
            ),
        )
        // The seed did not restore the bootstrap password: the rotated hash stays, and `admin` no longer matches it
        anonymousUser = true
        val refused = try {
            rest.postForEntity("/v1/auth", request("admin"), ErrorResponse::class.java)
        } finally {
            anonymousUser = false
        }
        assertEquals(HttpStatus.CONFLICT, refused.statusCode)
        assertEquals(ErrorCode.AUTH_INVALID_CREDENTIALS, refused.body?.error?.code)
    }
}
