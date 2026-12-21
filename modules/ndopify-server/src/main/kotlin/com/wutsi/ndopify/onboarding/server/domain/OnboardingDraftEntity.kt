package com.wutsi.ndopify.onboarding.server.domain

import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.util.jpa.OptionalPropertyCategoryConverter
import jakarta.persistence.Convert
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Version
import org.hibernate.annotations.TenantId
import java.time.LocalDate
import java.util.Date

/**
 * One agent's in-progress property-onboarding conversation: one active draft per tenant and agent. The answers are
 * temporary; the owner's personal data ([ownerFirstName], [ownerLastName], [ownerEmail], [ownerWhatsapp]) is deleted in
 * the confirmation transaction that creates the mandate and listing, and a draft abandoned beyond the TTL is purged.
 * A skipped, unasked or not-yet-answered furnishing or amenity question stores nothing: [furnitureType] stays null and
 * the amenity booleans stay false. The owner-data deletion rule is unchanged.
 */
@Entity
@Table(name = "T_ONBOARDING_DRAFT")
data class OnboardingDraftEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    // Left unset (null) on construction so Hibernate's TenantIdGeneration can populate it from the current tenant
    @TenantId
    val tenantId: Long? = null,

    val agentId: Long = -1,

    // Optimistic locking: a write based on a stale read fails instead of silently overwriting the change
    @Version
    val version: Long? = null,

    val step: OnboardingStep = OnboardingStep.UNKNOWN,
    val editing: Boolean = false,

    /** The draft's transaction (a draft from before the column reads as [ListingType.RENTAL]). */
    val listingType: ListingType = ListingType.RENTAL,

    /** Whether a transaction change picked from the recap is being walked. */
    val changingTransaction: Boolean = false,

    /** The category the agent chose before the type; null for a draft still before the category question. */
    @Convert(converter = OptionalPropertyCategoryConverter::class)
    val propertyCategory: PropertyCategory? = null,

    val propertyType: PropertyType? = null,
    val cityId: Long? = null,
    val neighborhoodId: Long? = null,
    val rooms: String? = null,
    val bathrooms: Int? = null,
    val area: Int? = null,
    val price: Long? = null,
    val securityDeposit: Int? = null,
    val advanceRent: Int? = null,
    val leaseTerm: Int? = null,
    val availableFrom: LocalDate? = null,

    val ownerFirstName: String? = null,
    val ownerLastName: String? = null,
    val ownerEmail: String? = null,
    val ownerWhatsapp: String? = null,

    /**
     * The furnishing answer: null when the question was skipped, not asked for the type, or not answered yet. Stored
     * by name through the optional `FurnitureTypeConverter` (no explicit `@Convert`).
     */
    val furnitureType: FurnitureType? = null,

    /** Whether the agent ticked *Compteur d'eau*; false when skipped, not asked or unanswered. */
    val waterMeter: Boolean = false,

    /** Whether the agent ticked *Compteur d'eau individuel*; false when skipped, not asked or unanswered. */
    val dedicatedWaterMeter: Boolean = false,

    /** Whether the agent ticked *Citerne*; false when skipped, not asked or unanswered. */
    val waterTank: Boolean = false,

    /** Whether the agent ticked *Forage*; false when skipped, not asked or unanswered. */
    val waterWell: Boolean = false,

    /** Whether the agent ticked *Compteur électrique*; false when skipped, not asked or unanswered. */
    val electricityMeter: Boolean = false,

    /** Whether the agent ticked *Compteur électrique individuel*; false when skipped, not asked or unanswered. */
    val dedicatedElectricityMeter: Boolean = false,

    /** Whether the agent ticked *Groupe électrogène*; false when skipped, not asked or unanswered. */
    val generatorSet: Boolean = false,

    /** Whether the agent ticked *Panneaux solaires*; false when skipped, not asked or unanswered. */
    val solarPanel: Boolean = false,

    /** Whether the agent ticked *Route bitumée*; false when skipped, not asked or unanswered. */
    val roadPaved: Boolean = false,

    /** Whether the agent ticked *Piste accessible en voiture*; false when skipped, not asked or unanswered. */
    val trackAccessibleByCar: Boolean = false,

    /** Whether the agent ticked *Piste accessible à pied seulement*; false when skipped, not asked or unanswered. */
    val trackInaccessibleByCar: Boolean = false,

    val createdAt: Date = Date(),
    val modifiedAt: Date = Date(),

    /**
     * The channel's opaque identifier of the message that acknowledges the current photo batch; written by the
     * channel adapter after the first acknowledgement is sent, handed back on the next photo to update that message
     * in place, cleared when the photo step is left and dropped with the draft. Channel-opaque, never logged.
     */
    val photoAckMessageId: Long? = null,
)
