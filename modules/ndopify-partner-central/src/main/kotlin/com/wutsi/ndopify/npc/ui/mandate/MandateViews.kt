package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.customer.dto.Customer
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.AssignmentSummary
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.dto.EarnedCommission
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.dto.TitleDocumentType
import com.wutsi.ndopify.npc.ui.common.OriginRules
import com.wutsi.ndopify.npc.ui.common.PhoneNumbers
import com.wutsi.ndopify.npc.ui.common.ReviewRowView
import com.wutsi.ndopify.npc.ui.offer.OfferLabels
import com.wutsi.ndopify.npc.ui.offer.OfferRules
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferSummary
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.web.core.service.TenantFormatter
import java.util.Date

/**
 * Builds the mandate page's [MandateView], as the prototype's `initMandate` (partner-central.js) renders it.
 */
object MandateViews {
    private val STEPS = listOf(
        MandateStatus.ASSIGNED,
        MandateStatus.PENDING_APPROVAL,
        MandateStatus.APPROVED,
        MandateStatus.CLOSED,
    )

    private val ENDED = setOf(MandateStatus.CLOSED, MandateStatus.CANCELLED)

    // Shown with the type ("Maison, 3 chambres") or folded.
    private const val TYPE = "Type de propriété"
    private const val ROOMS = "Chambres"
    private const val COMMENTS = "Autres précisions"
    private const val DOCUMENTS = "Documents exigés"
    private const val KEY_FACTS = 3
    private const val LEASE_TERM = MandateLabels.LEASE_TERM

    /**
     * [contract], [customer] and [accepted] (the mandate's accepted offer) are null when the mandate has none or they
     * can't be loaded: the lines that need them are left out. An editable mandate that never had a contract shows the
     * send page's default terms as a preview ([MandateView.termsPreview]); a mandate that points at a contract whose
     * read failed shows neither. [listingPublished] freezes the co-brokerage share (#440) of a LISTING mandate whose
     * listing was published. A Chat-onboarded mandate (`contractId == null`, `approvedAt != null`) is born approved, so
     * the steps before `APPROVED` are skipped.
     */
    fun of(
        mandate: Mandate,
        contract: Contract?,
        customer: Customer?,
        accepted: AssignmentSummary?,
        locations: Map<Long, Location>,
        now: Long,
        formatter: TenantFormatter,
        dealOffer: Offer? = null,
        dealOfferUnavailable: Boolean = false,
        coBrokerage: CoBrokerage? = null,
        listingPublished: Boolean = false,
        acceptedOffer: OfferSummary? = null,
    ): MandateView {
        fun format(date: Date?): String? = date?.let { formatter.date(it) }

        val status = mandate.status
        val ended = status in ENDED
        val requestedAt = MandateRules.requestedAt(contract)
        val deadline = contract?.signatureDeadline
        // A mandate parked under offer stays on its approval step: the acceptance parks it, it doesn't close it.
        val current = if (ended) {
            STEPS.size - 1
        } else {
            STEPS.indexOf(if (status == MandateStatus.UNDER_OFFER) MandateStatus.APPROVED else status).coerceAtLeast(0)
        }
        val dates = listOf(accepted?.modifiedAt, requestedAt, mandate.approvedAt, mandate.closedAt)
        // #977: a Chat-onboarded mandate is born APPROVED on the Agent's Attestation, with no Assignment and no
        // Contract, so the steps before Actif were never part of its lifecycle. A Contract or Assignment read that
        // failed is not this: the Contract's contractId stays set, and the dates stay unknown.
        val skippedBefore = if (mandate.contractId == null && mandate.approvedAt != null) {
            STEPS.indexOf(MandateStatus.APPROVED)
        } else {
            0
        }
        val steps = STEPS.mapIndexed { i, step ->
            val skipped = i < skippedBefore
            StepView(
                status = step.name,
                label = if (step == MandateStatus.CLOSED && status == MandateStatus.CANCELLED) {
                    MandateRules.tag(MandateStatus.CANCELLED).label
                } else {
                    MandateRules.tag(step).label
                },
                date = if (!skipped && i <= current) format(dates[i]) else null,
                // A mandate ended without a lease may have skipped steps (ex: cancelled before its approval).
                done = !skipped && (if (ended) i == current || dates[i] != null else i < current),
                skipped = skipped,
                cancelled = step == MandateStatus.CLOSED && status == MandateStatus.CANCELLED,
            )
        }
        val (key, more) = criteria(mandate, locations, formatter)
        val sale = mandate.listingType == ListingType.SALE
        val owner = mandate.mandateType == MandateType.LISTING
        val editable = status in MandateRules.EDITABLE
        // The closed mandate's deal (#520): its offer is only shown on a CLOSED mandate, and a failed read only marks
        // the section unavailable (never a dead link, never an empty list).
        val deal = dealOffer.takeIf { status == MandateStatus.CLOSED }
        val dealUnavailable = dealOfferUnavailable && status == MandateStatus.CLOSED

        // An editable mandate that never had a contract previews the send page's defaults; a mandate that points at a
        // contract whose read failed is not a preview: its terms would be wrong.
        val preview = contract == null && editable && mandate.contractId == null
        val previewTerms = if (preview) {
            MandateContractRules.prefill(null, formatter.decimalSeparator(), sale)
        } else {
            null
        }
        val durationMonths = contract?.durationMonths?.takeIf { it > 0 }
            ?: previewTerms?.durationMonths?.toIntOrNull()
        val commissionRate = contract?.commissionRate?.takeIf { it > 0 }
            ?: previewTerms?.let { MandateRates.parse(it.commissionRate) }

        // #942: a CLOSED Mandate's Commission row reads the recorded Earned commission (#941) when one exists; a legacy
        // close keeps its contract's rate alone; any other status keeps the rounded live estimate.
        val recorded = mandate.earnedCommission?.takeIf { status == MandateStatus.CLOSED }
        val commission = when {
            recorded != null -> recordedCommission(recorded, formatter)
            status == MandateStatus.CLOSED -> commissionRate?.let { rateOnly(mandate, it, formatter) }
            else -> commissionRate?.let { rate -> commission(mandate, rate, formatter) }
        }
        val commissionHint = when {
            recorded != null -> recordedCommissionHint(recorded, sale)
            status == MandateStatus.CLOSED -> null
            else -> commissionRate?.let { commissionHint(mandate) }
        }

        // #890: a closed or cancelled mandate whose contract was signed never renews; its renewal state comes from the server
        val renewalEnded = ended && contract?.signedAt != null
        val renewalActive = contract != null && contract.autoRenewal && !contract.renewalEnded && !ended
        val renewalHistory = contract?.renewalHistory
            ?.takeIf { renewals -> mandate.approvedAt != null && renewals.isNotEmpty() }
            ?.joinToString("\n") { renewal ->
                "Renouvelé le ${formatter.date(renewal.renewedAt)} jusqu'au ${formatter.date(renewal.validUntil)}"
            }
        val renewalStoppable = renewalActive && contract?.validUntil?.after(Date(now)) == true

        return MandateView(
            id = mandate.id,
            status = status,
            title = MandateLabels.title(mandate),
            tag = MandateRules.tag(status),
            words = MandateRules.words(mandate.mandateType, mandate.listingType),
            owner = owner,
            sale = sale,
            acceptedAt = format(accepted?.modifiedAt),
            steps = steps,
            currentStep = current,
            stepSummary = "Étape ${current + 1} sur ${STEPS.size} · " + MandateRules.tag(status).label +
                (steps[current].date?.let { ", le $it" } ?: ""),
            requestedAt = format(requestedAt),
            signatureDeadline = format(deadline),
            deadlinePassed = deadline != null && deadline.time < now,
            approvedAt = format(mandate.approvedAt),
            validUntil = format(contract?.validUntil),
            closedAt = format(mandate.closedAt),
            cancellation = if (status == MandateStatus.CANCELLED) MandateRules.cancellation(mandate.cancellationCode) else null,
            cancellationReason = mandate.cancellationReason?.trim()?.ifEmpty { null },
            dealOfferUnavailable = dealUnavailable,
            contact = customer?.let { contact(mandate, it) },
            nationality = NationalityView(Nationalities.name(mandate.nationality), mandate.expat),
            keyCriteria = key,
            moreCriteria = more,
            titleDocumentsRequired = mandate.mandateType == MandateType.SEARCH &&
                mandate.listingType == ListingType.SALE &&
                mandate.titleDocuments.any { it != TitleDocumentType.UNKNOWN },
            editable = editable,
            cancellable = status in MandateRules.ACTIVE,
            signatureTtlDays = MandateRules.signatureTtlDays(contract),
            hasContract = contract != null,
            contractExpected = mandate.contractId != null,
            termsPreview = preview,
            contractDuration = durationMonths?.let { "$it mois" },
            renewalActive = renewalActive,
            renewalEnded = renewalEnded,
            renewalHistory = renewalHistory,
            renewalStoppable = renewalStoppable,
            coBrokerage = coBrokerage?.let { offer ->
                CoBrokerageView(
                    parts = CoBrokerageLabels.parts(offer, formatter),
                    editable = status in MandateRules.ACTIVE && !listingPublished,
                )
            },
            commission = commission,
            commissionHint = commissionHint,
            mainOffer = mainOffer(mandate, deal, acceptedOffer, formatter),
        )
    }

    /**
     * The mandate's main Offer (#924): the accepted Offer of an UNDER_OFFER mandate, the Offer a CLOSED mandate closed
     * on. Its shared offer line: the number linked to the page that follows it with the mandate as origin, the badge
     * (*Acceptée* / *Clôturée*), the compact price and the date. Null without one (another status, a legacy close, an
     * unreadable read).
     */
    private fun mainOffer(
        mandate: Mandate,
        deal: Offer?,
        acceptedOffer: OfferSummary?,
        formatter: TenantFormatter,
    ): MainOfferView? = when (mandate.status) {
        MandateStatus.UNDER_OFFER -> acceptedOffer?.let { offer ->
            val listing = mandate.mandateType == MandateType.LISTING
            MainOfferView(
                number = offer.number,
                href = OriginRules.withBack(
                    "/offers/${offer.id}",
                    OriginRules.mandate(mandate.id, if (listing) "proposals-title" else "matches-title"),
                ),
                tag = OfferRules.tag(offer.status),
                price = OfferLabels.price(offer, formatter),
                date = OfferLabels.date(offer, formatter),
            )
        }
        MandateStatus.CLOSED -> deal?.let { offer ->
            MainOfferView(
                number = offer.number,
                href = OriginRules.withBack(
                    "/offers/${offer.id}",
                    "/mandates/${mandate.id}",
                ),
                tag = OfferRules.tag(offer.status, closed = true),
                price = MandateLabels.price(offer.price, formatter),
                date = "clôturée le " + formatter.date(offer.closedAt ?: mandate.closedAt ?: offer.modifiedAt),
            )
        }
        else -> null
    }

    /**
     * The commission row, in the co-brokerage's format: the rate then its rounded amount on the mandate's base
     * (`MandateContractRules.base`), "7 % — 17,5M FCFA". Without a base (no price, a rental without a lease term), the
     * rate and what it applies to, "8,33 % du loyer total sur la durée du bail signé".
     */
    private fun commission(mandate: Mandate, rate: Double, formatter: TenantFormatter): String {
        val percent = MandateRates.format(rate, formatter.decimalSeparator()) + " %"
        val amount = MandateContractRules.base(mandate)?.let { base -> MandateContractRules.commission(rate, base) }
        return when {
            amount != null -> percent + "\u00A0—\u00A0" + formatter.compactMoney(amount, mandate.price.currency)
            mandate.listingType == ListingType.SALE -> "$percent du prix de vente"
            else -> "$percent du loyer total sur la durée du bail signé"
        }
    }

    /**
     * A CLOSED mandate's recorded Commission row (#942): the closing record's rate then its rounded Commission,
     * "8,33 % — 245K FCFA", never recomputed from the mandate's current price or lease term.
     */
    private fun recordedCommission(recorded: EarnedCommission, formatter: TenantFormatter): String =
        MandateRates.format(recorded.rate, formatter.decimalSeparator()) + " %\u00A0—\u00A0" +
            formatter.compactMoney(recorded.commission.amount, recorded.commission.currency)

    /**
     * The closing record's hint: the final sale price, or the Deal's recorded lease term on a rental
     * ("Calculée sur 12 mois du loyer convenu."); null on a rental record without a lease term.
     */
    private fun recordedCommissionHint(recorded: EarnedCommission, sale: Boolean): String? =
        if (sale) {
            "Calculée sur le prix de vente final."
        } else {
            recorded.leaseTerm?.takeIf { it > 0 }?.let { "Calculée sur $it\u00A0mois du loyer convenu." }
        }

    /**
     * A CLOSED mandate with no closing record (closed before the record existed): its contract's rate alone and what
     * it applies to, never a recomputed amount.
     */
    private fun rateOnly(mandate: Mandate, rate: Double, formatter: TenantFormatter): String {
        val percent = MandateRates.format(rate, formatter.decimalSeparator()) + " %"
        return if (mandate.listingType == ListingType.SALE) {
            "$percent du prix de vente"
        } else {
            "$percent du loyer total sur la durée du bail signé"
        }
    }

    /**
     * The commission row's note, like the co-brokerage's hint: what the amount is computed on. An estimate on the
     * mandate's price or its rent × lease term until a final price is known (the deal is closed), then the final
     * figure. Null without a base, when the row shows no amount.
     */
    private fun commissionHint(mandate: Mandate): String? {
        MandateContractRules.base(mandate) ?: return null
        val closed = mandate.finalPrice != null
        return if (mandate.listingType == ListingType.SALE) {
            if (closed) {
                "Calculée sur le prix de vente final."
            } else {
                "Estimée sur le prix du mandat ; le montant définitif dépend de la vente."
            }
        } else {
            val months = "${mandate.leaseTerm}\u00A0mois"
            if (closed) {
                "Calculée sur $months du loyer convenu."
            } else {
                "Estimée sur $months de loyer ; le montant définitif dépend du bail\u00A0signé."
            }
        }
    }

    private fun partyName(customer: Customer): String =
        listOf(customer.party.firstName, customer.party.lastName).filter { it.isNotBlank() }.joinToString(" ")

    /**
     * Visible: sector, amount, date, a rental's lease term (the base of its commission, #445), the type with its rooms,
     * then the comments, then the required documents.
     */
    private fun criteria(
        mandate: Mandate,
        locations: Map<Long, Location>,
        formatter: TenantFormatter,
    ): Pair<List<ReviewRowView>, List<ReviewRowView>> {
        val rows = MandateLabels.criteria(mandate, locations, formatter)
        val byTerm = rows.toMap()
        val rooms = byTerm[ROOMS]?.let { if (it == "1") "1 chambre" else "$it chambres" }
        val key = rows.take(KEY_FACTS) +
            listOfNotNull(byTerm[LEASE_TERM]?.let { LEASE_TERM to it }) +
            listOf("Type de bien" to listOfNotNull(byTerm[TYPE], rooms).joinToString(", ")) +
            listOfNotNull(byTerm[COMMENTS]?.let { COMMENTS to it }) +
            listOfNotNull(byTerm[DOCUMENTS]?.let { DOCUMENTS to it })
        val more = rows.drop(KEY_FACTS).filter { (term, _) -> term !in setOf(TYPE, ROOMS, LEASE_TERM, COMMENTS, DOCUMENTS) }
        return key.map { ReviewRowView(it.first, it.second, multiline = true) } to
            more.map { ReviewRowView(it.first, it.second, multiline = true) }
    }

    private fun contact(mandate: Mandate, customer: Customer): ContactView {
        val whatsapp = customer.whatsappNumber?.ifBlank { null }
        return ContactView(
            name = partyName(customer),
            email = customer.party.email,
            whatsapp = whatsapp,
            whatsappDisplay = whatsapp?.let { PhoneNumbers.display(it) },
            whatsappDigits = whatsapp?.filter { it.isDigit() },
            period = MandateLabels.CONTACT_PERIOD_LABELS[mandate.preferredContactPeriod],
        )
    }
}
