package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.npc.ui.common.ReviewRowView

/** A Lease agreement page's status pill: its French label and its `status-tag--<tone>` tone (empty when untinted). */
data class LeaseTagView(val label: String, val style: String = "")

/** One option of the form's selects: the enum's name posted and its French label. */
data class LeaseOptionView(val value: String, val label: String)

/** One outcome flash of the Lease agreement page: its key, its French wording and its alert tone. */
data class LeaseFlashView(val outcome: String, val text: String, val style: String)

/**
 * The read-only facts the form's *Le bien et les parties* shows: the Property's rows (*Bien*, *Localisation*,
 * *Équipements*) and the Owner's and Renter's names, each omitted when unknown.
 */
data class LeasePropertyFacts(
    val property: ReviewRowView? = null,
    val location: ReviewRowView? = null,
    val amenities: ReviewRowView? = null,
    val owner: ReviewRowView? = null,
    val renter: ReviewRowView? = null,
) {
    val rows: List<ReviewRowView> get() = listOfNotNull(property, location, amenities, owner, renter)

    /** The Property's three rows alone, for the agreement page's *Conditions du bail*. */
    val propertyRows: List<ReviewRowView> get() = listOfNotNull(property, location, amenities)
}

/** The Agent named on both pages, with the platform record's WhatsApp number as a display value and a `tel:` target. */
data class LeaseAgentView(
    val name: String,
    val phone: String? = null,
    val phoneHref: String? = null,
    val email: String? = null,
)

/** One signing party of the agreement: its name, its signature tag, phone and proof of identity when entered. */
data class LeasePartyRowView(
    val name: String,
    val tag: LeaseTagView,
    val phone: String? = null,
    val phoneHref: String? = null,
    val proofType: String? = null,
    val proofNumber: String? = null,
)

/** The mandate page's *Contrat de bail* section; the contract fields are null in the empty state. */
data class LeaseSectionView(
    val id: String?,
    val createUrl: String,
    val openUrl: String?,
    val canCreate: Boolean,
    val tag: LeaseTagView?,
    val number: String?,
    val ownerName: String,
    val ownerTag: LeaseTagView?,
    val renterName: String,
    val renterTag: LeaseTagView?,
    val signedAt: String? = null,
    val validUntil: String? = null,
)

/**
 * The Lease agreement create/edit form: its title, back link and post target, the read-only facts and offer terms,
 * the options, the answers, the field errors and the form-level warning or failure message.
 */
data class LeaseAgreementFormView(
    val title: String,
    val backUrl: String,
    val backLabel: String,
    val actionUrl: String,
    val cancelUrl: String,
    val facts: LeasePropertyFacts,
    val agent: LeaseAgentView,
    val offerTerms: List<ReviewRowView>,
    val form: LeaseAgreementForm,
    val errors: Map<String, String>,
    val formError: String?,
    val formErrorStyle: String,
    val proofTypes: List<LeaseOptionView>,
    val bearers: List<LeaseOptionView>,
    val edit: Boolean,
)

/**
 * The Lease agreement page: its status and party tags, its state panel (`draft`, `awaiting`, `awaiting-one`,
 * `signed`, `expired`, `cancelled`), the parties, the lease terms, the automatic renewal, the signed section, the
 * danger zone's state and the outcome flash. [sendUrl] posts the send or resend; [editable] and [sendable] mark the
 * states where an action is offered; [cancellable] shows the danger zone and [cancelOpen] opens its confirmation.
 */
data class LeaseAgreementView(
    val mandateId: Long,
    val leaseId: String,
    val backUrl: String,
    val editUrl: String,
    val sendUrl: String,
    val tag: LeaseTagView,
    val number: String,
    val offerNumber: String?,
    val deadline: String?,
    val owner: LeasePartyRowView,
    val renter: LeasePartyRowView,
    val agent: LeaseAgentView,
    val terms: List<ReviewRowView>,
    val renewal: String,
    val renewalStyle: String,
    val panel: String,
    val remainingParty: String?,
    val editable: Boolean,
    val sendable: Boolean,
    val signedAt: String?,
    val validUntil: String?,
    val signedCopyUrl: String?,
    val cancellable: Boolean,
    val cancelOpen: Boolean,
    val flash: LeaseFlashView?,
)
