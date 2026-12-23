package com.wutsi.ndopify.visit.server.mail

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.visit.server.domain.VisitEntity

/**
 * The attendees each copy of a scheduled Visit's calendar invitation lists: the visiting Customer and their Agent
 * (A) on the Customer's copy; A, the Customer and — in co-brokerage only — the listing Agent (B) on A's copy; B and A
 * only on B's copy; the Owner and the Listing's Agent (B) on the Owner's copy. No copy to B or the Owner ever carries
 * the visiting Customer, and no attendee gets a name (`CN`). A blank address is left out.
 */
internal object VisitCalendarAttendees {
    fun customer(customer: CustomerEntity, agent: AgentEntity): List<String> =
        addresses(customer.party.email, agent.party.email)

    fun agent(visit: VisitEntity, customer: CustomerEntity, agent: AgentEntity, listing: ListingEntity): List<String> =
        addresses(
            agent.party.email,
            customer.party.email,
            if (visit.agentId != listing.agent.id) listing.agent.party.email else null,
        )

    fun listingAgent(listing: ListingEntity, agent: AgentEntity): List<String> =
        addresses(listing.agent.party.email, agent.party.email)

    fun owner(owner: CustomerEntity, listing: ListingEntity): List<String> =
        addresses(owner.party.email, listing.agent.party.email)

    private fun addresses(vararg emails: String?): List<String> =
        emails.mapNotNull { it?.trim()?.ifBlank { null } }
}
