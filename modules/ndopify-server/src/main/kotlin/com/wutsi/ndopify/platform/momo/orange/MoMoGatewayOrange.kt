package com.wutsi.ndopify.platform.momo.orange

import com.wutsi.ndopify.platform.momo.MoMoError
import com.wutsi.ndopify.platform.momo.MoMoErrorCode
import com.wutsi.ndopify.platform.momo.MoMoException
import com.wutsi.ndopify.platform.momo.MoMoGateway
import com.wutsi.ndopify.platform.momo.model.MoMoKycMatchRequest
import com.wutsi.ndopify.platform.momo.model.MoMoKycMatchResponse

/**
 * Orange Money gateway, prefix-only (#451).
 *
 * Orange Money has no API here: Orange numbers are accepted as Mobile Money accounts (their prefixes are claimed in
 * [getPhoneNumberPrefixes]), but there is no KYC check — [kycMatch] always throws [MoMoException] with
 * `MOBILE_NETWORK_NOT_SUPPORTED`. No constructor parameter, no HTTP client, no `ndopify.mobile-money.orange.*`
 * property, no health indicator.
 */
class MoMoGatewayOrange : MoMoGateway {
    override fun getPhoneNumberPrefixes(countryCode: String): List<String> {
        when (countryCode) {
            "CM" -> return listOf("23769", "237655", "237656", "237657", "237658", "237659")

            else -> throw MoMoException(
                error = MoMoError(code = MoMoErrorCode.UNSUPPORTED_COUNTRY),
                message = "Invalid country code: $countryCode"
            )
        }
    }

    override fun supportsKycMatch(): Boolean = false

    override fun kycMatch(request: MoMoKycMatchRequest): MoMoKycMatchResponse {
        throw MoMoException(
            error = MoMoError(code = MoMoErrorCode.MOBILE_NETWORK_NOT_SUPPORTED),
            message = "Orange Money has no KYC check"
        )
    }
}
