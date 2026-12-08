package com.wutsi.ndopify.mandate.server.service.document

/**
 * Masks an identity document's number to the marker and its last four characters, for projection only.
 *
 * The stored extraction keeps what the model read — the raw `DocumentData` never leaves the server — but no client
 * receives the full number: [mask] removes every whitespace character, then keeps the last four characters with the
 * account mask's marker. A number with fewer than four non-whitespace characters has no mask rather than a partial
 * one, so [mask] returns null and the caller projects no `number` field.
 */
object IdentityNumberMask {
    /** The masked form of an identity number: a marker, then its last four non-whitespace characters. */
    private const val MASK = "•••• "

    /** [value] masked to its last four non-whitespace characters; null when it has fewer than four. */
    fun mask(value: String?): String? {
        val compact = value.orEmpty().filterNot { it.isWhitespace() }
        return if (compact.length >= 4) MASK + compact.takeLast(4) else null
    }
}
