package com.wutsi.ndopify.cli

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption

/**
 * Installs the embedded agent skill into coding-agent skill roots.
 *
 * A root is a skills directory such as `~/.claude/skills`; each installed file is `<root>/ndopify/SKILL.md`. Without
 * an explicit root only the known roots that already exist are used, so installing never creates a harness directory
 * the operator does not have. An explicit root is created, because the operator chose it.
 */
object SkillInstall {
    private const val SKILL_DIRECTORY = "ndopify"
    private const val FILE = "SKILL.md"
    private const val XDG_CONFIG_HOME = "XDG_CONFIG_HOME"
    private val mapper = jacksonObjectMapper()

    /** The explicit root alone, or the known roots that exist; [CliException] names `--dir` when none exists. */
    fun roots(explicitDir: String?, home: Path, environment: Map<String, String>): List<Path> {
        if (explicitDir != null) {
            return listOf(Path.of(explicitDir))
        }
        val configHome = environment[XDG_CONFIG_HOME]
            ?.takeIf { it.isNotBlank() }
            ?.let { Path.of(it) }
            ?.takeIf { it.isAbsolute }
            ?: home.resolve(".config")
        return listOf(home.resolve(".claude/skills"), configHome.resolve("opencode/skills"))
            .filter { Files.isDirectory(it) }
            .ifEmpty { throw CliException("no coding agent found: pass --dir <skills directory>") }
    }

    /** Writes [text] as `<root>/ndopify/SKILL.md` for each root and returns the written paths. */
    fun write(roots: List<Path>, text: String): List<Path> = roots.map { root ->
        val path = root.resolve(SKILL_DIRECTORY).resolve(FILE).toAbsolutePath().normalize()
        try {
            Files.createDirectories(path.parent)
            Files.writeString(
                path,
                text,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING,
            )
        } catch (ex: IOException) {
            throw CliException("could not install the skill in $path: ${ex.message ?: ex::class.simpleName}")
        }
        path
    }

    /** The compact JSON form: one object whose `installed` array lists the written paths in order. */
    fun json(paths: List<Path>): String =
        mapper.writeValueAsString(linkedMapOf("installed" to paths.map { it.toString() }))

    /** The human form: one `installed: <path>` line per path, no trailing newline. */
    fun pretty(paths: List<Path>): String = paths.joinToString("\n") { "installed: $it" }
}
