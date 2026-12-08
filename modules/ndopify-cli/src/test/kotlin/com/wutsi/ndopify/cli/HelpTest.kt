package com.wutsi.ndopify.cli

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertTrue

class HelpTest {
    private val readme = Files.readString(Path.of("README.md"))
    private val skill = Skill.text()

    @Test
    fun `the top-level help names every command surface, option and environment variable`() {
        val text = Help.top()

        listOf(
            "ndopify whoami",
            "ndopify key mint",
            "ndopify key list",
            "ndopify key revoke",
            "ndopify search",
            "ndopify get",
            "ndopify skill install",
            "--help",
            "--pretty",
            "NDOPIFY_SERVER_URL",
            "NDOPIFY_API_KEY",
        ).forEach { assertTrue(text.contains(it), "top-level help misses: $it") }
    }

    @Test
    fun `each command help carries a usage, every option and one example`() {
        val commands = listOf(
            Help.whoami() to listOf("ndopify whoami [--pretty]", "--pretty"),
            Help.keyMint() to listOf("--tenant", "--email", "--label", "--pretty"),
            Help.keyList() to listOf("--tenant", "--email", "--pretty"),
            Help.keyRevoke() to listOf("<key-id>", "--tenant", "--email", "--pretty"),
            Help.search() to listOf("--limit", "--offset", "--pretty"),
            Help.get() to listOf("<entity>", "<id>", "--pretty"),
            Help.skillInstall() to listOf("--dir", "--pretty"),
        )

        commands.forEach { (text, tokens) ->
            assertTrue(text.contains("Usage:"), "missing usage")
            assertTrue(text.contains("Options:"), "missing options")
            assertTrue(text.contains("Example:"), "missing example")
            tokens.forEach { assertTrue(text.contains(it), "help misses: $it") }
        }
    }

    @Test
    fun `the family helps name their subcommands`() {
        assertTrue(Help.key().contains("ndopify key mint"))
        assertTrue(Help.key().contains("ndopify key revoke"))
        assertTrue(Help.skill().contains("ndopify skill install"))
    }

    @Test
    fun `the search help renders every searchable entity and filter from the registry`() {
        val text = Help.search()

        Entities.ALL.filter { it.searchable }.forEach { entity ->
            assertTrue(text.contains(entity.name), "missing entity: ${entity.name}")
            entity.filters.forEach { filter ->
                val flag = "--${filter.name}" + if (filter.repeatable) "*" else ""
                assertTrue(text.contains(flag), "missing filter: $flag")
            }
        }
    }

    @Test
    fun `the get help renders every entity the API reads by id and names the others`() {
        val text = Help.get()

        Entities.ALL.filter { it.gettable }.forEach { entity ->
            assertTrue(text.contains(entity.name), "missing entity: ${entity.name}")
        }
        Entities.ALL.filterNot { it.gettable }.forEach { entity ->
            assertTrue(text.contains(entity.name), "missing refusal: ${entity.name}")
        }
        assertTrue(text.contains("cannot be read by id"))
    }

    @Test
    fun `the prefix selects the help, an unknown one falling back to the top level`() {
        assertTrue(Help.text(emptyList()) == Help.top())
        assertTrue(Help.text(listOf("--pretty")) == Help.top())
        assertTrue(Help.text(listOf("whoami")) == Help.whoami())
        assertTrue(Help.text(listOf("key", "mint")) == Help.keyMint())
        assertTrue(Help.text(listOf("key")) == Help.key())
        assertTrue(Help.text(listOf("search", "mandates")) == Help.search())
        assertTrue(Help.text(listOf("skill", "install")) == Help.skillInstall())
        assertTrue(Help.text(listOf("bogus")) == Help.top())
    }

    @Test
    fun `the README and the skill name every command, entity and filter`() {
        listOf(
            "ndopify whoami", "ndopify key mint", "ndopify key list", "ndopify key revoke",
            "ndopify search", "ndopify get", "ndopify skill install",
        ).forEach { assertTrue(readme.contains(it), "README misses: $it") }
        listOf("ndopify whoami", "ndopify search", "ndopify get", "ndopify key").forEach {
            assertTrue(skill.contains(it), "SKILL misses: $it")
        }
        Entities.ALL.forEach { entity ->
            assertTrue(readme.contains(entity.name), "README misses entity: ${entity.name}")
            assertTrue(skill.contains(entity.name), "SKILL misses entity: ${entity.name}")
            entity.filters.forEach { filter ->
                assertTrue(readme.contains(filter.name), "README misses filter: ${filter.name}")
            }
        }
    }

    @Test
    fun `the README and the skill document --help`() {
        assertTrue(readme.contains("ndopify --help"))
        assertTrue(readme.contains("ndopify <command> --help"))
        assertTrue(skill.contains("--help"))
    }

    @Test
    fun `the key examples carry the required flags and the pretty claims match the renderers`() {
        listOf(Help.key(), Help.keyList()).forEach { text ->
            assertTrue(
                text.contains("ndopify key list --tenant ndopify.com --email admin@example.com"),
                "the key list example misses the required --email",
            )
        }
        assertTrue(Help.keyMint().contains("five key lines plus the apiKey"))
        assertTrue(Help.keyRevoke().contains("two human lines"))
    }
}
