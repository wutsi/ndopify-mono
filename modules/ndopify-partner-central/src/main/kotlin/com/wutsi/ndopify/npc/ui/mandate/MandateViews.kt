package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.customer.dto.Customer
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.AssignmentSummary
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.dto.TitleDocumentType
import com.wutsi.ndopify.npc.ui.common.ReviewRowView
import com.wutsi.ndopify.offer.dto.OfferSummary
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.web.core.service.TenantFormatter
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Date

/**
 * The secondary reads behind a CLOSED mandate's deal line, all optional: the counterpart mandate's id (the listing's
 * for a search, the client's search for a listing), its customer (naming the client for a listing closure), and the
 * property's listing id. Null when the deal isn't recorded or a read failed.
 */
data class MandateDeal(
    val counterpartId: Long?,
    val customer: Customer?,
    val listingId: Long?,
)

/** Builds the mandate page's [MandateView], as the prototype's `initMandate` (partner-central.js) renders it. */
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

    private val CAMEROON_PHONE = Regex("""^\+237(\d)(\d{2})(\d{2})(\d{2})(\d{2})$""")

    /**
     * [contract], [customer] and [accepted] (the mandate's accepted offer) are null when the mandate has none or they
     * can't be loaded: the lines that need them are left out. An editable mandate that never had a contract shows the
     * send page's default terms as a preview ([MandateView.termsPreview]); a mandate that points at a contract whose
     * read failed shows neither. [listingPublished] freezes the co-brokerage share of a LISTING mandate whose listing
     * was published (#440).
     */
    fun of(
        mandate: Mandate,
        contract: Contract?,
        customer: Customer?,
        accepted: AssignmentSummary?,
        locations: Map<Long, Location>,
        now: Long,
        formatter: TenantFormatter,
        deal: MandateDeal? = null,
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
        val steps = STEPS.mapIndexed { i, step ->
            StepView(
                status = step.name,
                label = if (step == MandateStatus.CLOSED && status == MandateStatus.CANCELLED) {
                    MandateRules.tag(MandateStatus.CANCELLED).label
                } else {
                    MandateRules.tag(step).label
                },
                date = if (i <= current) format(dates[i]) else null,
                // A mandate ended without a lease may have skipped steps (ex: cancelled before its approval).
                done = if (ended) i == current || dates[i] != null else i < current,
                cancelled = step == MandateStatus.CLOSED && status == MandateStatus.CANCELLED,
            )
        }
        val (key, more) = criteria(mandate, locations, formatter)
        val sale = mandate.listingType == ListingType.SALE
        val owner = mandate.mandateType == MandateType.LISTING
        val dealLine = dealLine(mandate, deal, sale)
        val editable = status in MandateRules.EDITABLE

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

        return MandateView(
            id = mandate.id,
            status = status,
            title = MandateLabels.title(mandate),
            tag = MandateRules.tag(status),
            words = MandateRules.words(mandate.mandateType, mandate.listingType),
            owner = owner,
            sale = sale,
            nextStepHint = when {
                sale && owner -> "Présentez le bien aux acheteurs et organisez les visites."
                sale -> "Proposez des biens à l'acheteur et organisez les visites."
                owner -> "Présentez le bien aux locataires et organisez les visites."
                else -> "Proposez des biens au client et organisez les visites."
            },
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
            finalPrice = mandate.finalPrice?.let {
                MandateLabels.price(
                    Money(it, mandate.price.currency, if (sale) PeriodicityType.NONE else PeriodicityType.MONTHLY),
                    formatter,
                )
            },
            age = mandate.age?.let { if (it > 1) "$it jours" else "$it jour" },
            cancellation = if (status == MandateStatus.CANCELLED) MandateRules.cancellation(mandate.cancellationCode) else null,
            cancellationReason = mandate.cancellationReason?.trim()?.ifEmpty { null },
            listingId = dealLine.listingId,
            listingLabel = dealLine.listingLabel,
            counterpartId = dealLine.counterpartId,
            counterpartLabel = dealLine.counterpartLabel,
            clientLabel = dealLine.clientLabel,
            outside = dealLine.outside,
            contact = customer?.let { contact(mandate, it) },
            nationality = NationalityView(Nationalities.name(mandate.nationality), mandate.expat),
            keyCriteria = key,
            moreCriteria = more,
            titleDocumentsRequired = mandate.mandateType == MandateType.SEARCH &&
                mandate.listingType == ListingType.SALE &&
                mandate.titleDocuments.any { it != TitleDocumentType.UNKNOWN },
            editable = editable,
            closable = status == MandateStatus.APPROVED,
            cancellable = status in MandateRules.ACTIVE,
            signatureTtlDays = MandateRules.signatureTtlDays(contract),
            hasContract = contract != null,
            contractExpected = mandate.contractId != null,
            termsPreview = preview,
            contractDuration = durationMonths?.let { "$it mois" },
            visitFee = contract?.visitFee?.takeIf { it.amount > 0 }
                ?.let { formatter.compactMoney(it.amount, it.currency.ifBlank { mandate.price.currency }) },
            coBrokerage = coBrokerage?.let { offer ->
                CoBrokerageView(
                    parts = CoBrokerageLabels.parts(offer, formatter),
                    editable = status in MandateRules.ACTIVE && !listingPublished,
                )
            },
            commission = commissionRate
                ?.let { rate -> commission(mandate, rate, formatter) },
            commissionHint = commissionRate
                ?.let { commissionHint(mandate) },
            underOffer = underOffer(mandate, acceptedOffer, formatter),
        )
    }

    /** The accepted offer that parked the mandate, when the page's offer thread carries it; null otherwise. */
    private fun underOffer(
        mandate: Mandate,
        acceptedOffer: OfferSummary?,
        formatter: TenantFormatter,
    ): UnderOfferView? {
        if (mandate.status != MandateStatus.UNDER_OFFER || acceptedOffer == null) return null
        val href = if (mandate.mandateType == MandateType.LISTING) {
            "/mandates/${mandate.id}/offers-received/${acceptedOffer.id}"
        } else {
            "/offers/${acceptedOffer.id}"
        }
        return UnderOfferView(
            offerId = acceptedOffer.id,
            number = acceptedOffer.number,
            href = href,
            buyerSignedAt = acceptedOffer.buyerSignedAt?.let { formatter.date(it) },
            ownerDecidedAt = acceptedOffer.ownerDecidedAt?.let { formatter.date(it) },
        )
    }

    /**
     * The commission row, in the co-brokerage's format: the rate then its amount on the mandate's base
     * (`MandateContractRules.base`), "7 % — 17,5M FCFA". Without a base (no price, a rental without a lease term), the
     * rate and what it applies to, "8,33 % du loyer total sur la durée du bail signé".
     */
    private fun commission(mandate: Mandate, rate: Double, formatter: TenantFormatter): String {
        val percent = MandateRates.format(rate, formatter.decimalSeparator()) + " %"
        val amount = MandateContractRules.base(mandate)?.let { base ->
            BigDecimal.valueOf(rate).multiply(BigDecimal.valueOf(base))
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP)
                .toLong()
        }
        return when {
            amount != null -> percent + "\u00A0—\u00A0" + formatter.compactMoney(amount, mandate.price.currency)
            mandate.listingType == ListingType.SALE -> "$percent du prix de vente"
            else -> "$percent du loyer total sur la durée du bail signé"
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

    /** The deal line's labels and targets, all null for any status but CLOSED (and for a pre-feature closing, no deal). */
    private data class DealLine(
        val listingId: Long?,
        val listingLabel: String?,
        val counterpartId: Long?,
        val counterpartLabel: String?,
        val clientLabel: String?,
        val outside: String?,
    )

    private fun dealLine(mandate: Mandate, deal: MandateDeal?, sale: Boolean): DealLine {
        if (mandate.status != MandateStatus.CLOSED) return DealLine(null, null, null, null, null, null)
        val owner = mandate.mandateType == MandateType.LISTING
        if (mandate.dealOutside) {
            return DealLine(
                listingId = deal?.listingId,
                listingLabel = deal?.listingId?.let { listingLabel(it, owner, sale) },
                counterpartId = null,
                counterpartLabel = null,
                clientLabel = null,
                outside = when {
                    !owner -> "Bien hors de vos annonces"
                    sale -> "Vendu à un autre acheteur"
                    else -> "Client hors de vos recherches"
                },
            )
        }
        if (deal == null || mandate.dealMatchId == null) return DealLine(null, null, null, null, null, null)
        return DealLine(
            listingId = deal.listingId,
            listingLabel = deal.listingId?.let { listingLabel(it, owner, sale) },
            counterpartId = deal.counterpartId,
            counterpartLabel = deal.counterpartId?.let { "Fermé avec le mandat n° $it" },
            clientLabel = if (owner) {
                deal.customer?.let { (if (sale) "Acheteur : " else "Client : ") + partyName(it) }
            } else {
                null
            },
            outside = null,
        )
    }

    /** "Annonce n° 501", and "Annonce n° 501 vendue" on a sale's landlord page: the listing left the market as sold. */
    private fun listingLabel(id: Long, owner: Boolean, sale: Boolean): String =
        "Annonce n° $id" + if (owner && sale) " vendue" else ""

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
            whatsappDisplay = whatsapp?.let { displayPhone(it) },
            whatsappDigits = whatsapp?.filter { it.isDigit() },
            period = MandateLabels.CONTACT_PERIOD_LABELS[mandate.preferredContactPeriod],
        )
    }

    /** "+237699123456" → "+237 6 99 12 34 56" (Cameroon numbers; others are shown as they are). */
    private fun displayPhone(e164: String): String =
        CAMEROON_PHONE.matchEntire(e164)?.groupValues?.drop(1)?.joinToString(" ", prefix = "+237 ") ?: e164
}
