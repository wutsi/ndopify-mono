package com.wutsi.ndopify.offer.server.mail

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.server.domain.EarnedCommissionEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.mail.MandateMailLabels
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.Receipient
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service

/**
 * Tells a closed mandate's agent that the mandate is closed, with the recipient's own Commission and — only on a
 * co-brokered Deal — the Co-brokerage share and net Commission (#941, PRD-009 §5.2). Always by e-mail, even when the
 * agent linked Telegram (PRD-009 D11). The figures come from the recorded Earned commission ([commission]); without
 * one (a mandate whose contract states no rate) the copy says no Commission rate was stipulated, while the Deal's
 * co-brokerage percentage still appears on a co-brokered Deal. Only the recipient's own figures appear: never a
 * Customer, nor another Agent's rate or Commission.
 */
@Service
class MandateClosureMailet(
    private val tenantService: TenantService,
    private val locationService: LocationService,
    private val mailService: MailService,
    private val mailBodyResolver: MailBodyResolver,
) {
    companion object {
        const val TEMPLATE = "/mail/mandate/closure.mjml"
        const val SUBJECT = "{{tenant_name}} : Votre mandat à {{city}} est clôturé"
    }

    fun send(
        mandate: MandateEntity,
        agent: AgentEntity,
        listing: ListingEntity,
        offer: OfferEntity,
        commission: EarnedCommissionEntity?,
    ) {
        val tenant = tenantService.findById(mandate.tenantId!!)
        val city = locationService.findByIdOrNull(mandate.cityId)?.name ?: ""
        val party = agent.party
        val fullName = party.fullName()
        val formatter = TenantFormatter(tenant)
        val sale = mandate.listingType == ListingType.SALE
        val shareAmount = commission?.let { c -> c.coBrokerageShare?.let { formatter.money(it, c.currencyCode) } }
        val netAmount = commission?.let { c ->
            c.coBrokerageShare?.let { formatter.money(c.earnedAmount, c.currencyCode) }
        }
        // A mandate without a record (no rate) still knows whether the Deal was co-brokered from its two mandates, so
        // its no-rate copy keeps the Co-courtage percentage alone (AC4).
        val coBrokered = commission?.coBrokerageRate != null || isCoBrokered(listing, offer)
        val coBrokerageRate = commission?.coBrokerageRate
            ?: if (coBrokered) listing.mandate.coBrokerageRate else null
        mailService.send(
            Email(
                recipient = Receipient(email = party.email, displayName = fullName),
                subject = MandateMailLabels.mandateSubject(
                    SUBJECT.replace("{{tenant_name}}", tenant.name).replace("{{city}}", city),
                    mandate.id!!,
                ),
                body = mailBodyResolver.resolve(
                    path = TEMPLATE,
                    context = mapOf(
                        "tenant_name" to tenant.name,
                        "recipient_name" to fullName,
                        "sender_email" to mailService.from,
                        "city" to city,
                        "mandate_id" to mandate.id!!,
                        "mandate_url" to tenant.partnerCentralUrl?.let { url -> "$url/mandates/${mandate.id}" },
                        "search" to (mandate.mandateType == MandateType.SEARCH),
                        "sale" to sale,
                        "listing_title" to (listing.title?.ifBlank { null } ?: "Bien n° ${listing.id}"),
                        "price" to if (sale) {
                            formatter.money(offer.price, offer.currencyCode)
                        } else {
                            MandateMailLabels.price(offer.price, offer.currencyCode, offer.pricePeriodicityType, formatter)
                        },
                        "lease_term" to offer.leaseTerm?.takeIf { !sale }?.let { "$it mois" },
                        "closed_at" to mandate.closedAt?.let { formatter.date(it) },
                        "has_commission" to (commission != null),
                        "commission_rate" to commission?.let { formatter.rate(it.commissionRate) + " %" },
                        "commission_amount" to commission?.let { formatter.money(it.commissionAmount, it.currencyCode) },
                        "co_brokered" to coBrokered,
                        "co_brokerage_rate" to coBrokerageRate?.let { "$it %" },
                        "share_label" to if (mandate.mandateType == MandateType.SEARCH) {
                            "Part de co-courtage reçue"
                        } else {
                            "Part de co-courtage due"
                        },
                        "share_amount" to shareAmount,
                        "net_amount" to netAmount,
                    ),
                ),
            ),
        )
    }

    private fun isCoBrokered(listing: ListingEntity, offer: OfferEntity): Boolean {
        val listingAgentId = listing.mandate.agentId
        val searchAgentId = offer.mandate.agentId
        return listingAgentId != null && searchAgentId != null && listingAgentId != searchAgentId
    }
}
