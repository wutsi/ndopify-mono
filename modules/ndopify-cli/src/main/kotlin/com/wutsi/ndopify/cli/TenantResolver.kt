package com.wutsi.ndopify.cli

/**
 * Resolves `--tenant` to a tenant id: digits are the id and make no call; anything else is a domain name matched
 * case-insensitively against the public tenant list. An unknown or ambiguous value stops the CLI with one line.
 */
class TenantResolver(private val client: ApiClient) {
    fun resolve(value: String): Long {
        if (value.isNotEmpty() && value.all { it in '0'..'9' }) {
            return value.toLongOrNull() ?: throw CliException("invalid tenant: $value")
        }
        val matches = client.tenants().filter { it.domainName.equals(value, ignoreCase = true) }
        return when (matches.size) {
            1 -> matches.first().id
            0 -> throw CliException("unknown tenant: $value")
            else -> throw CliException("ambiguous tenant: $value")
        }
    }
}
