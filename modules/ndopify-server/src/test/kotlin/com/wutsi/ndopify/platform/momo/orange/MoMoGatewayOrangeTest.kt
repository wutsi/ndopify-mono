package com.wutsi.ndopify.platform.momo.orange

import com.wutsi.ndopify.platform.momo.MoMoErrorCode
import com.wutsi.ndopify.platform.momo.MoMoException
import com.wutsi.ndopify.platform.momo.model.MoMoKycMatchRequest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class MoMoGatewayOrangeTest {
    private val gateway = MoMoGatewayOrange()

    @Test
    fun `get phone number prefixes`() {
        assertEquals(
            listOf("23769", "237655", "237656", "237657", "237658", "237659"),
            gateway.getPhoneNumberPrefixes("CM"),
        )
    }

    @Test
    fun `unsupported country`() {
        val exception = assertFailsWith<MoMoException> { gateway.getPhoneNumberPrefixes("SN") }
        assertEquals(MoMoErrorCode.UNSUPPORTED_COUNTRY, exception.error.code)
    }

    @Test
    fun `does not support kyc match`() {
        assertFalse(MoMoGatewayOrange().supportsKycMatch())
    }

    @Test
    fun `kyc match is not supported`() {
        val exception = assertFailsWith<MoMoException> {
            gateway.kycMatch(MoMoKycMatchRequest("+237699123456", "Ray Sponsible", "CM"))
        }
        assertEquals(MoMoErrorCode.MOBILE_NETWORK_NOT_SUPPORTED, exception.error.code)
    }
}
