package com.wutsi.ndopify.contract.dto

import java.time.LocalDate

/**
 * Replaces every editable field of a draft Lease agreement: the entered lease fields, the automatic renewal option
 * and the [version] the Agent read (a stale one is refused, never overwritten). A blank optional field clears it.
 */
data class UpdateLeaseAgreementRequest(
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
    val version: Long = 0,
)
