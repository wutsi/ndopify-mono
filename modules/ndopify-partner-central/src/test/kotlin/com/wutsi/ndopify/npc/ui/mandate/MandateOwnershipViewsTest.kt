package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.dto.OwnershipLocation
import com.wutsi.ndopify.mandate.dto.OwnershipLocationStatus
import com.wutsi.ndopify.mandate.dto.OwnershipVerification
import com.wutsi.ndopify.mandate.dto.OwnershipVerificationReason
import com.wutsi.ndopify.mandate.dto.OwnershipVerificationStatus.FAILED
import com.wutsi.ndopify.mandate.dto.OwnershipVerificationStatus.PENDING
import com.wutsi.ndopify.mandate.dto.OwnershipVerificationStatus.VERIFIED
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MandateOwnershipViewsTest {
    private val mandate = Mandate(
        id = 301,
        status = MandateStatus.APPROVED,
        mandateType = MandateType.LISTING,
        listingType = ListingType.SALE,
    )

    @Test
    fun `pending names the missing pieces`() {
        val view = MandateOwnershipViews.section(
            mandate,
            OwnershipVerification(PENDING, listOf(reason("OWNERSHIP_ID_MISSING"), reason("OWNERSHIP_DOCUMENT_MISSING"))),
            listingId = null,
        )

        assertNull(view.tagLabel)
        assertNull(view.tagStyle)
        assertEquals(
            listOf(
                "Pièce d'identité : carte nationale d'identité (recto et verso) ou passeport, " +
                    "au nom du propriétaire.",
                "Document de propriété : titre foncier ou certificat de propriété, à son nom.",
            ),
            view.missing,
        )
        assertNull(view.documentsLabel)
        assertNull(view.waiting)
        assertTrue(view.reasons.isEmpty())
    }

    @Test
    fun `pending with an unknown reason code names the generic missing piece, never the reading sentence`() {
        val view = MandateOwnershipViews.section(
            mandate,
            OwnershipVerification(PENDING, listOf(reason("OWNERSHIP_UNKNOWN_CHECK"))),
            listingId = null,
        )

        assertEquals(
            listOf("Une pièce manque pour vérifier le propriétaire : vérifiez les documents du mandat."),
            view.missing,
        )
        assertNull(view.waiting)
        assertNull(view.documentsLabel)
        assertTrue(view.reasons.isEmpty())
    }

    @Test
    fun `pending with no reason is in flight`() {
        val view = MandateOwnershipViews.section(mandate, OwnershipVerification(PENDING), null)

        assertNull(view.tagLabel)
        assertNull(view.tagStyle)
        assertTrue(view.missing.isEmpty())
        assertEquals(
            "La lecture des pièces est en cours. La vérification suivra automatiquement.",
            view.waiting,
        )
        assertEquals("Voir les documents", view.documentsLabel)
    }

    @Test
    fun `verified has no date and links the listing`() {
        val view = MandateOwnershipViews.section(mandate, OwnershipVerification(VERIFIED), 501)

        assertEquals("Vérifié", view.tagLabel)
        assertEquals("success", view.tagStyle)
        assertEquals(501L, view.listingId)
        assertTrue(view.reasons.isEmpty())
        assertFalse(view.overridden)
        assertNull(view.overriddenText)
        assertNull(view.intro)
        // The verdict has no timestamp: the copy carries no date.
        assertFalse(Regex("\\d{2}/\\d{2}/\\d{4}").containsMatchIn(view.toString()))
    }

    @Test
    fun `an overridden verified verdict has its own pill and copy`() {
        val view = MandateOwnershipViews.section(
            mandate,
            OwnershipVerification(VERIFIED, emptyList(), overridden = true),
            listingId = 501,
        )

        assertEquals("Vérifiée par Ndopify", view.tagLabel)
        assertEquals("success", view.tagStyle)
        assertTrue(view.overridden)
        assertEquals("Ndopify a vérifié le propriétaire après examen de sa situation.", view.overriddenText)
        assertEquals(
            "Ndopify vérifie que le vendeur est bien le propriétaire du bien.",
            view.intro,
        )
        assertEquals(501L, view.listingId)
        assertTrue(view.reasons.isEmpty())
    }

    @Test
    fun `each failed reason is one sentence with the piece in bold`() {
        val view = MandateOwnershipViews.section(
            mandate,
            OwnershipVerification(
                FAILED,
                listOf(
                    reason("OWNERSHIP_ID_EXPIRED"),
                    reason("OWNERSHIP_ID_UNUSABLE"),
                    reason("OWNERSHIP_ID_NAME_MISMATCH"),
                    reason("OWNERSHIP_DOCUMENT_UNUSABLE"),
                    reason("OWNERSHIP_DOCUMENT_NAME_MISMATCH"),
                ),
            ),
            null,
        )

        assertEquals("Non vérifié", view.tagLabel)
        assertEquals("warning", view.tagStyle)
        assertEquals(
            listOf(
                "La pièce d'identité" to "est expirée.",
                "La pièce d'identité" to "n'a pas pu être vérifiée.",
                "La pièce d'identité" to "n'est pas au nom du propriétaire.",
                "Le document de propriété" to "n'a pas pu être vérifié.",
                "Le document de propriété" to "ne désigne pas le propriétaire.",
            ),
            view.reasons.map { it.check to it.text },
        )
    }

    @Test
    fun `a missing piece on a failed verdict reads as missing, not as a failed check`() {
        val view = MandateOwnershipViews.section(
            mandate,
            OwnershipVerification(
                FAILED,
                listOf(
                    reason("OWNERSHIP_ID_UNUSABLE"),
                    reason("OWNERSHIP_DOCUMENT_MISSING"),
                ),
            ),
            null,
        )

        assertEquals(
            listOf(
                "La pièce d'identité" to "n'a pas pu être vérifiée.",
                "Le document de propriété" to "n'a pas encore été ajouté.",
            ),
            view.reasons.map { it.check to it.text },
        )
    }

    @Test
    fun `a missing identity on a failed verdict reads as missing`() {
        val view = MandateOwnershipViews.section(
            mandate,
            OwnershipVerification(
                FAILED,
                listOf(
                    reason("OWNERSHIP_ID_MISSING"),
                    reason("OWNERSHIP_DOCUMENT_UNUSABLE"),
                ),
            ),
            null,
        )

        assertEquals(
            listOf(
                "La pièce d'identité" to "n'a pas encore été ajoutée.",
                "Le document de propriété" to "n'a pas pu être vérifié.",
            ),
            view.reasons.map { it.check to it.text },
        )
    }

    @Test
    fun `an unknown code reads the generic line with no kind`() {
        val view = MandateOwnershipViews.section(
            mandate,
            OwnershipVerification(FAILED, listOf(reason("OWNERSHIP_NEW"))),
            null,
        )

        assertEquals("Un document", view.reasons[0].check)
        assertEquals("n'a pas pu être vérifié.", view.reasons[0].text)
    }

    @Test
    fun `an unavailable verdict has no tag and no reason`() {
        val nulled = MandateOwnershipViews.section(mandate, null, null)
        val unknown = MandateOwnershipViews.section(mandate, OwnershipVerification(), null)

        for (view in listOf(nulled, unknown)) {
            assertTrue(view.unavailable)
            assertNull(view.tagLabel)
            assertNull(view.tagStyle)
            assertTrue(view.reasons.isEmpty())
            assertTrue(view.missing.isEmpty())
        }
    }

    @Test
    fun `the intro names the owner`() {
        assertNull(MandateOwnershipViews.section(mandate, OwnershipVerification(VERIFIED), null).intro)
        assertNull(
            MandateOwnershipViews.section(
                mandate.copy(listingType = ListingType.RENTAL),
                OwnershipVerification(VERIFIED),
                null,
            ).intro,
        )
        assertEquals(
            "Ndopify vérifie que le vendeur est bien le propriétaire du bien.",
            MandateOwnershipViews.section(
                mandate,
                OwnershipVerification(VERIFIED, emptyList(), overridden = true),
                null,
            ).intro,
        )
        assertEquals(
            "Ndopify vérifie que le bailleur est bien le propriétaire du bien.",
            MandateOwnershipViews.section(
                mandate.copy(listingType = ListingType.RENTAL),
                OwnershipVerification(VERIFIED, emptyList(), overridden = true),
                null,
            ).intro,
        )
    }

    @Test
    fun `an unresolved comparison adds the neutral hint`() {
        val view = section(
            OwnershipVerification(
                VERIFIED,
                location = OwnershipLocation("Yaounde", "Bonabéri", OwnershipLocationStatus.UNRESOLVED),
            ),
        )

        assertEquals(OwnershipPlacesView("Yaounde", "Bonabéri"), view.location!!.places)
        assertEquals(
            "La localité du titre n'a pas pu être rattachée à une ville connue : vérifiez que le titre et le mandat " +
                "désignent le même bien.",
            view.location!!.text,
        )
        assertEquals("Vérifier le titre dans Documents", view.location!!.action)
    }

    @Test
    fun `a blank place reads non precisée`() {
        val view = section(
            OwnershipVerification(
                VERIFIED,
                location = OwnershipLocation("", "Bonabéri", OwnershipLocationStatus.UNRESOLVED),
            ),
        )

        assertEquals("non précisée", view.location!!.places.mandateCity)
        assertEquals("Bonabéri", view.location!!.places.documentLocality)
    }

    @Test
    fun `both places blank shows no hint`() {
        val view = section(
            OwnershipVerification(VERIFIED, location = OwnershipLocation("", "", OwnershipLocationStatus.UNRESOLVED)),
        )

        assertNull(view.location)
    }

    @Test
    fun `a match and an unknown comparison add no hint`() {
        assertNull(
            section(
                OwnershipVerification(VERIFIED, location = OwnershipLocation("Yaounde", "Yaounde", OwnershipLocationStatus.MATCH)),
            ).location,
        )
        assertNull(section(OwnershipVerification(VERIFIED)).location)
    }

    @Test
    fun `a property mismatch shows the places in its reason`() {
        val view = section(
            OwnershipVerification(
                FAILED,
                listOf(reason("OWNERSHIP_PROPERTY_MISMATCH")),
                location = OwnershipLocation("Douala", "Yaoundé", OwnershipLocationStatus.MISMATCH),
            ),
        )

        assertEquals("Le titre", view.reasons[0].check)
        assertEquals("désigne un bien à Yaoundé, le mandat à Douala.", view.reasons[0].text)
        assertNull(view.location)
    }

    private fun reason(code: String, details: List<String> = emptyList()) = OwnershipVerificationReason(code, details)

    private fun section(verification: OwnershipVerification) =
        MandateOwnershipViews.section(mandate, verification, null)
}
