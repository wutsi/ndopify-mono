package com.wutsi.ndopify.contract.server.mail

import com.wutsi.ndopify.contract.dto.ContractType

/** The French label of a contract's type, shared by its e-mails. */
object ContractMailLabels {
    fun type(type: ContractType): String = when (type) {
        ContractType.SEARCH -> "Mandat de recherche"
        ContractType.LISTING -> "Mandat de mise en location"
        ContractType.SALE_SEARCH -> "Mandat de recherche (achat)"
        ContractType.SALE_LISTING -> "Mandat de vente"
        ContractType.LEASE_AGREEMENT -> "Contrat de bail"
        else -> "Contrat"
    }
}
