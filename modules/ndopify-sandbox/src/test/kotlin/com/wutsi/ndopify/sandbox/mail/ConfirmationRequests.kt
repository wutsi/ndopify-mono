package com.wutsi.ndopify.sandbox.mail

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.CreateMandateRequest
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.sandbox.world.SandboxLocations

/** A visitor's *Trouver un bien* request, as Partner Central posts it. */
object ConfirmationRequests {
    val SEARCH = CreateMandateRequest(
        mandateType = MandateType.SEARCH,
        listingType = ListingType.RENTAL,
        cityId = SandboxLocations.DOUALA,
        neighbourhoodIds = listOf(SandboxLocations.BONANJO),
        price = Money(250_000, "XAF", PeriodicityType.MONTHLY),
        firstName = "Visiteur",
        lastName = "(démo)",
        email = "visiteur@demo.invalid",
        whatsappNumber = "+237699000009",
    )
}
