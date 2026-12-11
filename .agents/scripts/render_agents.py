"""Render the agent sources in .agents/agents/ into each harness's own agent directory.

The sources carry one body and a harness-neutral frontmatter: `name`, `description`, optional `subagent_only`, and
`permissions` (a list of `action`/`resource`/`effect` rules). Each harness wants different frontmatter, so this script
writes one file per agent and harness:

- `.opencode/agents/<name>.md` — `mode` (`subagent` when `subagent_only`, else `all`) and the permissions verbatim;
  OpenCode enforces them, and its models stay in opencode.jsonc.
- `.claude/agents/<name>.md` — `model` from the profile's `agent_models.claude.<name>`, and `disallowedTools` for every
  action a source denies outright (no allow rule left); path- and command-bound rules cannot be expressed there and
  hold as instructions (.agents/references/harnesses.md).

The rendered files are committed, because each harness discovers agents in the tree; edit the source and re-run:
`python3 .agents/scripts/render_agents.py`. `--check` writes nothing and exits 1 when a rendered file is stale,
missing or orphaned. Standard library only.
"""

from __future__ import annotations

import re
import sys
from pathlib import Path

SOURCE_DIR = ".agents/agents"
PROFILE = ".agents/project-profile.yaml"
TARGETS = {"opencode": ".opencode/agents", "claude": ".claude/agents"}
# The Claude Code tools that carry each neutral action, for an action a source denies outright.
CLAUDE_TOOLS = {
    "edit": ["Edit", "Write", "NotebookEdit"],
    "shell": ["Bash"],
    "subagent": ["Agent"],
    "question": ["AskUserQuestion"],
}


def _split(text: str, path: Path) -> tuple[list[str], str]:
    if not text.startswith("---\n"):
        raise ValueError(f"{path}: no frontmatter")
    end = text.index("\n---\n", 4)
    return text[4:end].split("\n"), text[end + len("\n---\n") :]


def parse_source(path: Path) -> dict:
    """The neutral frontmatter, the permissions block as written, its parsed rules, and the body."""
    lines, body = _split(path.read_text(encoding="utf-8"), path)
    fields: dict[str, str] = {}
    block: list[str] = []
    in_permissions = False
    for line in lines:
        if line.startswith("permissions:"):
            in_permissions = True
            continue
        if in_permissions and (line.startswith(" ") or not line):
            block.append(line)
            continue
        in_permissions = False
        key, _, value = line.partition(":")
        fields[key.strip()] = value.strip()
    rules, current = [], None
    for line in block:
        match = re.match(r"\s*(-\s+)?(action|resource|effect):\s*(.*)", line)
        if not match:
            continue
        if match.group(1):
            current = {}
            rules.append(current)
        current[match.group(2)] = match.group(3).strip().strip('"')
    unknown = set(fields) - {"name", "description", "subagent_only"}
    if unknown:
        raise ValueError(f"{path}: frontmatter keys not in the neutral format: {sorted(unknown)}")
    return {"fields": fields, "permissions": block, "rules": rules, "body": body}


def claude_models(root: Path) -> dict[str, str]:
    """`agent_models.claude` from the profile, read by indentation: the profile is plain YAML with no flow style."""
    models: dict[str, str] = {}
    section = None
    for line in (root / PROFILE).read_text(encoding="utf-8").split("\n"):
        stripped = line.split("#", 1)[0].rstrip()
        if not stripped:
            continue
        indent = len(stripped) - len(stripped.lstrip())
        if indent == 0:
            section = "agent_models" if stripped == "agent_models:" else None
        elif section == "agent_models" and indent == 2:
            section = "agent_models" if stripped.strip() != "claude:" else "claude"
        elif section == "claude" and indent == 2:
            section = "agent_models"
        elif section == "claude" and indent == 4:
            key, _, value = stripped.strip().partition(":")
            models[key.strip()] = value.strip()
    return models


def denied_outright(rules: list[dict]) -> list[str]:
    actions = []
    for action in CLAUDE_TOOLS:
        mine = [r for r in rules if r.get("action") == action]
        if any(r.get("resource") == "*" and r.get("effect") == "deny" for r in mine) and not any(
            r.get("effect") == "allow" for r in mine
        ):
            actions.append(action)
    return actions


def _header(name: str) -> str:
    return f"# Generated from {SOURCE_DIR}/{name}.md by .agents/scripts/render_agents.py: edit the source, then re-run it."


def render_opencode(agent: dict) -> str:
    fields = agent["fields"]
    lines = ["---", _header(fields["name"]), f"name: {fields['name']}", f"description: {fields['description']}"]
    lines.append(f"mode: {'subagent' if fields.get('subagent_only') == 'true' else 'all'}")
    if agent["permissions"]:
        lines.append("permissions:")
        lines.extend(agent["permissions"])
    return "\n".join(lines).rstrip("\n") + "\n---\n" + agent["body"]


def render_claude(agent: dict, models: dict[str, str]) -> str:
    fields = agent["fields"]
    lines = ["---", _header(fields["name"]), f"name: {fields['name']}", f"description: {fields['description']}"]
    if fields["name"] in models:
        lines.append(f"model: {models[fields['name']]}")
    tools = [tool for action in denied_outright(agent["rules"]) for tool in CLAUDE_TOOLS[action]]
    if tools:
        lines.append(f"disallowedTools: {', '.join(tools)}")
    return "\n".join(lines) + "\n---\n" + agent["body"]


def render(root: Path) -> dict[Path, str]:
    """Every rendered file, keyed by its path under root."""
    models = claude_models(root)
    out: dict[Path, str] = {}
    for source in sorted((root / SOURCE_DIR).glob("*.md")):
        if source.name == "README.md":
            continue
        agent = parse_source(source)
        name = agent["fields"].get("name")
        if name != source.stem:
            raise ValueError(f"{source}: name {name!r} does not match the file name")
        out[root / TARGETS["opencode"] / source.name] = render_opencode(agent)
        out[root / TARGETS["claude"] / source.name] = render_claude(agent, models)
    return out


def stale(root: Path) -> list[str]:
    """The rendered files that differ from their source, are missing, or have no source left."""
    expected = render(root)
    findings = [
        f"{path.relative_to(root).as_posix()}: stale or missing; run python3 .agents/scripts/render_agents.py"
        for path, text in expected.items()
        if not path.exists() or path.read_text(encoding="utf-8") != text
    ]
    for target in TARGETS.values():
        for path in sorted((root / target).glob("*.md")):
            if path not in expected:
                findings.append(f"{path.relative_to(root).as_posix()}: no source in {SOURCE_DIR}/; delete it")
    return findings


def main(argv: list[str]) -> int:
    root = Path.cwd()
    if "--check" in argv:
        findings = stale(root)
        for finding in findings:
            print(finding)
        return 1 if findings else 0
    expected = render(root)
    for target in TARGETS.values():
        for path in (root / target).glob("*.md"):
            if path not in expected:
                path.unlink()
    for path, text in expected.items():
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf-8")
    print(f"rendered {len(expected)} files")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
