package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.npc.client.ndopify.NdListingClient
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClientException

/**
 * Whether a mandate's listing is published, for the edit pages whose mandate condition freezes once it is (the
 * co-brokerage share, the visit fee): false without a listing (a SEARCH mandate, or a LISTING one with none yet),
 * true once the listing has a publishedAt, null when a read failed — the caller then goes back rather than render a
 * form the server would refuse.
 */
@Component
class ListingPublicationLookup(
    private val listingClient: NdListingClient,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(ListingPublicationLookup::class.java)
    }

    fun published(mandate: Mandate, agentId: Long): Boolean? {
        if (mandate.mandateType != MandateType.LISTING) return false
        val id = try {
            listingClient.findIdByMandate(mandate.id, agentId)
        } catch (ex: RestClientException) {
            LOGGER.warn("No listing of mandate ${mandate.id}: ${ex.message}")
            return null
        } ?: return false
        val listing = try {
            listingClient.get(id)
        } catch (ex: RestClientException) {
            LOGGER.warn("No listing $id of mandate ${mandate.id}: ${ex.message}")
            return null
        }
        return listing.publishedAt != null
    }
}
