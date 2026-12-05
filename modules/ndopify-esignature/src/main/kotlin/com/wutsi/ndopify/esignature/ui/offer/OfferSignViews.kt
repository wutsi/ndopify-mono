package com.wutsi.ndopify.esignature.ui.offer

import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_CODE
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_EXPIRED
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_INTRO
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_NOT_YOURS
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_REFUSE
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_REFUSED
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_SIGN
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_SIGNED
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_WITHDRAWN
import com.wutsi.ndopify.esignature.ui.sign.SignViews
import com.wutsi.ndopify.esignature.ui.signin.PendingSignIn
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.offer.dto.Offer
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
 * Builds the [OfferSignView] of a buyer's link: which step, and what it shows. The step follows the offer's status:
 * `AWAITING_BUYER` is the sign step (or the refusal form, when asked), unless its deadline is already past (the job may
 * not have run yet: expired); `BUYER_SIGNED` the signature and its QR code; `BUYER_REFUSED`, `WITHDRAWN` and `EXPIRED`
 * their closed states. A status this page doesn't know yet (a later story's) reads the buyer's own answer, else
 * withdrawn: there is nothing left to sign.
 */
@Service
class OfferSignViews(
    private val clock: Clock,
    private val tenantContext: TenantContext,
) {
    /** Signed out: nothing about the offer is shown before sign-in. */
    fun intro(): OfferSignView = OfferSignView(step = STEP_INTRO)

    fun code(pending: PendingSignIn): OfferSignView =
        OfferSignView(
            step = STEP_CODE,
            maskedEmail = SignViews.maskEmail(pending.email),
            codeExpiresAt = formatter().time(Date(pending.expiresAt)),
        )

    /** Signed in, but not the offer's buyer: no offer data. */
    fun notYours(): OfferSignView = OfferSignView(step = STEP_NOT_YOURS)

    /**
     * Signed in as the buyer. [listing] is the property's, null when it can't be read; [requestedStep]
     * [OfferSignView.STEP_REFUSE] asks for the refusal form, only while the offer can still be answered.
     */
    fun build(offer: Offer, listing: Listing?, locations: Map<Long, Location>, requestedStep: String?): OfferSignView {
        val answer = offer.signatures.lastOrNull { it.role == OfferSignatureRole.BUYER }
        val step = when (offer.status) {
            OfferStatus.AWAITING_BUYER -> when {
                offer.deadline?.before(Date(clock.millis())) == true -> STEP_EXPIRED
                requestedStep == STEP_REFUSE -> STEP_REFUSE
                else -> STEP_SIGN
            }
            OfferStatus.BUYER_SIGNED -> STEP_SIGNED
            OfferStatus.BUYER_REFUSED -> STEP_REFUSED
            OfferStatus.WITHDRAWN -> STEP_WITHDRAWN
            OfferStatus.EXPIRED -> STEP_EXPIRED
            else -> when (answer?.decision) {
                OfferSignatureDecision.SIGNED -> STEP_SIGNED
                OfferSignatureDecision.REFUSED -> STEP_REFUSED
                else -> STEP_WITHDRAWN
            }
        }
        return when (step) {
            STEP_SIGN, STEP_REFUSE -> offerView(step, offer, listing, locations).copy(contentHash = offer.contentHash)
            STEP_SIGNED -> offerView(step, offer, listing, locations).copy(signature = proof(offer, answer))
            else -> OfferSignView(step = step)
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

    private fun proof(offer: Offer, answer: OfferSignature?): OfferSignatureProofView? {
        val signature = answer?.takeIf { it.decision == OfferSignatureDecision.SIGNED && it.signatureHash != null }
            ?: return null
        val formatter = formatter()
        return OfferSignatureProofView(
            legalName = signature.legalName.ifBlank { offer.customerName },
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
