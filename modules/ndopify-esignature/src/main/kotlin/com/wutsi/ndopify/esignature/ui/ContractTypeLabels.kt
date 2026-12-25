package com.wutsi.ndopify.esignature.ui

import com.wutsi.ndopify.contract.dto.ContractType

/** The French label of a contract's type, as the contract e-mails name it; shared by the sign and contract pages. */
object ContractTypeLabels {
    private val TYPES = mapOf(
        ContractType.SEARCH to "Mandat de recherche",
        ContractType.LISTING to "Mandat de mise en location",
        ContractType.SALE_SEARCH to "Mandat de recherche (achat)",
        ContractType.SALE_LISTING to "Mandat de vente",
        ContractType.LEASE_AGREEMENT to "Contrat de bail",
    )

    fun of(type: ContractType): String = TYPES[type] ?: "Contrat"
}
