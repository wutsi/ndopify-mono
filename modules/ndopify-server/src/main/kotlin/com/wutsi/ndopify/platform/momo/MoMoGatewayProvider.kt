package com.wutsi.ndopify.platform.momo

import com.google.i18n.phonenumbers.NumberParseException
import com.wutsi.ndopify.platform.util.PhoneNumberUtils
import com.wutsi.ndopify.refdata.dto.MoMoGatewayType

/**
 * Resolves a phone number's gateway: the first gateway of [all] that declares a matching prefix.
 *
 * Because the first match wins, two gateways must never claim overlapping prefixes for the same country — the
 * result would then depend on the gateways' order. Every gateway added to [all] must be added to
 * `MoMoGatewayPrefixesTest`, which rejects an overlap.
 */
class MoMoGatewayProvider(
    private val mtn: MoMoGateway,
    private val orange: MoMoGateway,
) {
    /** `null` when no gateway serves the number, including a number libphonenumber can't parse (no leading `+`). */
    fun getByPhoneNumber(phoneNumber: String): MoMoGateway? {
        val countryCode = try {
            PhoneNumberUtils.extractCountryCode(phoneNumber)
        } catch (_: NumberParseException) {
            return null
        }
        val normalizedPhoneNumber = PhoneNumberUtils.normalize(phoneNumber)
        return all().find { gateway -> supports(normalizedPhoneNumber, countryCode, gateway) }
    }

    private fun supports(normalizedPhoneNumber: String, countryCode: String, gateway: MoMoGateway): Boolean {
        return try {
            gateway
                .getPhoneNumberPrefixes(countryCode)
                .find { prefix -> normalizedPhoneNumber.startsWith(prefix) } != null
        } catch (_: MoMoException) {
            false
        }
    }

    fun get(type: MoMoGatewayType): MoMoGateway? {
        return when (type) {
            MoMoGatewayType.MTN -> mtn
            MoMoGatewayType.ORANGE -> orange
            else -> null
        }
    }

    fun all(): List<MoMoGateway> = listOf(mtn, orange)
}
