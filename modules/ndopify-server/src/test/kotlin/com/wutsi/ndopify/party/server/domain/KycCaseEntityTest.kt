package com.wutsi.ndopify.party.server.domain

import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class KycCaseEntityTest {
    @Test
    fun `equals and hashCode use the id only`() {
        val case = KycCaseEntity(id = "kyc-case-1", score = 10)
        assertEquals(case, case.copy(score = 20))
        assertEquals(case.hashCode(), case.copy(score = 20).hashCode())
        assertNotEquals(case, case.copy(id = "kyc-case-2"))

        val verification = KycVerificationEntity(id = "verification-1", score = 10)
        assertEquals(verification, verification.copy(score = 20))
        assertEquals(verification.hashCode(), verification.copy(score = 20).hashCode())
        assertNotEquals(verification, verification.copy(id = "verification-2"))

        val image = KycImageEntity(id = "kyc-image-1", path = "kyc/1.png")
        assertEquals(image, image.copy(path = "kyc/2.png"))
        assertEquals(image.hashCode(), image.copy(path = "kyc/2.png").hashCode())
        assertNotEquals(image, image.copy(id = "kyc-image-2"))

        assertNotEquals<Any>(case, verification)
        assertNotEquals<Any>(verification, image)
    }

    @Test
    fun `a transient verification is equal only to itself`() {
        val case = KycCaseEntity(id = "kyc-case-1")
        val now = Date(0)

        assertNotEquals(
            KycVerificationEntity(case = case, createdAt = now, modifiedAt = now),
            KycVerificationEntity(case = case, createdAt = now, modifiedAt = now),
        )
    }

    @Test
    fun `copy keeps the id and the fields it did not change`() {
        val image = KycImageEntity(id = "kyc-image-1", path = "kyc/1.png")

        val copy = image.copy(mimeType = "image/png")

        assertEquals("kyc-image-1", copy.id)
        assertEquals("kyc/1.png", copy.path)
        assertEquals("image/png", copy.mimeType)
    }
}
