package com.wutsi.ndopify.npc.ui.mandate

/**
 * The Lease agreement form's answers, as the listing Agent typed them. Every value stays a String so a hand-edited
 * post is a field error, never a binding failure; [autoRenewal] is the checkbox and [version] the draft's version
 * the edit form was rendered with.
 */
data class LeaseAgreementForm(
    val leaseStartDate: String = "",
    val ownerIdType: String = "",
    val ownerIdNumber: String = "",
    val renterIdType: String = "",
    val renterIdNumber: String = "",
    val permittedUse: String = "",
    val restrictions: String = "",
    val taxesBearer: String = "",
    val upkeepBearer: String = "",
    val structureBearer: String = "",
    val alterationsBearer: String = "",
    val utilitiesBearer: String = "",
    val specialConditions: String = "",
    val autoRenewal: Boolean = false,
    val version: String = "",
)
