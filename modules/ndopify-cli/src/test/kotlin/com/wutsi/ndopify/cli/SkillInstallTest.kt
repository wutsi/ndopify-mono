package com.wutsi.ndopify.cli

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SkillInstallTest {
    private val home: Path = Files.createTempDirectory("ndopify-home")

    @Test
    fun `roots - only the known roots that exist`() {
        Files.createDirectories(home.resolve(".claude/skills"))

        assertEquals(listOf(home.resolve(".claude/skills")), SkillInstall.roots(null, home, emptyMap()))
    }

    @Test
    fun `roots - two existing roots keep their order`() {
        Files.createDirectories(home.resolve(".claude/skills"))
        Files.createDirectories(home.resolve(".config/opencode/skills"))

        assertEquals(
            listOf(home.resolve(".claude/skills"), home.resolve(".config/opencode/skills")),
            SkillInstall.roots(null, home, emptyMap()),
        )
    }

    @Test
    fun `roots - an absolute XDG config home replaces the default config path`() {
        val xdg = Files.createTempDirectory("ndopify-xdg")
        Files.createDirectories(xdg.resolve("opencode/skills"))

        assertEquals(
            listOf(xdg.resolve("opencode/skills")),
            SkillInstall.roots(null, home, mapOf("XDG_CONFIG_HOME" to xdg.toString())),
        )
    }

    @Test
    fun `roots - a blank or relative XDG config home falls back to home`() {
        Files.createDirectories(home.resolve(".config/opencode/skills"))

        assertEquals(
            listOf(home.resolve(".config/opencode/skills")),
            SkillInstall.roots(null, home, mapOf("XDG_CONFIG_HOME" to "relative/path")),
        )
        assertEquals(
            listOf(home.resolve(".config/opencode/skills")),
            SkillInstall.roots(null, home, mapOf("XDG_CONFIG_HOME" to " ")),
        )
    }

    @Test
    fun `roots - no known root names --dir`() {
        val ex = assertFailsWith<CliException> { SkillInstall.roots(null, home, emptyMap()) }

        assertEquals("no coding agent found: pass --dir <skills directory>", ex.message)
    }

    @Test
    fun `roots - an explicit directory is the only root`() {
        Files.createDirectories(home.resolve(".claude/skills"))
        val explicit = home.resolve("custom/skills")

        assertEquals(listOf(explicit), SkillInstall.roots(explicit.toString(), home, emptyMap()))
    }

    @Test
    fun `write - creates the skill directory, overwrites and returns absolute paths`() {
        val root = home.resolve("skills")

        val first = SkillInstall.write(listOf(root), "one")
        val second = SkillInstall.write(listOf(root), "two")

        assertEquals(first, second)
        assertEquals("two", Files.readString(root.resolve("ndopify/SKILL.md")))
        assertTrue(second.single().isAbsolute)
        assertEquals(root.resolve("ndopify/SKILL.md").toAbsolutePath(), second.single())
    }

    @Test
    fun `write - every root gets the file in order`() {
        val first = home.resolve("a")
        val second = home.resolve("b")

        val paths = SkillInstall.write(listOf(first, second), "skill")

        assertEquals(
            listOf(
                first.resolve("ndopify/SKILL.md").toAbsolutePath(),
                second.resolve("ndopify/SKILL.md").toAbsolutePath(),
            ),
            paths,
        )
        assertEquals("skill", Files.readString(paths[1]))
    }

    @Test
    fun `write - an impossible target is one message naming the path`() {
        val blocked = Files.writeString(home.resolve("blocked"), "file")
        val expected = blocked.resolve("ndopify/SKILL.md").toAbsolutePath()

        val ex = assertFailsWith<CliException> { SkillInstall.write(listOf(blocked), "x") }

        assertTrue(ex.message!!.startsWith("could not install the skill in $expected: "))
    }

    @Test
    fun `json and pretty - the contract`() {
        val paths = listOf(
            home.resolve("a/SKILL.md").toAbsolutePath(),
            home.resolve("b/SKILL.md").toAbsolutePath(),
        )

        assertEquals("""{"installed":["${paths[0]}","${paths[1]}"]}""", SkillInstall.json(paths))
        assertEquals("installed: ${paths[0]}\ninstalled: ${paths[1]}", SkillInstall.pretty(paths))
    }
}
