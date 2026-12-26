package com.wutsi.ndopify.sandbox

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

/**
 * A local mock of ndopify-server for demos and acceptance checks (PRD-005): Partner Central runs unchanged against it.
 * It is never deployed, listens on the loopback interface only, and answers from an in-memory world that a write never
 * changes.
 */
@SpringBootApplication
class SandboxApplication

fun main(args: Array<String>) {
    runApplication<SandboxApplication>(*args)
}
