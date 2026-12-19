package com.wutsi.ndopify.util.jpa

import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep
import com.wutsi.ndopify.party.dto.KycStatus
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EnumConverterTest {
    private val converter = KycStatusConverter()
    private val optional = PropertyTypeConverter()
    private val step = OnboardingStepConverter()

    @Test
    fun convertToDatabaseColumn() {
        assertEquals("VERIFIED", converter.convertToDatabaseColumn(KycStatus.VERIFIED))
    }

    @Test
    fun convertToDatabaseColumnNull() {
        assertNull(converter.convertToDatabaseColumn(null))
    }

    @Test
    fun convertToEntityAttribute() {
        assertEquals(KycStatus.VERIFIED, converter.convertToEntityAttribute("VERIFIED"))
    }

    @Test
    fun convertToEntityAttributeNull() {
        assertEquals(KycStatus.UNKNOWN, converter.convertToEntityAttribute(null))
    }

    @Test
    fun convertToEntityAttributeNotInEnum() {
        assertEquals(KycStatus.UNKNOWN, converter.convertToEntityAttribute("GALAXY"))
    }

    @Test
    fun convertToEntityAttributeOptional() {
        assertEquals(PropertyType.VILLA, optional.convertToEntityAttribute("VILLA"))
        assertNull(optional.convertToEntityAttribute(null))
        assertNull(optional.convertToEntityAttribute("GALAXY"))
    }

    @Test
    fun convertOnboardingStepToDatabaseColumn() {
        assertEquals("PROPERTY_TYPE", step.convertToDatabaseColumn(OnboardingStep.PROPERTY_TYPE))
        assertEquals("TRANSACTION", step.convertToDatabaseColumn(OnboardingStep.TRANSACTION))
        assertEquals("SALE_PRICE", step.convertToDatabaseColumn(OnboardingStep.SALE_PRICE))
        assertEquals("PHOTOS", step.convertToDatabaseColumn(OnboardingStep.PHOTOS))
        assertNull(step.convertToDatabaseColumn(null))
    }

    @Test
    fun convertOnboardingStepToEntityAttribute() {
        assertEquals(OnboardingStep.RECAP, step.convertToEntityAttribute("RECAP"))
        assertEquals(OnboardingStep.TRANSACTION, step.convertToEntityAttribute("TRANSACTION"))
        assertEquals(OnboardingStep.SALE_PRICE, step.convertToEntityAttribute("SALE_PRICE"))
        assertEquals(OnboardingStep.PHOTOS, step.convertToEntityAttribute("PHOTOS"))
        assertEquals(OnboardingStep.UNKNOWN, step.convertToEntityAttribute(null))
        assertEquals(OnboardingStep.UNKNOWN, step.convertToEntityAttribute("GALAXY"))
    }
}
