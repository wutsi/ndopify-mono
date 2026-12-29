package com.wutsi.ndopify.contract.dto

import java.time.LocalDate

/**
 * The fields the listing Agent enters on a Lease agreement, null when not yet entered: the proof of identity of the
 * Owner and the Renter, the Property's permitted use and restrictions, who bears each charge, the particular
 * conditions and the lease's start date. The charges are null until entered; the server stores the approved defaults
 * for an omitted bearer.
 */
data class LeaseAgreement(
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
)
