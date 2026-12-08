package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.dao.OfferSignatureRepository
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.domain.OfferSignatureEntity
import com.wutsi.ndopify.offer.server.mail.OfferFinalMailet
import com.wutsi.ndopify.platform.mail.EmailAttachment
import com.wutsi.ndopify.platform.storage.StorageServiceProvider
import com.wutsi.ndopify.refdata.server.service.TenantService
import com.wutsi.ndopify.util.jpa.JsonHelper
import org.apache.commons.codec.digest.DigestUtils
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import java.io.ByteArrayInputStream
import java.time.Clock
import java.util.Date
import java.util.UUID

/**
 * Generates an answered offer's final PDF, stores it once and e-mails it once to both customers (see
 * [OfferFinalPdfLabels] for what it carries): each party's line also prints the masked identity its mandate
 * holds, read by [OfferPartyIdentityService] from the buyer's search mandate and the owner's listing mandate.
 * Mirrors the signed contract's pipeline: nothing is locked while
 * the PDF is rendered and stored, then [OfferFinalPdfRecordService] records the first copy under the offer's
 * lock — only the run that records sends the e-mails, the losing run deletes its own object. The owner's
 * signature row is the answer: the offer's status is never read, so a later close or fall-through does not
 * suppress the document. Must run with `TenantContext` set.
 */
@Service
class OfferFinalPdfService(
    private val offerDao: OfferRepository,
    private val signatureDao: OfferSignatureRepository,
    private val recordService: OfferFinalPdfRecordService,
    private val tenantService: TenantService,
    private val labels: OfferFinalPdfLabels,
    private val identityService: OfferPartyIdentityService,
    private val renderer: OfferFinalPdfRenderer,
    private val mailet: OfferFinalMailet,
    private val storageProvider: StorageServiceProvider,
    private val json: JsonHelper,
    private val clock: Clock,
    @param:Value("\${ndopify.offer.final-pdf.delay-minutes}") private val delayMinutes: Long,
    @param:Value("\${ndopify.offer.final-pdf.window-days}") private val windowDays: Long,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(OfferFinalPdfService::class.java)

        /** How many missing copies one [generateMissing] run generates per tenant. */
        const val BATCH_SIZE = 100
    }

    /**
     * Generates the final PDFs the owner's answers still miss: only those answered more than [delayMinutes]
     * ago, so that the listener's own run isn't raced (harmless: first one wins), and less than [windowDays]
     * ago, so that an offer that can't be generated isn't retried forever. Each offer on its own, so that one
     * failing doesn't stop the others. Returns how many were generated.
     */
    fun generateMissing(): Int {
        val now = clock.millis()
        val ids = signatureDao.findOfferIdsWithoutFinalPdf(
            OfferSignatureRole.OWNER,
            Date(now - windowDays * 24 * 60 * 60 * 1000),
            Date(now - delayMinutes * 60 * 1000),
            PageRequest.of(0, BATCH_SIZE),
        )
        return ids.count { id ->
            try {
                generate(id) != null
            } catch (ex: Exception) {
                LOGGER.warn("Offer#$id - Unable to generate the final PDF", ex)
                false
            }
        }
    }

    /**
     * Returns the storage path of the copy this run recorded, or null when none was generated: the offer is
     * unknown, already has its final PDF, or the owner's answer isn't recorded (no buyer signature, no owner
     * answer) — a buyer-only offer, an expiry, a withdrawal. The one run that records the copy e-mails it to
     * both customers; a mail failure after the record is logged (ids and the recipient's role only) and never
     * undoes it.
     */
    fun generate(offerId: Long): String? {
        val offer = offerDao.findById(offerId).orElse(null) ?: return null
        if (offer.finalPdfPath != null) return null

        val signatures = signatureDao.findByOfferIdOrderByDecidedAtAsc(offerId)
        val buyer = signatures.firstOrNull { signature ->
            signature.role == OfferSignatureRole.BUYER && signature.decision == OfferSignatureDecision.SIGNED
        } ?: return null
        val owner = signatures.firstOrNull { signature ->
            signature.role == OfferSignatureRole.OWNER &&
                (signature.decision == OfferSignatureDecision.SIGNED ||
                    signature.decision == OfferSignatureDecision.REFUSED)
        } ?: return null

        val tenant = tenantService.findById(offer.tenantId!!)
        val documents = OfferSnapshot.read(offer.snapshot, json)?.documents ?: emptyList()
        val buyerIdentity = identityService.identity(offer.mandate.id!!)
        val ownerIdentity = identityService.identity(offer.listing.mandate.id!!)
        val pdf = renderer.render(
            labels.view(offer, offer.listing, buyer, owner, tenant, documents, buyerIdentity, ownerIdentity),
        )

        val storage = storageProvider.get()
        val path = "offer/${offer.id}/${offer.number}-${token()}.pdf"
        storage.store(path, ByteArrayInputStream(pdf), "application/pdf")
        if (!recordService.record(offerId, path, DigestUtils.sha256Hex(pdf), Date(clock.millis()))) {
            storage.delete(path) // This run lost: exactly one copy stays stored
            return null
        }

        send(offer, buyer, owner, pdf)
        return path
    }

    private fun send(offer: OfferEntity, buyer: OfferSignatureEntity, owner: OfferSignatureEntity, pdf: ByteArray) {
        val attachment = EmailAttachment("offre-${offer.number}.pdf", pdf, "application/pdf")
        val recipients = listOf(buyer to OfferSignatureRole.BUYER, owner to OfferSignatureRole.OWNER)
        val seen = mutableSetOf<String>()
        recipients.forEach { (recipient, role) ->
            val address = recipient.legalEmail.trim()
            if (address.isEmpty()) {
                LOGGER.warn("Offer#${offer.id} - No e-mail address for the $role: final PDF not sent")
                return@forEach
            }
            if (!seen.add(address.lowercase())) return@forEach // One e-mail per distinct address
            try {
                mailet.send(offer, recipient, role, owner, attachment)
            } catch (ex: Exception) {
                LOGGER.warn("Offer#${offer.id} - Unable to e-mail the final PDF to $role", ex)
            }
        }
    }

    // Random, new for each run: the storage path is server-only, but two runs at once must never overwrite
    // each other's object
    private fun token(): String = UUID.randomUUID().toString().replace("-", "")
}
