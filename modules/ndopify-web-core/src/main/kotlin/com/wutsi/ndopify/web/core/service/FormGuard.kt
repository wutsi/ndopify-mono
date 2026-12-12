package com.wutsi.ndopify.web.core.service

import jakarta.servlet.http.HttpSession

/**
 * The public forms' shared anti-bot heuristic: a honeypot field no person fills, and a minimum time to fill the form.
 * A suspected bot is shown the form's usual confirmation and nothing is created, so a script can't tell which check
 * stopped it. It is a simple-bot filter, not a security boundary: a direct API caller can forge or omit both, and the
 * server's own daily cap remains that boundary.
 *
 * [MIN_FILL_MILLIS] is the one threshold: both web apps reference it, none restates the number. A wizard's start lives
 * in its HTTP session ([markStart]/[startOf]), so the `Pending<Thing>` answers stay untouched; the listing form posts
 * its own start instead. An unknown start (`0`) is not evidence and never refuses a visitor.
 */
object FormGuard {
    /** The minimum time, in milliseconds, between a form's first render and a submission a person filled. */
    const val MIN_FILL_MILLIS: Long = 3_000L

    /** True when the honeypot field carries anything but blanks: a suspected bot. */
    fun isHoneypotFilled(value: String?): Boolean = !value.isNullOrBlank()

    /**
     * True when [startedAt] is known and [now] is less than [MIN_FILL_MILLIS] after it: a submission too fast for a
     * person. An unknown start (`0`) is not evidence: it fails open and never refuses a real visitor whose session
     * lost its start.
     */
    fun isTooFast(startedAt: Long, now: Long): Boolean =
        startedAt > 0 && now - startedAt < MIN_FILL_MILLIS

    /** Records a wizard's first render time under [key]; a later call keeps the first mark. */
    fun markStart(session: HttpSession, key: String, now: Long) {
        if (session.getAttribute(key) == null) session.setAttribute(key, now)
    }

    /** The wizard's first render time under [key], or `0` when the session never recorded one. */
    fun startOf(session: HttpSession, key: String): Long =
        (session.getAttribute(key) as? Long) ?: 0L
}
