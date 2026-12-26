package com.wutsi.ndopify.sandbox.world

import com.wutsi.ndopify.refdata.dto.Tenant

/**
 * The sandbox's only tenant. Its id is in no seed of ndopify-server (pinned by `SandboxIsolationTest`), so a sandbox token
 * names a tenant that no real server knows. Its formats are the local seed's (`V1_2_1__refdata-tenant.sql`), and its
 * portal URLs the apps' local ones, which is how each app resolves its tenant from the request URL.
 */
object SandboxTenant {
    const val ID = 9999L
    const val PARTNER_CENTRAL_URL = "http://localhost:8081"
    const val PUBLIC_PORTAL_URL = "http://localhost:8082"
    const val E_SIGNATURE_PORTAL_URL = "http://localhost:8083"

    fun tenant(): Tenant = Tenant(
        id = ID,
        name = "Ndopify (démo)",
        domainName = "localhost",
        countryCode = "CM",
        currencyCode = "XAF",
        locales = listOf("fr-CM", "en-CM"),
        currencySymbol = "FCFA",
        numberFormat = "#,###,##0.00",
        monetaryFormat = "#,###,##0 FCFA",
        dateTimeFormat = "dd MMM yyyy HH:mm",
        dateFormat = "dd MMM yyyy",
        timeFormat = "HH:mm",
        timeZone = "Africa/Douala",
        logoUrl = "https://com-wutsi-ndopify-test.s3.us-east-1.amazonaws.com/www/assets/images/logo.png",
        iconUrl = "https://com-wutsi-ndopify-test.s3.us-east-1.amazonaws.com/www/assets/images/icon.png",
        active = true,
        partnerCentralUrl = PARTNER_CENTRAL_URL,
        publicPortalUrl = PUBLIC_PORTAL_URL,
        eSignaturePortalUrl = E_SIGNATURE_PORTAL_URL,
    )
}
