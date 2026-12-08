package com.wutsi.ndopify.cli

import java.nio.charset.StandardCharsets

/**
 * The agent skill embedded in the CLI jar.
 *
 * The shaded jar carries `/skills/ndopify/SKILL.md`; [text] returns it so `skill install` writes the same instructions
 * the installed CLI was built with. A missing resource is a broken build, reported as one line like any other
 * [CliException], never a stack trace.
 */
object Skill {
    private const val RESOURCE = "/skills/ndopify/SKILL.md"

    /** The embedded `SKILL.md`, or [CliException] when the jar was built without it. */
    fun text(): String = Skill::class.java.getResourceAsStream(RESOURCE)
        ?.bufferedReader(StandardCharsets.UTF_8)
        ?.use { it.readText() }
        ?: throw CliException("the ndopify skill is missing from this build: reinstall ndopify")
}
