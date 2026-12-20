package com.wutsi.ndopify.onboarding.server.domain

/**
 * The step of the property-onboarding conversation a draft is waiting on. [FACTS] stays the stored name of the rooms
 * question so existing drafts resume there; [FACTS_BATHROOMS] and [FACTS_AREA] complete the key-facts prompt.
 */
enum class OnboardingStep {
    UNKNOWN,
    PROPERTY_TYPE,
    PROPERTY_TYPE_MORE,
    TRANSACTION,
    CITY,
    CITY_LIST,
    NEIGHBOURHOOD_SECTOR,
    NEIGHBOURHOOD_LIST,
    FACTS,
    FACTS_BATHROOMS,
    FACTS_AREA,
    RENT,
    SALE_PRICE,
    DEPOSIT,
    ADVANCE,
    LEASE_TERM,
    AVAILABILITY,
    AVAILABILITY_DATE,
    OWNER_FIRST_NAME,
    OWNER_LAST_NAME,
    OWNER_EMAIL,
    OWNER_WHATSAPP,
    PHOTOS,
    RECAP,
    EDIT_PICKER,
}
