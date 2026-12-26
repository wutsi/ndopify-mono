package com.wutsi.ndopify.sandbox.mail

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.CreateMandateRequest
import com.wutsi.ndopify.mandate.dto.MandateConfirmation
import com.wutsi.ndopify.mandate.dto.MandateConfirmationState
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.sandbox.endpoint.MandateEndpoints
import com.wutsi.ndopify.sandbox.world.SandboxLocations
import java.util.Base64

/**
 * The confirmation link's token. The mock keeps no write, so the token carries the request itself, for the page that
 * recaps it; anyone can read or write one, and it proves nothing. The address it holds is the masked one.
 */
object ConfirmationToken {
    private const val SEPARATOR = "|"
    private const val FIELDS = 8

    fun issue(request: CreateMandateRequest, maskedEmail: String): String {
        val fields = listOf(
            request.mandateType,
            request.listingType,
            request.cityId,
            request.neighbourhoodIds.firstOrNull() ?: "",
            request.price.amount,
            request.price.currency,
            request.price.periodicity,
            maskedEmail, // Last: the only field that can hold the separator
        )
        return Base64.getUrlEncoder().withoutPadding().encodeToString(fields.joinToString(SEPARATOR).toByteArray())
    }

    /** The request [token] carries, always still to confirm since nothing is kept, or null when [issue] did not write it. */
    fun read(token: String): MandateConfirmation? =
        try {
            String(Base64.getUrlDecoder().decode(token))
                .split(SEPARATOR, limit = FIELDS)
                .takeIf { it.size == FIELDS }
                ?.let { confirmation(it) }
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun confirmation(fields: List<String>) = MandateConfirmation(
        mandateId = MandateEndpoints.CREATED_MANDATE_ID,
        state = MandateConfirmationState.READY,
        mandateType = MandateType.valueOf(fields[0]),
        listingType = ListingType.valueOf(fields[1]),
        cityName = placeName(fields[2].toLong()),
        neighborhoodName = fields[3].takeIf { it.isNotEmpty() }?.let { placeName(it.toLong()) },
        price = Money(fields[4].toLong(), fields[5], PeriodicityType.valueOf(fields[6])),
        maskedEmail = fields[7],
        ttlHours = MandateEndpoints.CONFIRMATION_TTL_HOURS,
    )

    private fun placeName(id: Long): String? = SandboxLocations.all.find { it.id == id }?.name
}
