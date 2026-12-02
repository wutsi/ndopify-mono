package com.wutsi.ndopify.platform.momo

import com.wutsi.ndopify.platform.momo.model.MoMoKycMatchRequest
import com.wutsi.ndopify.platform.momo.model.MoMoKycMatchResponse

interface MoMoGateway {
    /**
     * The phone-number prefixes this gateway handles in [countryCode], or throws [MoMoException] with
     * `UNSUPPORTED_COUNTRY` when it doesn't operate there.
     *
     * A prefix is the country calling code followed by the national prefix, digits only, without a leading `+`
     * (`23767`, not `+23767`). No prefix may start with another prefix of any gateway for the same country: a
     * number must match exactly one gateway, never depend on the gateway order of `MoMoGatewayProvider.all()`.
     * `MoMoGatewayPrefixesTest` enforces it.
     */
    fun getPhoneNumberPrefixes(countryCode: String): List<String>

    /**
     * Whether this gateway can check a number's holder against the operator ([kycMatch]). `false` means the operator
     * has no KYC check: the Mobile Money KYC verifier records no verification for its numbers, and those numbers
     * stay `PENDING_VERIFICATION`.
     */
    fun supportsKycMatch(): Boolean

    @Throws(MoMoException::class)
    fun kycMatch(request: MoMoKycMatchRequest): MoMoKycMatchResponse
}
