package com.wutsi.ndopify.util.jpa

import com.wutsi.ndopify.listing.dto.PropertyCategory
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
        assertEquals("PROPERTY_CATEGORY", step.convertToDatabaseColumn(OnboardingStep.PROPERTY_CATEGORY))
        assertEquals("PROPERTY_TYPE", step.convertToDatabaseColumn(OnboardingStep.PROPERTY_TYPE))
        assertEquals("TRANSACTION", step.convertToDatabaseColumn(OnboardingStep.TRANSACTION))
        assertEquals("SALE_PRICE", step.convertToDatabaseColumn(OnboardingStep.SALE_PRICE))
        assertEquals("PHOTOS", step.convertToDatabaseColumn(OnboardingStep.PHOTOS))
        assertNull(step.convertToDatabaseColumn(null))
    }

    @Test
    fun convertOnboardingStepToEntityAttribute() {
        assertEquals(OnboardingStep.RECAP, step.convertToEntityAttribute("RECAP"))
        assertEquals(OnboardingStep.PROPERTY_CATEGORY, step.convertToEntityAttribute("PROPERTY_CATEGORY"))
        assertEquals(OnboardingStep.TRANSACTION, step.convertToEntityAttribute("TRANSACTION"))
        assertEquals(OnboardingStep.SALE_PRICE, step.convertToEntityAttribute("SALE_PRICE"))
        assertEquals(OnboardingStep.PHOTOS, step.convertToEntityAttribute("PHOTOS"))
        assertEquals(OnboardingStep.UNKNOWN, step.convertToEntityAttribute("PROPERTY_TYPE_MORE"))
        assertEquals(OnboardingStep.UNKNOWN, step.convertToEntityAttribute(null))
        assertEquals(OnboardingStep.UNKNOWN, step.convertToEntityAttribute("GALAXY"))
    }

    @Test
    fun convertPropertyCategory() {
        val category = PropertyCategoryConverter()
        assertEquals("COMMERCIAL", category.convertToDatabaseColumn(PropertyCategory.COMMERCIAL))
        assertEquals(PropertyCategory.RESIDENTIAL, category.convertToEntityAttribute("RESIDENTIAL"))
        assertNull(category.convertToDatabaseColumn(null))
        assertEquals(PropertyCategory.UNKNOWN, category.convertToEntityAttribute(null))
        assertEquals(PropertyCategory.UNKNOWN, category.convertToEntityAttribute("GALAXY"))

        val optional = OptionalPropertyCategoryConverter()
        assertEquals("COMMERCIAL", optional.convertToDatabaseColumn(PropertyCategory.COMMERCIAL))
        assertEquals(PropertyCategory.RESIDENTIAL, optional.convertToEntityAttribute("RESIDENTIAL"))
        assertNull(optional.convertToDatabaseColumn(null))
        assertNull(optional.convertToEntityAttribute(null))
        assertNull(optional.convertToEntityAttribute("GALAXY"))
    }
}
