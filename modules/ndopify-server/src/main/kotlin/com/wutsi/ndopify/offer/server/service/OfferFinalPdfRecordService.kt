package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.offer.server.dao.OfferRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.Date

/**
 * Records an offer's final PDF on `T_OFFER`, first one wins: the listener on the owner's answer and the catch-up
 * job can both generate one, and only the run whose record lands sends the e-mails. The offer is locked
 * ([OfferRepository.findByIdForUpdate]) for the check, so two concurrent runs serialize on it. Its status is
 * deliberately not read: by the time an async generation runs, the offer may already be closed or fallen
 * through — the owner's signature row is the answer, not the current status.
 */
@Service
class OfferFinalPdfRecordService(private val offerDao: OfferRepository) {
    /**
     * Stores [path]/[hash]/[at] on the offer and returns true, unless the offer is unknown or already has a
     * final PDF — then nothing is saved and false is returned.
     */
    @Transactional
    fun record(offerId: Long, path: String, hash: String, at: Date): Boolean {
        val offer = offerDao.findByIdForUpdate(offerId) ?: return false
        if (offer.finalPdfPath != null) return false
        offerDao.save(offer.copy(finalPdfPath = path, finalPdfHash = hash, finalPdfAt = at))
        return true
    }
}
