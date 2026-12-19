package com.wutsi.ndopify.demo.world

import org.springframework.stereotype.Component
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.Date

/**
 * The demo's time base: every date of the world is relative to [startedAt], the instant the mock started, so a demo
 * always shows "joined 2 days ago" whatever the day. The world itself is a set of `val`s: no request changes it, and a
 * restart rebuilds the same world (AC4).
 */
@Component
class DemoWorld(clock: Clock) {
    val startedAt: Instant = clock.instant()

    fun daysAgo(n: Long): Date = Date.from(startedAt.minus(Duration.ofDays(n)))

    fun hoursAgo(n: Long): Date = Date.from(startedAt.minus(Duration.ofHours(n)))

    fun hoursFromNow(n: Long): Date = Date.from(startedAt.plus(Duration.ofHours(n)))

    fun daysFromNow(n: Long): Date = Date.from(startedAt.plus(Duration.ofDays(n)))
}
