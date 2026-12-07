"""Check the cross-file invariants of the .claude agent workflow.

The agents and skills are prose read by a model, not a compiler; nothing else notices when one file's vocabulary
drifts from another's. These checks are deliberately textual and narrow: each one fails on a real drift and names the
file and line. Run from the repository root: `python3 .github/tools/check_agents.py`.
"""

from __future__ import annotations

import re
import sys
from pathlib import Path

AGENT_OUTCOMES = {"done", "handoff", "gate", "blocked"}
SKILL_OUTCOMES = AGENT_OUTCOMES | {"staged"}
ROUND_TOKENS = {"n", "<n>", "1", "2", "3", "Final"}
CONFLICT_PATTERNS = {"<n>/2", r"[0-9]\+/2"}
PROFILE_ROOTS = (
    "tracker|repository|plans|prd|sprint|deployment|prototype|verification|references|shared_modules|agent_models"
)
PROFILE_KEY = re.compile(rf"\b((?:{PROFILE_ROOTS})(?:\[\])?(?:\.[a-z_]+){{1,2}})\b")
ROUND = re.compile(r"Round\s+([^—\n]+?)\s+—\s+(Approved|Changes requested)")
CONFLICT_PASS = re.compile(r"Conflict-Pass:\s*(\S+)")


def _rel(path: Path, root: Path) -> str:
    try:
        return path.relative_to(root).as_posix()
    except ValueError:
        return path.as_posix()


def _read(path: Path) -> list[str]:
    try:
        return path.read_text().splitlines()
    except OSError:
        return []


def _agent_files(root: Path) -> list[Path]:
    return sorted(root.glob(".claude/agents/*.md"))


def _skill_files(root: Path) -> list[Path]:
    return sorted(root.glob(".claude/skills/*/SKILL.md"))


def _scan(root: Path):
    for path in _agent_files(root) + _skill_files(root):
        for number, line in enumerate(_read(path), 1):
            yield path, number, line


def check_outcomes(root: Path) -> list[str]:
    findings = []
    for path in _agent_files(root) + _skill_files(root):
        allowed = AGENT_OUTCOMES if ".claude/agents/" in path.as_posix() else SKILL_OUTCOMES
        for number, line in enumerate(_read(path), 1):
            for match in re.finditer(r"OUTCOME:\s*([a-z]+(?:\|[a-z]+)*)", line):
                for token in match.group(1).split("|"):
                    if token not in allowed:
                        allowed_list = ", ".join(sorted(allowed))
                        findings.append(
                            f"{_rel(path, root)}:{number}: unknown OUTCOME {token!r} (allowed: {allowed_list})"
                        )
    return findings


def check_rounds(root: Path) -> list[str]:
    findings = []
    for path, number, line in _scan(root):
        for match in ROUND.finditer(line):
            for token in re.split(r"[|,]\s*", match.group(1)):
                label = token.strip().strip("<>`")
                if label and label not in ROUND_TOKENS:
                    findings.append(
                        f"{_rel(path, root)}:{number}: malformed round label {match.group(0)!r} "
                        f"(use Round <n> or Final)"
                    )
    return findings


def check_conflict_passes(root: Path) -> list[str]:
    findings = []
    for path, number, line in _scan(root):
        for match in CONFLICT_PASS.finditer(line):
            value = match.group(1).strip("\"'`(),;.")
            if value not in CONFLICT_PATTERNS:
                findings.append(
                    f"{_rel(path, root)}:{number}: unexpected Conflict-Pass value {value!r} (use <n>/2)"
                )
    for required in (".claude/agents/deployer.md", ".claude/agents/reviewer.md"):
        path = root / required
        if path.exists() and "Conflict-Pass: " not in path.read_text():
            findings.append(f"{required}: missing the Conflict-Pass trailer")
    return findings


def _profile_keys(root: Path) -> set[str]:
    lines = _read(root / ".claude/project-profile.md")
    try:
        start = next(i for i, line in enumerate(lines) if line.strip() == "```yaml")
        end = next(i for i, line in enumerate(lines[start + 1 :], start + 1) if line.strip() == "```")
    except StopIteration:
        return set()

    keys: set[str] = set()
    stack: list[str] = []
    for line in lines[start + 1 : end]:
        stripped = line.strip()
        if not stripped or stripped.startswith("#") or stripped.startswith("-") or ":" not in stripped:
            continue
        key = stripped.split(":", 1)[0].strip()
        if not re.fullmatch(r"[a-z_]+", key):
            continue
        depth = (len(line) - len(line.lstrip())) // 2
        stack = stack[:depth] + [key]
        keys.add(".".join(stack))
    return keys


def check_profile_keys(root: Path) -> list[str]:
    defined = _profile_keys(root)
    roots = {key.split(".")[0] for key in defined}
    findings = []
    for path, number, line in _scan(root):
        for match in PROFILE_KEY.finditer(line):
            key = match.group(1)
            if key.startswith("agent_models"):
                continue
            clean = key.replace("[]", "")
            if clean in defined:
                continue
            if "[]" in key and clean.split(".")[0] in roots:
                continue
            findings.append(
                f"{_rel(path, root)}:{number}: {key} is not defined in .claude/project-profile.md"
            )
    return findings


def _config_models(root: Path) -> dict[str, str]:
    text = (root / "opencode.jsonc").read_text() if (root / "opencode.jsonc").exists() else ""
    return {
        match.group(1): match.group(2)
        for match in re.finditer(r'"([a-z-]+)"\s*:\s*\{\s*"model"\s*:\s*"([^"]+)"', text)
    }


def _docs_models(root: Path) -> dict[str, str]:
    rows: dict[str, str] = {}
    in_section = False
    for line in _read(root / "docs/agentic-workflow.md"):
        if line.startswith("## "):
            in_section = line.strip() == "## The agents"
            continue
        if not in_section:
            continue
        match = re.match(r"\|\s*`([a-z-]+)`\s*\|.*?\|\s*`([^`]+)`\s*\|", line)
        if match:
            rows[match.group(1)] = match.group(2)
    return rows


def check_models(root: Path) -> list[str]:
    findings = []
    configured = _config_models(root)
    documented = _docs_models(root)
    for agent, model in sorted(configured.items()):
        if agent not in documented:
            findings.append(f"docs/agentic-workflow.md: agent {agent!r} missing from the agents table")
        elif documented[agent] != model:
            findings.append(
                f"docs/agentic-workflow.md: agent {agent!r} model {documented[agent]!r} != opencode.jsonc {model!r}"
            )
        if not (root / f".claude/agents/{agent}.md").exists():
            findings.append(f"opencode.jsonc: agent {agent!r} has no .claude/agents/{agent}.md")
    for agent in sorted(set(documented) - set(configured)):
        findings.append(f"docs/agentic-workflow.md: agent {agent!r} has no model in opencode.jsonc")
    return findings


def check_no_model_in_agents(root: Path) -> list[str]:
    findings = []
    for path in _agent_files(root):
        lines = _read(path)
        if not lines or lines[0].strip() != "---":
            continue
        for number, line in enumerate(lines[1:], 2):
            if line.strip() == "---":
                break
            if re.match(r"model\s*:", line):
                findings.append(
                    f"{_rel(path, root)}:{number}: model: in an agent file — models live in opencode.jsonc"
                )
    return findings


def check_no_force_push(root: Path) -> list[str]:
    findings = []
    for path, number, line in _scan(root):
        if "--force-with-lease" in line:
            findings.append(
                f"{_rel(path, root)}:{number}: --force-with-lease: the workflow never force-pushes, it merges"
            )
            continue
        if "--force" not in line:
            continue
        if "never" in line:
            continue
        following = _read(path)[number : number + 2]
        if "resource:" in line and any("effect: deny" in item or "effect: ask" in item for item in following):
            continue
        findings.append(f"{_rel(path, root)}:{number}: force-push instruction: {line.strip()}")
    return findings


def main(root: Path) -> list[str]:
    root = Path(root)
    findings: list[str] = []
    for check in (
        check_outcomes,
        check_rounds,
        check_conflict_passes,
        check_profile_keys,
        check_models,
        check_no_model_in_agents,
        check_no_force_push,
    ):
        findings.extend(check(root))
    return findings


if __name__ == "__main__":
    problems = main(Path(sys.argv[1]) if len(sys.argv) > 1 else Path.cwd())
    for problem in problems:
        print(problem)
    sys.exit(1 if problems else 0)
