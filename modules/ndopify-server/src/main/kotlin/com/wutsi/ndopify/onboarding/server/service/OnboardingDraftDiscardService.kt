package com.wutsi.ndopify.onboarding.server.service

import com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftRepository
import org.springframework.stereotype.Service

/**
 * Discards one onboarding draft: deletes the draft row (cascading its draft-photo rows), then removes its stored
 * temporary photo files best-effort. A failure deleting the draft propagates before any file is touched; no id, path,
 * owner data or photo bytes are logged.
 */
@Service
class OnboardingDraftDiscardService(
    private val draftDao: OnboardingDraftRepository,
    private val photoService: OnboardingPhotoService,
) {
    /** Deletes draft [draftId] and its photo rows, then its temporary stored photo files best-effort. */
    fun discard(draftId: Long) {
        val paths = photoService.list(draftId).map { it.path }
        draftDao.deleteById(draftId)
        photoService.deleteStored(paths)
    }
}
