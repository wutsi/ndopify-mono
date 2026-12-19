package com.wutsi.ndopify.onboarding.server.domain

/** The step of the property-onboarding conversation a draft is waiting on. */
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
