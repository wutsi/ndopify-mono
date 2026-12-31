package com.wutsi.ndopify.mandate.dto

import com.wutsi.ndopify.listing.dto.ContactPeriodType
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.MovingPeriod
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.refdata.dto.Money
import java.time.LocalDate
import java.util.Date

data class Mandate(
    val id: Long = -1,
    val customerId: Long = -1,
    val agentId: Long? = null,
    val contractId: String? = null,

    /** The mandate's own per-visit fee, paid to its agent at each visit; 0 = none. */
    val visitFee: Money = Money(),

    /** The listing the visitor asked about, when the mandate comes from its public page; null otherwise. */
    val originListingId: Long? = null,

    val propertyCategory: PropertyCategory = PropertyCategory.UNKNOWN,
    val status: MandateStatus = MandateStatus.UNKNOWN,
    val mandateType: MandateType = MandateType.UNKNOWN,
    val listingType: ListingType = ListingType.UNKNOWN,

    /** How the buyer declares they will pay; null for a rental. */
    val financingType: FinancingType? = null,

    /** The land documents a buyer requires; optional, land purchases only, empty otherwise. */
    val titleDocuments: List<TitleDocumentType> = emptyList(),

    /** The documents of ownership the seller declares; optional, a land sale only, empty otherwise. */
    val ownershipDocuments: List<TitleDocumentType> = emptyList(),

    val cityId: Long = -1,
    val neighborhoodIds: List<Long> = emptyList(),

    val propertyType: PropertyType? = null,
    val furnitureType: FurnitureType? = null,
    val rooms: String? = null,
    val parkings: String? = null,
    val area: Int? = null,

    /** The building's storeys (worded "étages"); a building sale only. */
    val levels: Int? = null,

    /** The building's dwellings/units; a building sale only. */
    val units: Int? = null,

    val waterMeter: Boolean = false,
    val dedicatedWaterMeter: Boolean = false,
    val waterTank: Boolean = false,
    val waterWell: Boolean = false,

    val electricityMeter: Boolean = false,
    val dedicatedElectricityMeter: Boolean = false,
    val generatorSet: Boolean = false,
    val solarPanel: Boolean = false,

    val roadPaved: Boolean = false,
    val trackAccessibleByCar: Boolean = false,
    val trackInaccessibleByCar: Boolean = false,

    val securedFenced: Boolean = false,
    val securityGuard: Boolean = false,
    val videoSurveillance: Boolean = false,

    val price: Money = Money(),
    val securityDeposit: Int? = null,
    val advanceRent: Int? = null,
    val leaseTerm: Int? = null,
    val noticePeriod: Int? = null,
    val movingPeriod: MovingPeriod = MovingPeriod.UNKNOWN,
    val availableFrom: LocalDate? = null,

    val preferredContactPeriod: ContactPeriodType? = null,

    /**
     * The customer's nationality, an ISO 3166-1 alpha-2 code ("CM"); null when not given, and null for an agent only
     * offered the mandate.
     */
    val nationality: String? = null,

    /**
     * True when the customer's nationality is known and isn't the tenant's country; derived by the server, never
     * stored.
     */
    val expat: Boolean = false,

    val comments: String? = null,

    val createdAt: Date = Date(),
    val modifiedAt: Date = Date(),
    val approvedAt: Date? = null,
    val closedAt: Date? = null,

    val age: Int? = null, // Age in days - age on the market from Approval to Closing.
    val finalPrice: Long? = null,

    /**
     * The offer this mandate closed on (#520): the deal's record, its price being [finalPrice]. Null for a mandate
     * closed before offers recorded it (a legacy close) and for an open mandate; its number and the two approval dates
     * are read from the offer, never copied here.
     */
    val dealOfferId: Long? = null,

    /** @deprecated A legacy close's match; never written after #520. Read for old rows only, removed in a later release. */
    @Deprecated("The deal is recorded by dealOfferId; kept for legacy rows until a later release")
    val dealMatchId: Long? = null, // The ACCEPTED match this mandate was closed on, when a deal was recorded

    /** @deprecated A legacy close's outside deal; never written after #520. Read for old rows only, removed in a later release. */
    @Deprecated("The deal is recorded by dealOfferId; kept for legacy rows until a later release")
    val dealOutside: Boolean = false, // Closed with no match (a property/client outside the agent's parties)

    /**
     * The Earned commission recorded for a CLOSED Mandate at its Closing (#941, PRD-009 §5.1), read by its Agent
     * (#942); null when the Mandate is not closed, recorded none (closed before the record existed, or its contract
     * states no rate), or the caller may not read the Agent's earnings (its Customer, the agent it's only offered to).
     */
    val earnedCommission: EarnedCommission? = null,
    val cancellationCode: MandateCancellationCode? = null,
    val cancellationReason: String? = null,

    val version: Long = 0, // Sent back in UpdateMandateRequest.version
)
