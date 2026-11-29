package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.OwnershipLocation
import com.wutsi.ndopify.mandate.dto.OwnershipLocationStatus
import com.wutsi.ndopify.mandate.dto.OwnershipVerification
import com.wutsi.ndopify.mandate.dto.OwnershipVerificationReason
import com.wutsi.ndopify.mandate.dto.OwnershipVerificationStatus

/**
 * Words `GET /v1/mandates/{id}/ownership` (#297) as the approved prototype does, into an [OwnershipSectionView]. The
 * page only words the verdict; it never re-derives it from the documents. A null verdict or an `UNKNOWN` status is
 * the section's own "unavailable", never an empty FAILED block: `UNKNOWN` is the DTO's default and is never returned.
 *
 * The copy is the prototype's: one sentence per failed reason, the piece in bold and its cause, a generic line for a
 * code this page doesn't know yet. A missing piece reads as not added yet, never as a failed check. The how to fix it
 * lives on the document page; the intro links the Documents section. Only `VERIFIED` and `FAILED` carry a status pill:
 * `PENDING` already has its info block, and a pill *En cours* on a mandate with no document yet said nothing.
 */
object MandateOwnershipViews {
    private const val MISSING_ID =
        "Il manque la pièce d'identité du propriétaire : une carte nationale d'identité (recto et verso) ou un " +
            "passeport, à son nom."
    private const val MISSING_DOCUMENT =
        "Il manque le document de propriété : un titre foncier ou un certificat de propriété, à son nom."
    private const val MISSING_OTHER =
        "Une pièce manque pour vérifier le propriétaire : vérifiez les documents du mandat."
    private const val WAITING =
        "La lecture des pièces est en cours : la vérification se fera d'elle-même dès qu'elles seront analysées."
    private const val ADD_DOCUMENTS = "Ajouter ces pièces dans Documents"
    private const val SEE_DOCUMENTS = "Voir les documents"

    private const val OVERRIDDEN_TAG = "Vérifiée par Ndopify"
    private const val OVERRIDDEN_TEXT = "Ndopify a vérifié le propriétaire après examen de sa situation."

    private const val ID_CHECK = "La pièce d'identité"
    private const val DOCUMENT_CHECK = "Le document de propriété"
    private const val TITLE_CHECK = "Le titre"

    private const val LOCATION_HINT =
        "La localité du titre n'a pas pu être rattachée à une ville connue : vérifiez que le titre et le mandat " +
            "désignent le même bien."
    private const val LOCATION_ACTION = "Vérifier le titre dans Documents"
    private const val UNKNOWN_PLACE = "non précisée"
    private const val PROPERTY_MISMATCH = "OWNERSHIP_PROPERTY_MISMATCH"

    private val TAGS = mapOf(
        OwnershipVerificationStatus.VERIFIED to ("Vérifié" to "success"),
        OwnershipVerificationStatus.FAILED to ("Non vérifié" to "warning"),
    )

    private data class Wording(val check: String, val text: String)

    private val REASON_WORDING = mapOf(
        "OWNERSHIP_ID_MISSING" to Wording(ID_CHECK, "n'a pas encore été ajoutée."),
        "OWNERSHIP_ID_EXPIRED" to Wording(ID_CHECK, "est expirée."),
        "OWNERSHIP_ID_UNUSABLE" to Wording(ID_CHECK, "n'a pas pu être vérifiée."),
        "OWNERSHIP_ID_NAME_MISMATCH" to Wording(ID_CHECK, "n'est pas au nom du propriétaire."),
        "OWNERSHIP_DOCUMENT_MISSING" to Wording(DOCUMENT_CHECK, "n'a pas encore été ajouté."),
        "OWNERSHIP_DOCUMENT_UNUSABLE" to Wording(DOCUMENT_CHECK, "n'a pas pu être vérifié."),
        "OWNERSHIP_DOCUMENT_NAME_MISMATCH" to Wording(DOCUMENT_CHECK, "ne désigne pas le propriétaire."),
    )

    private val REASON_OTHER = Wording("Un document", "n'a pas pu être vérifié.")

    /** [verification] null when the read failed; [listingId] the mandate's listing, null when it has none. */
    fun section(
        mandate: Mandate,
        verification: OwnershipVerification?,
        listingId: Long?,
    ): OwnershipSectionView {
        val owner = MandateRules.words(mandate.mandateType, mandate.listingType).the
        val status = verification?.status ?: OwnershipVerificationStatus.UNKNOWN
        val overridden = status == OwnershipVerificationStatus.VERIFIED && verification?.overridden == true
        val intro = if (overridden) "Ndopify vérifie que $owner est bien le propriétaire du bien." else null
        if (verification == null || status == OwnershipVerificationStatus.UNKNOWN) {
            return OwnershipSectionView(
                status = OwnershipVerificationStatus.UNKNOWN,
                unavailable = true,
                tagLabel = null,
                tagStyle = null,
                overridden = false,
                overriddenText = null,
                intro = intro,
                missing = emptyList(),
                waiting = null,
                documentsLabel = null,
                reasons = emptyList(),
                listingId = null,
                location = null,
            )
        }
        val tag = TAGS[status]
        val pending = status == OwnershipVerificationStatus.PENDING
        val waiting = pending && verification.reasons.isEmpty()
        val location = verification.location
        val places = places(location)
        val mismatchPlaces = if (location.status == OwnershipLocationStatus.MISMATCH) places else null
        return OwnershipSectionView(
            status = status,
            unavailable = false,
            tagLabel = if (overridden) OVERRIDDEN_TAG else tag?.first,
            tagStyle = if (overridden) "success" else tag?.second,
            overridden = overridden,
            overriddenText = if (overridden) OVERRIDDEN_TEXT else null,
            intro = intro,
            missing = if (pending && !waiting) verification.reasons.map(::missing) else emptyList(),
            waiting = if (waiting) WAITING else null,
            documentsLabel = when {
                !pending -> null
                waiting -> SEE_DOCUMENTS
                else -> ADD_DOCUMENTS
            },
            reasons = if (status == OwnershipVerificationStatus.FAILED) {
                verification.reasons.map { reason(reason = it, mismatchPlaces = mismatchPlaces) }
            } else {
                emptyList()
            },
            listingId = listingId.takeIf { status == OwnershipVerificationStatus.VERIFIED },
            location = if (location.status == OwnershipLocationStatus.UNRESOLVED) {
                places?.let { OwnershipLocationView(it, LOCATION_HINT, LOCATION_ACTION) }
            } else {
                null
            },
        )
    }

    /** A PENDING reason: the piece the verdict found missing, and what counts for it. */
    private fun missing(reason: OwnershipVerificationReason): String = when (reason.code) {
        "OWNERSHIP_ID_MISSING" -> MISSING_ID
        "OWNERSHIP_DOCUMENT_MISSING" -> MISSING_DOCUMENT
        else -> MISSING_OTHER
    }

    private fun reason(
        reason: OwnershipVerificationReason,
        mismatchPlaces: OwnershipPlacesView?,
    ): OwnershipReasonView =
        if (reason.code == PROPERTY_MISMATCH) {
            OwnershipReasonView(
                check = TITLE_CHECK,
                text = mismatchPlaces
                    ?.let { "désigne un bien à ${it.documentLocality}, le mandat à ${it.mandateCity}." }
                    ?: "désigne un bien dans une autre ville que celle du mandat.",
            )
        } else {
            val wording = REASON_WORDING[reason.code] ?: REASON_OTHER
            OwnershipReasonView(wording.check, wording.text)
        }

    /** The two display names, a blank one reads "non précisée"; null when both are blank. */
    private fun places(location: OwnershipLocation): OwnershipPlacesView? =
        if (location.mandateCity.isBlank() && location.documentLocality.isBlank()) {
            null
        } else {
            OwnershipPlacesView(
                location.mandateCity.ifBlank { UNKNOWN_PLACE },
                location.documentLocality.ifBlank { UNKNOWN_PLACE },
            )
        }
}
