package com.wutsi.ndopify.contract.dto

import java.time.LocalDate

/**
 * Creates a draft Lease agreement on the listing mandate's current accepted Offer: the entered lease fields and the
 * chosen automatic renewal (off by default). Every field is optional: a draft may stay incomplete.
 */
data class CreateLeaseAgreementRequest(
    val leaseStartDate: LocalDate? = null,
    val ownerIdType: ProofOfIdentityType? = null,
    val ownerIdNumber: String? = null,
    val renterIdType: ProofOfIdentityType? = null,
    val renterIdNumber: String? = null,
    val permittedUse: String? = null,
    val restrictions: String? = null,
    val taxesBearer: LeaseChargeBearer? = null,
    val upkeepBearer: LeaseChargeBearer? = null,
    val structureBearer: LeaseChargeBearer? = null,
    val alterationsBearer: LeaseChargeBearer? = null,
    val utilitiesBearer: LeaseChargeBearer? = null,
    val specialConditions: String? = null,
    val autoRenewal: Boolean = false,
)
