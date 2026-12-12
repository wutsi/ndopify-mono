package com.wutsi.ndopify.party.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.party.dto.GetKycCaseResponse
import com.wutsi.ndopify.party.dto.IdentificationType
import com.wutsi.ndopify.party.dto.KycImageType
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.party.dto.KycVerificationType
import com.wutsi.ndopify.party.server.dao.KycCaseRepository
import com.wutsi.ndopify.refdata.dto.RoleCode
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.test.context.jdbc.Sql
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@Sql(value = ["/db/test/clean.sql", "/db/test/party/GetKycCaseEndpoint.sql"])
class GetKycCaseEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    private var admin = false

    override val roles: Array<String>
        get() = if (admin) arrayOf(RoleCode.ADMIN) else arrayOf("ROLE_USER")

    @Autowired
    private lateinit var dao: KycCaseRepository

    @Autowired
    private lateinit var transactionManager: PlatformTransactionManager

    @Test
    fun `a loaded case with its verifications and images prints the class and id only`() {
        // One transaction, one session: the lazy collections and their case back-reference resolve to the same instance
        TransactionTemplate(transactionManager).executeWithoutResult {
            val case = dao.findById("kyc-case-100").get()
            assertEquals(2, case.verifications.size) // Loads both collections in this transaction: the graph is cyclic
            assertEquals(3, case.images.size)

            assertEquals("KycCaseEntity(id=kyc-case-100)", case.toString())
            assertEquals(
                listOf("KycVerificationEntity(id=verification-100)", "KycVerificationEntity(id=verification-200)"),
                case.verifications.map { verification -> verification.toString() }.sorted(),
            )
            assertEquals(
                listOf(
                    "KycImageEntity(id=kyc-image-100-back)",
                    "KycImageEntity(id=kyc-image-100-front)",
                    "KycImageEntity(id=kyc-image-100-selfie)",
                ),
                case.images.map { image -> image.toString() }.sorted(),
            )
            case.verifications.forEach { verification ->
                assertEquals("KycCaseEntity(id=kyc-case-100)", verification.case.toString())
            }
            case.images.forEach { image ->
                assertEquals("KycCaseEntity(id=kyc-case-100)", image.kycCase.toString())
            }
        }
    }

    @Test
    fun `with payment method`() {
        val response = rest.getForEntity("/v1/kyc/cases/kyc-case-100", GetKycCaseResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)

        val case = response.body!!.case
        assertEquals("kyc-case-100", case.id)
        assertEquals(100L, case.partyId)
        assertEquals(80, case.score)
        assertEquals(KycStatus.VERIFIED, case.status)
        assertNull(case.errorCode)

        val verifications = case.verifications
        assertEquals(2, verifications.size)
        assertEquals(
            setOf(KycVerificationType.IDENTIFICATION, KycVerificationType.PAYMENT_METHOD),
            verifications.map { it.type }.toSet(),
        )
        verifications.forEach { verification ->
            assertEquals("kyc-case-100", verification.kycCaseId)
            assertEquals(KycStatus.VERIFIED, verification.status)
        }

        val images = case.images.sortedBy { it.imageType }
        assertEquals(
            listOf(KycImageType.FRONT, KycImageType.BACK, KycImageType.SELFIE),
            images.map { it.imageType },
        )
        assertEquals(
            listOf("kyc-image-100-front", "kyc-image-100-back", "kyc-image-100-selfie"),
            images.map { it.id },
        )
        images.forEach { image ->
            assertEquals("kyc-case-100", image.caseId)
            assertEquals(IdentificationType.NATIONAL_ID, image.identificationType)
        }
    }

    @Test
    fun `without payment method`() {
        val response = rest.getForEntity("/v1/kyc/cases/kyc-case-200", GetKycCaseResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)

        val case = response.body!!.case
        assertEquals("kyc-case-200", case.id)
        assertEquals(100L, case.partyId)
        assertNull(case.score)
        assertEquals(KycStatus.PENDING_VERIFICATION, case.status)
        assertEquals(0, case.verifications.size)
        assertEquals(0, case.images.size)
    }

    @Test
    fun `case not found`() {
        val response = rest.getForEntity("/v1/kyc/cases/unknown-id", ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.KYC_CASE_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `case from another tenant is not found`() {
        val response = rest.getForEntity("/v1/kyc/cases/kyc-case-900", ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.KYC_CASE_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `another party's case - forbidden`() {
        val response = rest.getForEntity("/v1/kyc/cases/kyc-case-201", ErrorResponse::class.java)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.HTTP_ACCESS_DENIED, response.body?.error?.code)
    }

    @Test
    fun `admin reads another party's case`() {
        admin = true
        val response = rest.getForEntity("/v1/kyc/cases/kyc-case-201", GetKycCaseResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(200L, response.body!!.case.partyId)
    }

    @Test
    fun `caller without a party - forbidden`() {
        userId = 12L
        val response = rest.getForEntity("/v1/kyc/cases/kyc-case-100", ErrorResponse::class.java)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.HTTP_ACCESS_DENIED, response.body?.error?.code)
    }
}
