package com.wutsi.ndopify.cli

/** One filter flag: the API's kebab-case query parameter, repeatable only for a `List` field. */
data class Filter(val name: String, val repeatable: Boolean)

/** One business entity the CLI can read: its name, its API path and the reads (and filters) the API offers. */
data class Entity(
    val name: String,
    val path: String,
    val searchable: Boolean,
    val gettable: Boolean,
    val numericId: Boolean = true,
    val filters: List<Filter> = emptyList(),
)

/**
 * The CLI's contract with the API's query names, and the single place an entity, a path or a filter is added: the
 * filter names are the `Search<Entity>Request` parameters (kebab-case), the paths are the API's own. A `List` field is
 * repeatable, a scalar refuses a repeated flag. [MAX_LIMIT] is the server's row cap (`OffsetLimitPageRequest`), so a
 * search never asks for more than it returns.
 */
object Entities {
    const val MAX_LIMIT = 100

    private fun list(name: String) = Filter(name, repeatable = true)

    private fun scalar(name: String) = Filter(name, repeatable = false)

    val ALL: List<Entity> = listOf(
        Entity(
            "agents", "/v1/agents", true, true,
            filters = listOf(
                list("id"), list("party-id"), scalar("city-id"), list("neighborhood-id"),
                scalar("mobile-money-number"), list("kyc-status"),
            ),
        ),
        Entity("parties", "/v1/parties", true, false, filters = listOf(list("id"), scalar("email"))),
        Entity("customers", "/v1/customers", true, true, filters = listOf(list("id"), list("party-id"))),
        Entity("users", "/v1/users", false, true),
        Entity(
            "mandates", "/v1/mandates", true, true,
            filters = listOf(
                list("id"), list("agent-id"), list("customer-id"), list("city-id"), list("neighborhood-id"),
                scalar("mandate-type"), scalar("listing-type"), list("status"), scalar("offered-to"),
            ),
        ),
        Entity(
            "assignments", "/v1/assignments", true, true,
            filters = listOf(list("id"), list("agent-id"), list("mandate-id"), list("status")),
        ),
        Entity(
            "listings", "/v1/listings", true, true,
            filters = listOf(
                list("id"), list("mandate-id"), scalar("agent-id"), scalar("property-category"),
                scalar("listing-type"), list("property-type"), list("status"), scalar("city-id"),
                list("neighborhood-id"), scalar("furniture-type"), scalar("min-price"), scalar("max-price"),
                scalar("available-from"), scalar("rooms"),
            ),
        ),
        Entity(
            "matches", "/v1/matches", true, true,
            filters = listOf(list("mandate-id"), list("listing-id"), list("status")),
        ),
        Entity(
            "visits", "/v1/visits", true, true,
            filters = listOf(
                list("mandate-id"), list("match-id"), list("listing-id"), list("agent-id"),
                list("customer-id"), list("status"), scalar("scheduled-from"), scalar("scheduled-to"),
            ),
        ),
        Entity(
            "offers", "/v1/offers", true, true,
            filters = listOf(scalar("mandate-id"), scalar("listing-mandate-id")),
        ),
        Entity(
            "contracts", "/v1/contracts", true, true, numericId = false,
            filters = listOf(list("id"), list("status"), list("party-id"), list("contract-party-id")),
        ),
    )

    fun find(name: String): Entity? = ALL.firstOrNull { it.name == name }
}
