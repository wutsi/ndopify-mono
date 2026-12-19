package com.wutsi.ndopify.onboarding.server.service

import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.onboarding.server.conversation.IncomingPhoto
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingRules
import com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftPhotoRepository
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftEntity
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftPhotoEntity
import com.wutsi.ndopify.platform.storage.StorageService
import com.wutsi.ndopify.platform.storage.StorageServiceProvider
import com.wutsi.ndopify.platform.storage.upload.DirectUploadService
import com.wutsi.ndopify.platform.util.MimeUtils
import jakarta.transaction.Transactional
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.time.Clock
import java.util.Date
import java.util.UUID

/** The outcome of accepting one photo at the draft's photo step. */
sealed interface PhotoOutcome {
    /** The photo was kept; [count] is the draft's new photo count. */
    data class Accepted(val count: Int) : PhotoOutcome

    /** The draft already has [OnboardingRules.MAX_PHOTOS] photos; nothing was stored. */
    data object Limit : PhotoOutcome

    /** The file is not an accepted image or is over the size/pixel limit; nothing was stored. */
    data object Invalid : PhotoOutcome
}

/**
 * Keeps the temporary property photos of an onboarding draft: validates bytes with [DirectUploadService] (JPEG, PNG
 * or WEBP, at most [DirectUploadService.MAX_BYTES], within the pixel limit), stores the file under the non-public
 * `onboarding/drafts/<draftId>/` prefix and saves a tenant-scoped row in the order sent. At most
 * [OnboardingRules.MAX_PHOTOS] photos per draft. It is channel-neutral: no transport type is imported, and no path,
 * file name, bytes, chat id or owner data is logged.
 */
@Service
class OnboardingPhotoService(
    private val draftPhotoDao: OnboardingDraftPhotoRepository,
    private val directUpload: DirectUploadService,
    private val storageProvider: StorageServiceProvider,
    private val clock: Clock,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(OnboardingPhotoService::class.java)
    }

    /** The draft's kept photo count. */
    fun count(draftId: Long): Int = draftPhotoDao.countByDraftId(draftId).toInt()

    /** The draft's kept photos in the order they were sent. */
    fun list(draftId: Long): List<OnboardingDraftPhotoEntity> = draftPhotoDao.findByDraftIdOrderById(draftId)

    /**
     * Validates and keeps [photo] for [draft], or reports [PhotoOutcome.Limit] at the cap or [PhotoOutcome.Invalid]
     * for an unreadable, oversize or over-limit file without storing anything. A storage or save failure deletes any
     * stored object and propagates so the adapter replies unavailable.
     */
    fun accept(draft: OnboardingDraftEntity, photo: IncomingPhoto): PhotoOutcome {
        val draftId = draft.id ?: throw IllegalStateException("draft id missing")
        val current = count(draftId)
        if (current >= OnboardingRules.MAX_PHOTOS) {
            return PhotoOutcome.Limit
        }
        val bytes = photo.bytes
        if (bytes == null || photo.declaredSize > DirectUploadService.MAX_BYTES || bytes.size > DirectUploadService.MAX_BYTES) {
            return PhotoOutcome.Invalid
        }
        val mimeType = try {
            directUpload.check(bytes, bytes.size.toLong())
        } catch (_: BadRequestException) {
            return PhotoOutcome.Invalid
        }
        val path = "onboarding/drafts/$draftId/${UUID.randomUUID()}.${MimeUtils.getExtensionFromMimeType(mimeType)}"
        val storage = storageProvider.get()
        try {
            storage.store(path, bytes.inputStream(), mimeType)
        } catch (ex: Exception) {
            bestEffortDelete(storage, path)
            throw ex
        }
        try {
            draftPhotoDao.save(
                OnboardingDraftPhotoEntity(
                    draftId = draftId,
                    path = path,
                    mimeType = mimeType,
                    sizeBytes = bytes.size.toLong(),
                    createdAt = Date(clock.millis()),
                ),
            )
        } catch (ex: Exception) {
            bestEffortDelete(storage, path)
            throw ex
        }
        LOGGER.info("Accepted onboarding draft photo for draft#{} count={}", draftId, current + 1)
        return PhotoOutcome.Accepted(current + 1)
    }

    /**
     * Deletes the draft's photo rows and then their stored files best-effort, only once the delete has committed so a
     * rolled-back transaction keeps the files and no storage I/O runs while the row locks are held.
     */
    @Transactional
    fun clear(draftId: Long) {
        val paths = draftPhotoDao.findByDraftIdOrderById(draftId).map { it.path }
        draftPhotoDao.deleteByDraftId(draftId)
        val deleteFiles = { deleteStored(paths) }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(object : TransactionSynchronization {
                override fun afterCommit() {
                    deleteFiles()
                }
            })
        } else {
            deleteFiles()
        }
        LOGGER.info("Cleared {} onboarding draft photo(s) for draft#{}", paths.size, draftId)
    }

    /** Deletes the stored files best-effort, logging only counts (never a path, name or bytes). */
    fun deleteStored(paths: List<String>) {
        if (paths.isEmpty()) return
        val storage = try {
            storageProvider.get()
        } catch (_: Exception) {
            LOGGER.warn("Failed to delete {} temporary onboarding photo file(s)", paths.size)
            return
        }
        var failed = 0
        paths.forEach { path ->
            try {
                storage.delete(path)
            } catch (_: Exception) {
                failed++
            }
        }
        if (failed > 0) {
            LOGGER.warn("Failed to delete {} of {} temporary onboarding photo file(s)", failed, paths.size)
        }
    }

    private fun bestEffortDelete(storage: StorageService, path: String) {
        try {
            storage.delete(path)
        } catch (_: Exception) {
            // The original failure is the one that must propagate; the orphan is only best-effort cleanup.
        }
    }
}
