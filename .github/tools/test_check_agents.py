"""Tests for ndopify's own checks; the kit's checks are tested in the kit (github.com/wutsi/bir)."""

import tempfile
import unittest
from pathlib import Path

import check_agents

REPO = Path(__file__).resolve().parents[2]

PROFILE = """platform: github

tracker:
  statuses:
    ready: Ready
"""
CONFIG = '{"agents": {"x": {"model": "m/1"}}}'
DOCS = """## The agents

| Agent | Role | Model | May |
| --- | --- | --- | --- |
| `x` | role | `m/1` | may |

## The board

| Status | Who | What |
| --- | --- | --- |
| Ready | analyst | enriched |

## Running it
"""


class ProjectChecksTest(unittest.TestCase):
    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.root = Path(self._tmp.name)
        self.write(".agents/project-profile.yaml", PROFILE)
        self.bir = self.root / "bir"
        self.write("bir/kit/agents/x.md", "---\nname: x\n---\n")
        self.write("opencode.jsonc", CONFIG)
        self.write("docs/agentic-workflow.md", DOCS)

    def tearDown(self):
        self._tmp.cleanup()

    def write(self, path, text):
        file = self.root / path
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(text)

    def findings(self):
        return [
            finding
            for finding in check_agents.check_board_labels(self.root)
            + check_agents.check_models(self.root, self.bir)
            + check_agents.check_doc_sizes(self.root)
        ]

    def test_clean_fixture(self):
        self.assertEqual([], self.findings())

    def test_model_mismatch(self):
        self.write("docs/agentic-workflow.md", DOCS.replace("m/1", "m/2"))
        self.assertTrue(any("m/2" in f and "m/1" in f for f in self.findings()))

    def test_agent_without_model(self):
        self.write("opencode.jsonc", '{"agents": {"x": {"model": "m/1"}, "y": {"description": "d"}}}')
        self.assertTrue(any("agent 'y' has no model" in f for f in self.findings()))

    def test_agent_without_source(self):
        self.write("opencode.jsonc", '{"agents": {"x": {"model": "m/1"}, "z": {"model": "m/1"}}}')
        self.assertTrue(any("no kit/agents/z.md" in f for f in self.findings()))

    def test_board_label_not_in_the_profile(self):
        self.write("docs/agentic-workflow.md", DOCS.replace("| Ready | analyst | enriched |", "| In revieww | dev | open |"))
        self.assertTrue(any("In revieww" in f for f in self.findings()))

    def test_board_value_missing_from_the_docs(self):
        self.write(".agents/project-profile.yaml", PROFILE.replace("    ready: Ready", "    ready: Ready\n    done: Done"))
        self.assertTrue(any("'Done' has no row" in f for f in self.findings()))

    def test_root_doc_one_byte_over_budget(self):
        self.write("AGENTS.md", "x" * 12_001)
        self.assertTrue(any("AGENTS.md" in f and "12,000 B" in f for f in self.findings()))

    def test_root_doc_at_budget(self):
        self.write("AGENTS.md", "x" * 12_000)
        self.assertEqual([], self.findings())

    def test_module_doc_over_budget(self):
        self.write("modules/ndopify-server/AGENTS.md", "x" * 16_001)
        self.assertTrue(any("ndopify-server/AGENTS.md" in f and "16,000 B" in f for f in self.findings()))

    def test_small_module_doc_over_its_budget(self):
        self.write("modules/ndopify-web-core/AGENTS.md", "x" * 4_001)
        self.assertTrue(any("ndopify-web-core/AGENTS.md" in f and "4,000 B" in f for f in self.findings()))

    def test_missing_kit_is_a_finding(self):
        self.assertTrue(any("check_kit.py: missing" in f for f in check_agents.main(self.root, self.bir)))

    def test_repository_is_clean(self):
        self.assertEqual([], check_agents.main(REPO))


if __name__ == "__main__":
    unittest.main()
