package com.wutsi.ndopify.esignature.ui.offer

import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_BUYER_APPROVED
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_BUYER_CLOSED
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_BUYER_REFUSED_OWNER
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_CODE
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_EXPIRED
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_INTRO
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_NOT_YOURS
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_OWNER_APPROVED
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_OWNER_APPROVE_CONFIRM
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_OWNER_CLOSED
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_OWNER_EXPIRED
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_OWNER_REFUSED
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_OWNER_REFUSE_FORM
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_OWNER_REVIEW
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_REFUSE
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_REFUSED
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_SIGN
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_SIGNED
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_SIGNED_OUT
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_WITHDRAWN
import com.wutsi.ndopify.esignature.ui.sign.SignViews
import com.wutsi.ndopify.esignature.ui.signin.PendingSignIn
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferSignature
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.web.core.service.TenantContext
import com.wutsi.ndopify.web.core.service.TenantFormatter
import org.springframework.stereotype.Service
import java.time.Clock
import java.util.Date

/**
 * Builds the [OfferSignView] of an offer link from the side the server says the caller is ([Offer.callerRole]).
 *
 * The buyer: `AWAITING_BUYER` is the sign step (or the refusal form, when asked), unless its deadline is already past
 * (the job may not have run yet: expired); `BUYER_SIGNED`, `WITH_AGENT` and `WITH_OWNER` keep the signature proof;
 * `OWNER_APPROVED`, `OWNER_REFUSED` and `CLOSED_BY_ACCEPTANCE` are the owner's answer, read-only; `BUYER_REFUSED`,
 * `WITHDRAWN` and `EXPIRED` their closed states. A status this page doesn't know yet reads the buyer's own answer,
 * else withdrawn: there is nothing left to sign.
 *
 * The owner: `WITH_OWNER` is the review (or the refusal form, when asked), past his deadline the shared expired state,
 * `OWNER_APPROVED` his own signature proof, `OWNER_REFUSED` his refusal or the agent's relayed one, and
 * `CLOSED_BY_ACCEPTANCE` a closed competitor with no action. An owner status this page doesn't know reads as that
 * closed page too: the server only gives him the offer once it was transmitted, or after the relayed refusal that
 * closed it. An `EXPIRED` offer reads the shared expired state on both sides: the buyer's own missed deadline has no
 * `transmittedAt`, the owner's has one.
 *
 * Every amount and date goes through the tenant's [TenantFormatter]; the owner's deadline is a date only, and the
 * buyer never gets the owner's signature, identity or words (the server's link read filters them out).
 */
@Service
class OfferSignViews(
    private val clock: Clock,
    private val tenantContext: TenantContext,
) {
    companion object {
        /** A blank owner signature still prints a truthful signer, never the buyer's name. */
        private const val OWNER_SIGNER = "le propriétaire"
    }

    /** Signed out: nothing about the offer is shown before sign-in. */
    fun intro(): OfferSignView = OfferSignView(step = STEP_INTRO)

    fun code(pending: PendingSignIn): OfferSignView =
        OfferSignView(
            step = STEP_CODE,
            maskedEmail = SignViews.maskEmail(pending.email),
            codeExpiresAt = formatter().time(Date(pending.expiresAt)),
        )

    /** Signed in, but neither the offer's buyer nor its owner: no offer data. */
    fun notYours(): OfferSignView = OfferSignView(step = STEP_NOT_YOURS)

    /** Signed out after a completed answer: only the outcome and the side, nothing of the offer. */
    fun signedOut(outcome: String, owner: Boolean): OfferSignView =
        OfferSignView(step = STEP_SIGNED_OUT, outcome = outcome, owner = owner)

    /**
     * The offer as the link's caller reads it. [listing] is the property's, null when it can't be read;
     * [requestedStep] is the buyer's [OfferSignView.STEP_REFUSE] or the owner's
     * [OfferSignView.STEP_OWNER_APPROVE_CONFIRM] / [OfferSignView.STEP_OWNER_REFUSE_FORM], only while the offer can
     * still be answered.
     */
    fun build(offer: Offer, listing: Listing?, locations: Map<Long, Location>, requestedStep: String?): OfferSignView =
        if (offer.callerRole == OfferSignatureRole.OWNER) {
            ownerView(offer, listing, locations, requestedStep)
        } else {
            buyerView(offer, listing, locations, requestedStep)
        }

    private fun buyerView(
        offer: Offer,
        listing: Listing?,
        locations: Map<Long, Location>,
        requestedStep: String?,
    ): OfferSignView {
        val answer = offer.signatures.lastOrNull { it.role == OfferSignatureRole.BUYER }
        val step = when (offer.status) {
            OfferStatus.AWAITING_BUYER -> when {
                offer.deadline?.before(Date(clock.millis())) == true -> STEP_EXPIRED
                requestedStep == STEP_REFUSE -> STEP_REFUSE
                else -> STEP_SIGN
            }
            OfferStatus.BUYER_SIGNED, OfferStatus.WITH_AGENT, OfferStatus.WITH_OWNER -> STEP_SIGNED
            OfferStatus.BUYER_REFUSED -> STEP_REFUSED
            OfferStatus.WITHDRAWN -> STEP_WITHDRAWN
            // #518: an expiry after the offer reached the owner is his missed deadline; the buyer's own is #515's
            OfferStatus.EXPIRED -> if (offer.transmittedAt != null) STEP_OWNER_EXPIRED else STEP_EXPIRED
            OfferStatus.OWNER_APPROVED -> STEP_BUYER_APPROVED
            OfferStatus.OWNER_REFUSED -> STEP_BUYER_REFUSED_OWNER
            OfferStatus.CLOSED_BY_ACCEPTANCE -> STEP_BUYER_CLOSED
            else -> when (answer?.decision) {
                OfferSignatureDecision.SIGNED -> STEP_SIGNED
                OfferSignatureDecision.REFUSED -> STEP_REFUSED
                else -> STEP_WITHDRAWN
            }
        }
        return when (step) {
            STEP_SIGN, STEP_REFUSE -> offerView(step, offer, listing, locations).copy(contentHash = offer.contentHash)
            STEP_SIGNED -> offerView(step, offer, listing, locations).copy(
                signature = proof(answer, offer.customerName),
            )
            STEP_BUYER_APPROVED -> offerView(step, offer, listing, locations)
                .copy(decidedDate = formatter().date(offer.modifiedAt))
            STEP_BUYER_REFUSED_OWNER -> offerView(step, offer, listing, locations)
            STEP_BUYER_CLOSED -> OfferSignView(step = step, closeReasonLabel = closeReasonLabel(offer))
            else -> OfferSignView(step = step)
        }
    }

    private fun ownerView(
        offer: Offer,
        listing: Listing?,
        locations: Map<Long, Location>,
        requestedStep: String?,
    ): OfferSignView {
        val ownerAnswer = offer.signatures.lastOrNull { it.role == OfferSignatureRole.OWNER }
        val step = when (offer.status) {
            OfferStatus.WITH_OWNER -> when {
                offer.ownerDeadline?.before(Date(clock.millis())) == true -> STEP_OWNER_EXPIRED
                requestedStep == STEP_OWNER_APPROVE_CONFIRM -> STEP_OWNER_APPROVE_CONFIRM
                requestedStep == STEP_OWNER_REFUSE_FORM -> STEP_OWNER_REFUSE_FORM
                else -> STEP_OWNER_REVIEW
            }
            OfferStatus.OWNER_APPROVED -> STEP_OWNER_APPROVED
            OfferStatus.OWNER_REFUSED -> STEP_OWNER_REFUSED
            OfferStatus.EXPIRED -> STEP_OWNER_EXPIRED
            else -> STEP_OWNER_CLOSED
        }
        return when (step) {
            STEP_OWNER_REVIEW -> offerView(step, offer, listing, locations).copy(
                owner = true,
                deadline = null,
                ownerDeadline = offer.ownerDeadline?.let { formatter().date(it) },
                contentHash = offer.contentHash,
                buyerDecidedDate = offer.signatures.lastOrNull { it.role == OfferSignatureRole.BUYER }
                    ?.let { formatter().date(it.decidedAt) },
            )
            STEP_OWNER_APPROVE_CONFIRM, STEP_OWNER_REFUSE_FORM ->
                offerView(step, offer, listing, locations).copy(
                    owner = true,
                    deadline = null,
                    contentHash = offer.contentHash,
                    buyerDecidedDate = offer.signatures.lastOrNull { it.role == OfferSignatureRole.BUYER }
                        ?.let { formatter().date(it.decidedAt) },
                    reasons = if (step == STEP_OWNER_REFUSE_FORM) OfferLabels.refusalReasons() else emptyList(),
                )
            STEP_OWNER_APPROVED -> offerView(step, offer, listing, locations).copy(
                owner = true,
                deadline = null,
                signature = proof(ownerAnswer, OWNER_SIGNER),
            )
            STEP_OWNER_REFUSED -> offerView(step, offer, listing, locations).copy(
                owner = true,
                deadline = null,
                relayed = ownerAnswer?.relayed == true,
                relayedBy = ownerAnswer?.takeIf { it.relayed }?.relayedBy,
            )
            else -> OfferSignView(step = step, owner = true)
        }
    }

    private fun offerView(step: String, offer: Offer, listing: Listing?, locations: Map<Long, Location>): OfferSignView {
        val formatter = formatter()
        return OfferSignView(
            step = step,
            number = offer.number,
            typeLabel = OfferLabels.typeLabel(offer.listingType),
            sale = offer.listingType == ListingType.SALE,
            propertyLabel = OfferLabels.property(listing, offer.listingId, locations),
            customerName = offer.customerName,
            terms = terms(offer, formatter),
            documents = offer.documents.map { document ->
                OfferDocumentView(
                    typeLabel = OfferLabels.documentType(document.type),
                    title = document.title,
                    figures = OfferLabels.figures(document.fields, formatter),
                )
            },
            signerName = offer.customerName,
            signDate = formatter.date(Date(clock.millis())),
            deadline = offer.deadline?.let(formatter::date),
        )
    }

    // Whose acceptance closed the buyer's offer: his own other one, or another buyer's on the same listing
    private fun closeReasonLabel(offer: Offer): String = when (offer.closeReason) {
        OfferCloseReason.BUYER_ACCEPTED_OTHER_OFFER ->
            "Une autre de vos offres a été acceptée : cette offre est fermée."

        else -> "Une autre offre a été acceptée : cette offre est fermée."
    }

    private fun proof(answer: OfferSignature?, fallbackName: String): OfferSignatureProofView? {
        val signature = answer?.takeIf { it.decision == OfferSignatureDecision.SIGNED && it.signatureHash != null }
            ?: return null
        val formatter = formatter()
        return OfferSignatureProofView(
            legalName = signature.legalName.ifBlank { fallbackName },
            decidedAt = "${formatter.date(signature.decidedAt)} à ${formatter.time(signature.decidedAt)}",
            hash = signature.signatureHash!!,
            qrCodeUrl = signature.qrCodeUrl,
            verifyUrl = signature.verifyUrl,
        )
    }

    private fun terms(offer: Offer, formatter: TenantFormatter): List<OfferTermView> {
        val buyer = OfferTermView("Acheteur", offer.customerName)
        val comment = offer.comment?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { OfferTermView("Commentaire", it, multiline = true) }
        val rows = if (offer.listingType == ListingType.SALE) {
            listOfNotNull(
                OfferTermView("Prix", OfferLabels.price(offer.price, formatter)),
                offer.earnestMoney?.takeIf { it.amount > 0 }
                    ?.let { OfferTermView("Arrhes", OfferLabels.price(it, formatter)) },
            )
        } else {
            listOfNotNull(
                OfferTermView("Loyer mensuel", OfferLabels.price(offer.price, formatter)),
                offer.advanceRent?.let { OfferTermView("Avance", OfferLabels.months(it)) },
                offer.securityDeposit?.let { OfferTermView("Caution", OfferLabels.months(it)) },
                offer.leaseTerm?.let { OfferTermView("Durée du bail", "$it mois") },
            )
        }
        return listOf(buyer) + rows + listOfNotNull(comment)
    }

    private fun formatter(): TenantFormatter = TenantFormatter(tenantContext.getTenant())
}
