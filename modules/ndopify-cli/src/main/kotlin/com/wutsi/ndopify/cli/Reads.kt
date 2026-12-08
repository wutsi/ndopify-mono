package com.wutsi.ndopify.cli

/** A parsed read request: a [Search] with its filters and page, or a [Get] of one record, each with its output form. */
sealed interface ReadRequest {
    val pretty: Boolean

    data class Search(
        val entity: Entity,
        val filters: Map<String, List<String>>,
        val limit: Int,
        val offset: Int,
        override val pretty: Boolean,
    ) : ReadRequest

    data class Get(val entity: Entity, val id: String, override val pretty: Boolean) : ReadRequest
}

/**
 * Parses `search <entity> --limit <n> [--offset <n>] [--<filter> <value>]… [--pretty]` and
 * `get <entity> <id> [--pretty]` into a [ReadRequest]. Every problem is one [CliException] message the CLI prints
 * before any server call: an unknown entity or filter, a read the entity does not offer, a missing or out-of-range
 * page, a repeated scalar filter and a repeated option. [Entities.MAX_LIMIT] bounds a search so it cannot become an
 * export; `--offset` defaults to 0.
 */
object ReadParser {
    fun parse(args: List<String>): ReadRequest = when (args.firstOrNull()) {
        "search" -> search(args.drop(1))
        "get" -> get(args.drop(1))
        else -> throw CliException("unknown command: ${args.firstOrNull().orEmpty()}")
    }

    private fun search(args: List<String>): ReadRequest.Search {
        val entity = entity(args.firstOrNull(), args.firstOrNull()?.let { Entities.find(it) })
        if (!entity.searchable) {
            throw CliException("${entity.name} cannot be searched")
        }

        var limit: Int? = null
        var offset = 0
        var offsetSet = false
        var pretty = false
        val filters = linkedMapOf<String, MutableList<String>>()
        var i = 1
        while (i < args.size) {
            val flag = args[i]
            if (!flag.startsWith("--")) {
                throw CliException("unexpected argument: $flag")
            }
            when (flag) {
                "--limit" -> {
                    if (limit != null) throw CliException("duplicate option: --limit")
                    val value = valueAfter(args, i)
                    limit = value.toIntOrNull()?.takeIf { it in 1..Entities.MAX_LIMIT }
                        ?: throw CliException("invalid --limit: $value")
                    i += 2
                }
                "--offset" -> {
                    if (offsetSet) throw CliException("duplicate option: --offset")
                    val value = valueAfter(args, i)
                    offset = value.toIntOrNull()?.takeIf { it >= 0 }
                        ?: throw CliException("invalid --offset: $value")
                    offsetSet = true
                    i += 2
                }
                "--pretty" -> {
                    if (pretty) throw CliException("duplicate option: --pretty")
                    pretty = true
                    i += 1
                }
                else -> {
                    val filter = entity.filters.firstOrNull { "--${it.name}" == flag }
                        ?: throw CliException("unknown filter for ${entity.name}: $flag")
                    val value = valueAfter(args, i)
                    val values = filters.getOrPut(filter.name) { mutableListOf() }
                    if (values.isNotEmpty() && !filter.repeatable) {
                        throw CliException("duplicate filter: $flag")
                    }
                    values += value
                    i += 2
                }
            }
        }
        return ReadRequest.Search(
            entity = entity,
            filters = filters,
            limit = limit ?: throw CliException("missing --limit: 1..${Entities.MAX_LIMIT}"),
            offset = offset,
            pretty = pretty,
        )
    }

    private fun get(args: List<String>): ReadRequest.Get {
        val entity = entity(args.firstOrNull(), args.firstOrNull()?.let { Entities.find(it) })
        if (!entity.gettable) {
            throw CliException("${entity.name} cannot be read by id")
        }

        var id: String? = null
        var pretty = false
        var i = 1
        while (i < args.size) {
            val token = args[i]
            when {
                token == "--pretty" -> {
                    if (pretty) throw CliException("duplicate option: --pretty")
                    pretty = true
                    i += 1
                }
                token.startsWith("--") -> throw CliException("unknown option: $token")
                id == null -> {
                    id = token
                    i += 1
                }
                else -> throw CliException("unexpected argument: $token")
            }
        }
        val value = id ?: throw CliException("missing id: the record's id")
        if (entity.numericId) {
            value.toLongOrNull()?.takeIf { it > 0 } ?: throw CliException("invalid id: $value")
        }
        return ReadRequest.Get(entity, value, pretty)
    }

    private fun entity(name: String?, found: Entity?): Entity =
        found ?: throw CliException("unknown entity: ${name.orEmpty()}")

    private fun valueAfter(args: List<String>, index: Int): String =
        args.getOrNull(index + 1) ?: throw CliException("missing value for ${args[index]}")
}

/**
 * Renders a read's response for standard output. The default is the API's own JSON, trimmed and otherwise unchanged —
 * scripts depend on it; `--pretty` indents the same values (two spaces), converting and reordering nothing. A body
 * that is not JSON (pretty mode) or is empty is one [CliException] line.
 */
object ReadViews {
    fun render(body: String, pretty: Boolean): String {
        val compact = body.trim()
        if (compact.isEmpty()) {
            throw CliException("the server returned an empty body")
        }
        if (!pretty) {
            return compact
        }
        return try {
            jsonMapper.readTree(compact).toPrettyString()
        } catch (ex: Exception) {
            throw CliException("the server returned a body that is not JSON")
        }
    }
}
