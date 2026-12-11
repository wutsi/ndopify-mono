"""ndopify's own agent-workflow checks, on top of the shared bir kit's (`~/.bir/kit/scripts/check_kit.py`).

The kit checks its own invariants and this repository's fit — the profile, its rule IDs and minimum kit version, no
local copy shadowing a kit agent or skill; this file adds what only this repository has: the board and agents tables
of `docs/agentic-workflow.md`, the models in `opencode.jsonc`, and the instruction files' byte budgets. Run from the
repository root: `python3 .github/tools/check_agents.py`. The kit is read from `$BIR_HOME` (default `~/.bir`).
"""

from __future__ import annotations

import importlib.util
import os
import re
import sys
from pathlib import Path

DOC_BUDGET = 12_000
MODULE_BUDGET = 16_000
SMALL_MODULE_BUDGET = 4_000
SMALL_MODULES = {"ndopify-web-core", "ndopify-dto"}
PROFILE = ".agents/project-profile.yaml"
KIT = "kit/scripts/check_kit.py"


def bir_home() -> Path:
    return Path(os.environ.get("BIR_HOME", Path.home() / ".bir"))


def load_kit(bir: Path):
    spec = importlib.util.spec_from_file_location("check_kit", bir / KIT)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def _read(path: Path) -> list[str]:
    return path.read_text().splitlines() if path.exists() else []


def _rel(path: Path, root: Path) -> str:
    return str(path.relative_to(root))


def _config_models(root: Path) -> dict[str, str | None]:
    """Agent id -> model, or None when the entry has no model key."""
    path = root / "opencode.jsonc"
    if not path.exists():
        return {}
    text = path.read_text()
    start = text.find('"agents"')
    brace = text.find("{", start) if start >= 0 else -1
    if brace < 0:
        return {}
    depth = 0
    end = len(text)
    for index in range(brace, len(text)):
        if text[index] == "{":
            depth += 1
        elif text[index] == "}":
            depth -= 1
            if depth == 0:
                end = index
                break
    models: dict[str, str | None] = {}
    for match in re.finditer(r'"([a-z-]+)"\s*:\s*\{([^{}]*)\}', text[brace + 1 : end]):
        model = re.search(r'"model"\s*:\s*"([^"]+)"', match.group(2))
        models[match.group(1)] = model.group(1) if model else None
    return models


def _docs_models(root: Path) -> dict[str, tuple[str, int]]:
    rows: dict[str, tuple[str, int]] = {}
    in_section = False
    for number, line in enumerate(_read(root / "docs/agentic-workflow.md"), 1):
        if line.startswith("## "):
            in_section = line.strip() == "## The agents"
            continue
        if not in_section:
            continue
        match = re.match(r"\|\s*`([a-z-]+)`\s*\|.*?\|\s*`([^`]+)`\s*\|", line)
        if match:
            rows[match.group(1)] = (match.group(2), number)
    return rows


def _profile_statuses(root: Path) -> set[str]:
    lines = _read(root / PROFILE)
    if not lines:
        return set()

    values: set[str] = set()
    stack: list[str] = []
    for line in lines:
        stripped = line.strip()
        if not stripped or stripped.startswith("#") or stripped.startswith("-") or ":" not in stripped:
            continue
        key, _, value = stripped.partition(":")
        key = key.strip()
        if not re.fullmatch(r"[a-z_]+", key):
            continue
        depth = (len(line) - len(line.lstrip())) // 2
        stack = stack[:depth] + [key]
        value = value.split("#", 1)[0].strip().strip("'\"")
        if stack[:2] == ["tracker", "statuses"] and len(stack) == 3 and value:
            values.add(value)
    return values


def _docs_board(root: Path) -> tuple[list[tuple[str, int]], int]:
    rows: list[tuple[str, int]] = []
    header = 0
    in_section = False
    for number, line in enumerate(_read(root / "docs/agentic-workflow.md"), 1):
        if line.startswith("## "):
            in_section = line.strip() == "## The board"
            if in_section:
                header = number
            continue
        if not in_section or not line.startswith("|"):
            continue
        cells = [cell.strip() for cell in line.strip().strip("|").split("|")]
        if not cells or cells[0] in {"Status", ""} or set(cells[0]) <= set("-: "):
            continue
        rows.append((cells[0], number))
    return rows, header


def check_board_labels(root: Path) -> list[str]:
    values = _profile_statuses(root)
    if not values:
        return []
    rows, header = _docs_board(root)
    present = {label for label, _ in rows}
    findings = [
        f"docs/agentic-workflow.md:{number}: board label {label!r} is not a tracker.statuses value {sorted(values)!r}"
        for label, number in rows
        if label not in values
    ]
    findings.extend(
        f"docs/agentic-workflow.md:{header}: tracker.statuses value {value!r} has no row in the board table"
        for value in sorted(values - present)
    )
    return findings


def check_models(root: Path, bir: Path | None = None) -> list[str]:
    agents = (bir or bir_home()) / "kit/agents"
    findings = []
    configured = _config_models(root)
    documented = _docs_models(root)
    for agent, model in sorted(configured.items()):
        if model is None:
            findings.append(f"opencode.jsonc: agent {agent!r} has no model")
            continue
        if agent not in documented:
            findings.append(f"docs/agentic-workflow.md: agent {agent!r} missing from the agents table")
        else:
            shown, line = documented[agent]
            if shown != model:
                findings.append(
                    f"docs/agentic-workflow.md:{line}: agent {agent!r} model {shown!r} != opencode.jsonc {model!r}"
                )
        if not (agents / f"{agent}.md").exists():
            findings.append(f"opencode.jsonc: agent {agent!r} is not a bir agent (no kit/agents/{agent}.md)")
    for agent in sorted(set(documented) - set(configured)):
        _, line = documented[agent]
        findings.append(f"docs/agentic-workflow.md:{line}: agent {agent!r} has no model in opencode.jsonc")
    return findings


def check_doc_sizes(root: Path) -> list[str]:
    """Every instruction file stays within its byte budget (DOC-7): bytes are what a session pays for it.

    A file that does not exist is not a finding; a module under `SMALL_MODULES` has the smaller budget. The `CLAUDE.md`
    beside each one is an import stub, checked by the kit.
    """
    findings = []
    for path in [root / "AGENTS.md"] + sorted(root.glob("modules/*/AGENTS.md")):
        if not path.exists():
            continue
        size = path.stat().st_size
        if path == root / "AGENTS.md":
            budget = DOC_BUDGET
        elif path.parent.name in SMALL_MODULES:
            budget = SMALL_MODULE_BUDGET
        else:
            budget = MODULE_BUDGET
        if size > budget:
            findings.append(f"{_rel(path, root)}: {size:,} B exceeds its {budget:,} B budget (DOC-7)")
    return findings


def main(root: Path, bir: Path | None = None) -> list[str]:
    root = Path(root)
    bir = Path(bir) if bir else bir_home()
    findings: list[str] = []
    if (bir / KIT).exists():
        findings.extend(load_kit(bir).main(root, bir))
    else:
        findings.append(f"{bir / KIT}: missing; install bir (github.com/wutsi/bir)")
    findings.extend(check_board_labels(root))
    findings.extend(check_models(root, bir))
    findings.extend(check_doc_sizes(root))
    return findings


if __name__ == "__main__":
    problems = main(Path(sys.argv[1]) if len(sys.argv) > 1 else Path.cwd())
    for problem in problems:
        print(problem)
    sys.exit(1 if problems else 0)
