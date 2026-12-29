package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.contract.dto.GetLeaseAgreementResponse
import com.wutsi.ndopify.contract.dto.LeaseAgreement
import com.wutsi.ndopify.contract.dto.LeaseAgreementSource
import com.wutsi.ndopify.contract.dto.LeaseChargeBearer
import com.wutsi.ndopify.contract.dto.LeaseParty
import com.wutsi.ndopify.contract.dto.ProofOfIdentityType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.npc.ui.common.PhoneNumbers
import com.wutsi.ndopify.npc.ui.common.ReviewRowView
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.web.core.service.TenantFormatter

/**
 * Builds the *Contrat de bail* section's and the Lease agreement pages' view models from the mandate, the Contract,
 * the source facts and the tenant's formatter. The French labels live here once: the status and party tags, the proof
 * of identity and bearer labels, the automatic-renewal labels and the option lists.
 */
object LeaseAgreementViews {
    val DRAFT_TAG = LeaseTagView("Brouillon", "info")
    val UNSENT_TAG = LeaseTagView("Non envoyé")

    const val RENEWAL_ON = "Activé"
    const val RENEWAL_OFF = "Désactivé"

    const val BACK_MANDATE = "← Mandat"
    const val BACK_AGREEMENT = "← Contrat de bail"
    const val CREATE_TITLE = "Créer le contrat de bail"
    const val EDIT_TITLE = "Modifier le contrat de bail"

    private const val OFFER_ACCEPTED = "Offre acceptée"

    val PROOF_OF_IDENTITY_LABELS: Map<ProofOfIdentityType, String> = linkedMapOf(
        ProofOfIdentityType.NATIONAL_ID to "Carte nationale d'identité",
        ProofOfIdentityType.PASSPORT to "Passeport",
    )

    val BEARER_LABELS: Map<LeaseChargeBearer, String> = linkedMapOf(
        LeaseChargeBearer.OWNER to "Propriétaire",
        LeaseChargeBearer.RENTER to "Locataire",
    )

    val PROOF_TYPE_OPTIONS: List<LeaseOptionView> =
        PROOF_OF_IDENTITY_LABELS.map { LeaseOptionView(it.key.name, it.value) }

    val BEARER_OPTIONS: List<LeaseOptionView> = listOf(
        LeaseOptionView(LeaseChargeBearer.RENTER.name, BEARER_LABELS.getValue(LeaseChargeBearer.RENTER)),
        LeaseOptionView(LeaseChargeBearer.OWNER.name, BEARER_LABELS.getValue(LeaseChargeBearer.OWNER)),
    )

    /**
     * The mandate page's *Contrat de bail* section, or null unless the mandate is a rental listing mandate Under offer
     * and its read succeeded: null leaves the section out of the page altogether.
     */
    fun section(
        mandate: Mandate,
        response: GetLeaseAgreementResponse?,
        formatter: TenantFormatter,
    ): LeaseSectionView? {
        if (response == null ||
            mandate.mandateType != MandateType.LISTING ||
            mandate.listingType != ListingType.RENTAL ||
            mandate.status != MandateStatus.UNDER_OFFER
        ) {
            return null
        }
        val contract = response.contract
        val source = response.source
        return LeaseSectionView(
            id = contract?.id,
            createUrl = "/mandates/${mandate.id}/lease-agreement/new",
            openUrl = contract?.id?.let { "/mandates/${mandate.id}/lease-agreement/$it" },
            tag = contract?.let { DRAFT_TAG },
            number = contract?.number,
            ownerName = source.owner.name,
            ownerTag = contract?.let { UNSENT_TAG },
            renterName = source.renter.name,
            renterTag = contract?.let { UNSENT_TAG },
        )
    }

    /** *Bien*: the property type, its rooms, area and furnishing, joined by " · "; null without any part. */
    fun propertyRow(mandate: Mandate): ReviewRowView? {
        val parts = listOfNotNull(
            MandateLabels.propertyType(mandate.propertyType),
            mandate.rooms?.let { MandateLabels.ROOM_LABELS[it] },
            mandate.area?.let { MandateLabels.formatNumber(it) + " m²" },
            mandate.furnitureType?.let { MandateLabels.FURNITURE_TYPE_LABELS[it] },
        ).map { it.trim() }.filter { it.isNotEmpty() }
        return parts.takeIf { it.isNotEmpty() }?.let { ReviewRowView("Bien", it.joinToString(" · ")) }
    }

    /** *Localisation*: the neighbourhood names then the city, comma-separated; null when unknown. */
    fun locationRow(mandate: Mandate, locations: Map<Long, Location>): ReviewRowView? {
        val names = mandate.neighborhoodIds.mapNotNull { locations[it]?.name } +
            listOfNotNull(locations[mandate.cityId]?.name)
        val value = names.map { it.trim() }.filter { it.isNotEmpty() }.joinToString(", ")
        return value.takeIf { it.isNotEmpty() }?.let { ReviewRowView("Localisation", it) }
    }

    /** *Équipements*: the mandate's checked amenities in form order; null when it has none. */
    fun amenitiesRow(mandate: Mandate): ReviewRowView? =
        Amenity.of(mandate).joinToString(", ") { it.label }
            .takeIf { it.isNotEmpty() }
            ?.let { ReviewRowView("Équipements", it) }

    /**
     * The accepted Offer's terms: *Loyer mensuel* in the tenant's full money format (with " / mois" when monthly),
     * *Avance sur loyer*, *Caution* and *Durée du bail* in months, then *Offre acceptée*; a null figure or a blank
     * Offer number leaves its row out.
     */
    fun offerTermRows(source: LeaseAgreementSource, formatter: TenantFormatter): List<ReviewRowView> = listOfNotNull(
        source.rent.amount.takeIf { it > 0 }?.let { amount ->
            val money = formatter.money(amount, source.rent.currency)
            ReviewRowView(
                "Loyer mensuel",
                if (source.rent.periodicity == PeriodicityType.MONTHLY) "$money / mois" else money,
            )
        },
        source.advanceRent?.let { ReviewRowView("Avance sur loyer", "$it mois") },
        source.securityDeposit?.let { ReviewRowView("Caution", "$it mois") },
        source.leaseTerm?.let { ReviewRowView("Durée du bail", "$it mois") },
        source.offerNumber.trim().takeIf { it.isNotEmpty() }
            ?.let { ReviewRowView(OFFER_ACCEPTED, "Offre n° $it") },
    )

    /** The Property's and the two parties' read-only fact rows for the form's *Le bien et les parties*. */
    fun propertyFacts(
        mandate: Mandate,
        source: LeaseAgreementSource,
        locations: Map<Long, Location>,
    ): LeasePropertyFacts = LeasePropertyFacts(
        property = propertyRow(mandate),
        location = locationRow(mandate, locations),
        amenities = amenitiesRow(mandate),
        owner = source.owner.name.trim().takeIf { it.isNotEmpty() }
            ?.let { ReviewRowView("Propriétaire", it) },
        renter = source.renter.name.trim().takeIf { it.isNotEmpty() }
            ?.let { ReviewRowView("Locataire", it) },
    )

    /** The create ([leaseId] null) or edit form view, with the answers, errors and form-level message as rendered. */
    fun formView(
        mandate: Mandate,
        source: LeaseAgreementSource,
        form: LeaseAgreementForm,
        errors: Map<String, String>,
        formError: String?,
        formErrorStyle: String,
        leaseId: String?,
        locations: Map<Long, Location>,
        formatter: TenantFormatter,
    ): LeaseAgreementFormView {
        val edit = leaseId != null
        val base = "/mandates/${mandate.id}/lease-agreement"
        val backUrl = if (edit) "$base/$leaseId" else "/mandates/${mandate.id}"
        return LeaseAgreementFormView(
            title = if (edit) EDIT_TITLE else CREATE_TITLE,
            backUrl = backUrl,
            backLabel = if (edit) BACK_AGREEMENT else BACK_MANDATE,
            actionUrl = if (edit) "$base/$leaseId" else base,
            cancelUrl = backUrl,
            facts = propertyFacts(mandate, source, locations),
            agent = agentView(source.agent),
            offerTerms = offerTermRows(source, formatter),
            form = form,
            errors = errors,
            formError = formError,
            formErrorStyle = formErrorStyle,
            proofTypes = PROOF_TYPE_OPTIONS,
            bearers = BEARER_OPTIONS,
            edit = edit,
        )
    }

    /**
     * The draft Lease agreement page: its number, the accepted Offer's number, *Les parties* with their proof of
     * identity when entered, and *Conditions du bail*. A blank optional value leaves its row or proof part out; the
     * renewal row carries the tag's tone.
     */
    fun agreementView(
        mandate: Mandate,
        contract: Contract,
        source: LeaseAgreementSource,
        locations: Map<Long, Location>,
        formatter: TenantFormatter,
    ): LeaseAgreementView {
        val agreement = contract.leaseAgreement ?: LeaseAgreement()
        val property = LeasePropertyFacts(
            property = propertyRow(mandate),
            location = locationRow(mandate, locations),
            amenities = amenitiesRow(mandate),
        )
        val terms = buildList {
            addAll(property.propertyRows)
            offerTermRows(source, formatter).filterNot { it.label == OFFER_ACCEPTED }.forEach(::add)
            agreement.leaseStartDate?.let {
                add(ReviewRowView("Date de début du bail", formatter.date(it)))
            }
            agreement.permittedUse?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { add(ReviewRowView("Usage autorisé", it)) }
            agreement.restrictions?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { add(ReviewRowView("Restrictions", it)) }
            add(ReviewRowView("Taxes et droits d'enregistrement", bearerLabel("taxesBearer", agreement.taxesBearer)))
            add(
                ReviewRowView(
                    "Entretien courant et petites réparations",
                    bearerLabel("upkeepBearer", agreement.upkeepBearer),
                ),
            )
            add(ReviewRowView("Gros travaux de structure", bearerLabel("structureBearer", agreement.structureBearer)))
            add(ReviewRowView("Transformations", bearerLabel("alterationsBearer", agreement.alterationsBearer)))
            add(ReviewRowView("Énergies et charges", bearerLabel("utilitiesBearer", agreement.utilitiesBearer)))
            agreement.specialConditions?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { add(ReviewRowView("Conditions particulières", it, multiline = true)) }
        }
        return LeaseAgreementView(
            mandateId = mandate.id,
            leaseId = contract.id,
            backUrl = "/mandates/${mandate.id}",
            editUrl = "/mandates/${mandate.id}/lease-agreement/${contract.id}/edit",
            tag = DRAFT_TAG,
            number = contract.number,
            offerNumber = source.offerNumber.trim().takeIf { it.isNotEmpty() },
            owner = partyRow(source.owner, agreement.ownerIdType, agreement.ownerIdNumber),
            renter = partyRow(source.renter, agreement.renterIdType, agreement.renterIdNumber),
            agent = agentView(source.agent),
            terms = terms,
            renewal = if (contract.autoRenewal) RENEWAL_ON else RENEWAL_OFF,
            renewalStyle = if (contract.autoRenewal) "success" else "",
        )
    }

    private fun bearerLabel(field: String, value: LeaseChargeBearer?): String =
        BEARER_LABELS[LeaseAgreementRules.bearer(field, value)].orEmpty()

    private fun partyRow(party: LeaseParty, type: ProofOfIdentityType?, number: String?): LeasePartyRowView {
        val phone = party.phoneNumber?.trim()?.takeIf { it.isNotEmpty() }
        return LeasePartyRowView(
            name = party.name,
            tag = UNSENT_TAG,
            phone = phone?.let { PhoneNumbers.display(it) },
            phoneHref = phone,
            proofType = type?.let { PROOF_OF_IDENTITY_LABELS[it] },
            proofNumber = number?.trim()?.takeIf { it.isNotEmpty() },
        )
    }

    private fun agentView(party: LeaseParty): LeaseAgentView {
        val phone = party.phoneNumber?.trim()?.takeIf { it.isNotEmpty() }
        return LeaseAgentView(
            name = party.name,
            phone = phone?.let { PhoneNumbers.display(it) },
            phoneHref = phone,
            email = party.email.trim().takeIf { it.isNotEmpty() },
        )
    }
}
