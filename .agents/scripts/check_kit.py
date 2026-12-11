"""Check the agent kit's cross-file invariants in a project that vendors it under .agents/.

The agents and skills are prose read by a model, not a compiler; nothing else notices when one file's vocabulary
drifts from another's. These checks are deliberately textual and narrow: each one fails on a real drift and names the
file and line. Run from the project root: `python3 .agents/scripts/check_kit.py`. A project adds its own checks by
importing this module and calling `main` (see the kit README). Standard library only.
"""

from __future__ import annotations

import hashlib
import importlib.util
import json
import re
import sys
from pathlib import Path

AGENT_OUTCOMES = {"done", "handoff", "gate", "blocked"}
SKILL_OUTCOMES = AGENT_OUTCOMES | {"staged"}
ROUND_TOKENS = {"n", "<n>", "1", "2", "3", "Final"}
CONFLICT_PATTERNS = {"<n>/2", r"[0-9]\+/2"}
PROFILE_ROOTS = (
    "tracker|repository|plans|prd|product|sprint|deployment|prototype|verify|components|locks|conflicts|references|agent_models"
)
PROFILE_KEY = re.compile(rf"\b((?:{PROFILE_ROOTS})(?:\[\])?(?:\.[a-z_]+){{1,2}})\b")
ROUND = re.compile(r"Round\s+([^—\n]+?)\s+—\s+(Approved|Changes requested)")
ROUND_ASCII = re.compile(r"Round\s+[^—\n]+\s+-\s+(?:Approved|Changes requested)")
FIXER = re.compile(r"\s*\((?:author|reviewer)(?:\|(?:author|reviewer))?\)")
CONFLICT_PASS = re.compile(r"Conflict-Pass:\s*(\S+)")
PROFILE = ".agents/project-profile.yaml"
SCHEMA = ".agents/project-profile.schema.json"
LOCK = ".agents/kit.lock"
# Directories never searched for instruction files: dependencies, build output, and hidden ones (.git, worktrees).
SKIP_DIRS = {"node_modules", "target", "build", "dist", "vendor", "venv"}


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
    return sorted(root.glob(".agents/agents/*.md"))


def _skill_files(root: Path) -> list[Path]:
    return sorted(root.glob(".agents/skills/*/SKILL.md"))


def _scan(root: Path):
    for path in _agent_files(root) + _skill_files(root):
        for number, line in enumerate(_read(path), 1):
            yield path, number, line


def check_outcomes(root: Path) -> list[str]:
    findings = []
    for path in _agent_files(root) + _skill_files(root):
        allowed = AGENT_OUTCOMES if ".agents/agents/" in path.as_posix() else SKILL_OUTCOMES
        for number, line in enumerate(_read(path), 1):
            for match in re.finditer(r"OUTCOME:\s*([A-Za-z]+(?:\|[A-Za-z]+)*)", line):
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
        if "Round" in line and ROUND_ASCII.search(line):
            findings.append(
                f"{_rel(path, root)}:{number}: ASCII hyphen in a round label (use an em dash: Round <n> — …)"
            )
        for match in ROUND.finditer(line):
            for token in re.split(r"[|,]\s*", match.group(1)):
                label = token.strip().strip("<>`")
                if label and label not in ROUND_TOKENS:
                    findings.append(
                        f"{_rel(path, root)}:{number}: malformed round label {match.group(0)!r} "
                        f"(use Round <n> or Final)"
                    )
            if match.group(2) == "Changes requested" and not FIXER.match(line[match.end() :]):
                findings.append(
                    f"{_rel(path, root)}:{number}: Changes requested without (author) or (reviewer) — "
                    f"one fixer per pass"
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
    for required in (".agents/agents/deployer.md", ".agents/agents/reviewer.md"):
        path = root / required
        if path.exists() and "Conflict-Pass: " not in path.read_text():
            findings.append(f"{required}: missing the Conflict-Pass trailer")
    deployer = root / ".agents/agents/deployer.md"
    if deployer.exists() and r"[0-9]\+/2" not in deployer.read_text():
        findings.append(".agents/agents/deployer.md: missing the Conflict-Pass counter regex")
    return findings


def _profile_keys(root: Path) -> set[str]:
    """Every dotted key the profile defines. The profile is plain block-style YAML, read by indentation."""
    lines = _read(root / PROFILE)
    if not lines:
        return set()

    keys: set[str] = set()
    stack: list[str] = []
    for line in lines:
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
                f"{_rel(path, root)}:{number}: {key} is not defined in .agents/project-profile.yaml"
            )
    return findings


NEXT_MODES = {"implement", "review", "merge"}
NEXT_TARGET = re.compile(r"NEXT:\s*(implement|review|merge)\b")
NEXT_HANDLER = ("→", "dispatch", "record it")


def _next_handled(root: Path, mode: str) -> bool:
    for path in (root / ".agents/skills/story/SKILL.md", root / ".agents/skills/ship-sprint/SKILL.md"):
        for line in _read(path):
            if f"NEXT: {mode}" in line and any(marker in line for marker in NEXT_HANDLER):
                return True
    return False


def check_next_targets(root: Path) -> list[str]:
    """Every routed NEXT mode must reach an agent; free-form next actions are allowed by the report template.

    `groom` and `ship` are entry modes, never NEXT targets, so a `NEXT: ship` is not routable either — but the
    producer would have to mean it, and the report template lets a human-facing action be free-form.
    """
    return [
        f"{_rel(path, root)}:{number}: NEXT {match.group(1)!r} is not handled by story or ship-sprint"
        for path, number, line in _scan(root)
        for match in NEXT_TARGET.finditer(line)
        if not _next_handled(root, match.group(1))
    ]


def check_skill_outcomes(root: Path) -> list[str]:
    findings = []
    for path in _skill_files(root):
        lines = _read(path)
        enums = {number for number, line in enumerate(lines, 1) if re.search(r"OUTCOME:\s*[a-z]+\|", line)}
        for number in sorted(enums):
            match = re.search(r"OUTCOME:\s*([a-z]+(?:\|[a-z]+)*)", lines[number - 1])
            if not match:
                continue
            for token in match.group(1).split("|"):
                handled = any(
                    f"`{token}`" in other or f"OUTCOME: {token}" in other
                    for index, other in enumerate(lines, 1)
                    if index not in enums
                )
                if not handled:
                    findings.append(
                        f"{_rel(path, root)}:{number}: OUTCOME {token!r} is enumerated but never handled "
                        f"in this skill"
                    )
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
                    f"{_rel(path, root)}:{number}: model: in an agent file — models live in opencode.jsonc and the profile's agent_models"
                )
    return findings


NEVER_PROHIBITION = re.compile(r"\bnever\b[^.;]{0,60}\b(?:force|rebase)\b", re.IGNORECASE)


def check_no_force_push(root: Path) -> list[str]:
    findings = []
    for path, number, line in _scan(root):
        if "--force-with-lease" in line:
            findings.append(
                f"{_rel(path, root)}:{number}: --force-with-lease: the workflow never force-pushes, it merges"
            )
            continue
        following = _read(path)[number : number + 2]
        if "resource:" in line and any("effect: deny" in item or "effect: ask" in item for item in following):
            continue
        if NEVER_PROHIBITION.search(line):
            continue
        short_flag = re.search(r"git push\b[^\n]*\s-[A-Za-z]*f", line)
        if "--force" in line or short_flag:
            findings.append(f"{_rel(path, root)}:{number}: force-push instruction: {line.strip()}")
    return findings


HARNESS_LITERAL = re.compile(r"Co-authored-by:\s*\S|noreply@|via (?:OpenCode|Claude Code)\b")
HARNESS_REFERENCE = ".agents/references/harnesses.md"


def check_harness_neutral(root: Path) -> list[str]:
    """No agent or skill hard-codes a harness's attribution: the trailers and footers live in the harness reference.

    A literal co-author trailer or footer in an agent credits one harness on every run, whichever runs it. Every agent
    with an *Attribution* section points at the reference instead.
    """
    findings = [
        f"{_rel(path, root)}:{number}: harness-specific attribution ({match.group(0)!r}); use {HARNESS_REFERENCE}"
        for path, number, line in _scan(root)
        for match in [HARNESS_LITERAL.search(line)]
        if match
    ]
    for path in _agent_files(root):
        text = path.read_text()
        if "## Attribution" in text and HARNESS_REFERENCE not in text:
            findings.append(f"{_rel(path, root)}: its Attribution section does not point at {HARNESS_REFERENCE}")
    return findings


def _profile_scalars(root: Path) -> dict[str, str]:
    values: dict[str, str] = {}
    stack: list[str] = []
    for line in _read(root / PROFILE):
        stripped = line.strip()
        if not stripped or stripped.startswith("#") or stripped.startswith("-") or ":" not in stripped:
            continue
        key, _, value = stripped.partition(":")
        if not re.fullmatch(r"[a-z_]+", key.strip()):
            continue
        depth = (len(line) - len(line.lstrip())) // 2
        stack = stack[:depth] + [key.strip()]
        values[".".join(stack)] = value.split("#", 1)[0].strip().strip("'\"")
    return values


def _required(schema: dict, prefix: str = "") -> list[str]:
    keys = []
    for name in schema.get("required", []):
        key = f"{prefix}{name}"
        keys.append(key)
        child = schema.get("properties", {}).get(name, {})
        if child.get("type") == "object":
            keys.extend(_required(child, f"{key}."))
    return keys


def check_profile_required(root: Path) -> list[str]:
    """The profile defines every key the schema requires, and `platform` is the one supported value."""
    if not (root / PROFILE).exists():
        return [f"{PROFILE}: missing"]
    try:
        schema = json.loads((root / SCHEMA).read_text())
    except (OSError, ValueError):
        return [f"{SCHEMA}: missing or not JSON"]
    defined = _profile_keys(root)
    findings = [f"{PROFILE}: required key {key} is missing" for key in _required(schema) if key not in defined]
    platform = _profile_scalars(root).get("platform")
    if platform is not None and platform != "github":
        findings.append(f"{PROFILE}: platform {platform!r} is not supported (github)")
    return findings


CLAUDE_STUB = "@AGENTS.md\n"


def _instruction_dirs(root: Path) -> list[Path]:
    dirs = {root}
    for name in ("AGENTS.md", "CLAUDE.md"):
        for path in root.rglob(name):
            parts = path.relative_to(root).parts[:-1]
            if any(part.startswith(".") or part in SKIP_DIRS for part in parts):
                continue
            dirs.add(path.parent)
    return sorted(dirs)


def check_claude_stubs(root: Path) -> list[str]:
    """`AGENTS.md` holds the instructions; a `CLAUDE.md` only imports it, so Claude Code reads the same file.

    Every `AGENTS.md` has a `CLAUDE.md` beside it that is exactly the stub, and no `CLAUDE.md` stands without an
    `AGENTS.md`: anything written into a stub is read by one harness only.
    """
    findings = []
    for folder in _instruction_dirs(root):
        agents, claude = folder / "AGENTS.md", folder / "CLAUDE.md"
        if agents.exists() and not claude.exists():
            findings.append(f"{_rel(claude, root)}: missing; it must be the one-line stub {CLAUDE_STUB.strip()!r}")
        elif claude.exists() and not agents.exists():
            findings.append(f"{_rel(claude, root)}: has no AGENTS.md beside it to import")
        elif claude.exists() and claude.read_text(encoding="utf-8") != CLAUDE_STUB:
            findings.append(f"{_rel(claude, root)}: must be exactly {CLAUDE_STUB.strip()!r}; instructions go in AGENTS.md")
    return findings


def check_rendered_agents(root: Path) -> list[str]:
    """Each harness's agent copy matches its source in .agents/agents/ (render_agents.py --check)."""
    script = root / ".agents/scripts/render_agents.py"
    if not script.exists():
        return [".agents/scripts/render_agents.py: missing"]
    spec = importlib.util.spec_from_file_location("render_agents", script)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    try:
        return module.stale(root)
    except ValueError as error:
        return [str(error)]


def file_hash(path: Path) -> str:
    return "sha256:" + hashlib.sha256(path.read_bytes()).hexdigest()


def check_kit_lock(root: Path) -> list[str]:
    """Every kit file the lock lists is present and unedited: a local change to a kit file is lost at the next sync."""
    path = root / LOCK
    if not path.exists():
        return []
    try:
        files = json.loads(path.read_text())["files"]
    except (ValueError, KeyError, TypeError):
        return [f"{LOCK}: not a kit lock (JSON with a files map)"]
    findings = []
    for rel, digest in sorted(files.items()):
        target = root / ".agents" / rel
        if not target.exists():
            findings.append(f".agents/{rel}: listed in {LOCK} but missing; sync the kit again")
        elif file_hash(target) != digest:
            findings.append(f".agents/{rel}: edited locally; change it in the kit and sync, or restore it")
    return findings


CHECKS = (
    check_outcomes,
    check_rounds,
    check_conflict_passes,
    check_profile_required,
    check_profile_keys,
    check_claude_stubs,
    check_rendered_agents,
    check_kit_lock,
    check_skill_outcomes,
    check_next_targets,
    check_no_model_in_agents,
    check_no_force_push,
    check_harness_neutral,
)


def main(root: Path) -> list[str]:
    root = Path(root)
    findings: list[str] = []
    for check in CHECKS:
        findings.extend(check(root))
    return findings


if __name__ == "__main__":
    problems = main(Path(sys.argv[1]) if len(sys.argv) > 1 else Path.cwd())
    for problem in problems:
        print(problem)
    sys.exit(1 if problems else 0)
