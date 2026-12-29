"""Offline regression for the shared Modrinth/CurseForge publication map."""
import contextlib
import io
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import ANY, patch

import publish


class DependencyTest(unittest.TestCase):
    def test_apply_uses_the_modrinth_key_and_keeps_version_pins(self):
        import sync_deps
        import sys
        mod = dict(project_id="a", name="Test mod", game_version="26.4", loader="fabric",
                   version_number="1", dependencies=[dict(project_id="b", slug="b", dependency_type="required")])
        dep = dict(project_id="b", version_id="pinned", dependency_type="optional")
        version = dict(id="v", loaders=["fabric"], game_versions=["26.4"], version_number="1", dependencies=[dep])
        with patch.object(sys, "argv", ["sync_deps.py", "--apply"]), \
                patch.object(sync_deps, "versions", return_value=[version]), \
                patch.object(sync_deps, "keychain_read", return_value="fixture") as key, \
                patch.object(sync_deps, "patch") as update, patch.object(sync_deps, "MAP") as manifest:
            manifest.read_text.return_value = json.dumps({"modules": [mod]})
            self.assertEqual(0, sync_deps.main())
            key.assert_called_once_with("Modrinth")
            update.assert_called_once_with("v", [{**dep, "dependency_type": "required"}], "fixture")

    def test_ledger_failure_stops_the_queue_without_retrying(self):
        from types import SimpleNamespace
        from unittest.mock import Mock
        import publish_tui as ui
        import curseforge
        win = Mock()
        win.getmaxyx.return_value = (24, 80)
        item = SimpleNamespace(mod=dict(name="Fixture", loader="fabric", game_version="26.4"), state={}, tick={})
        with patch.object(ui, "send", side_effect=curseforge.LedgerFailure(123)) as send, \
                patch.object(ui, "title"), patch.object(ui, "footer"), patch.object(ui, "put"), \
                patch.object(ui.curses, "color_pair", return_value=0):
            ui.upload_all(win, [(item, "CurseForge")] * 2, {"CurseForge": "fixture"})
            send.assert_called_once()
            self.assertEqual(ui.PUBLISHED, item.state["CurseForge"])
            self.assertFalse(item.tick["CurseForge"])

    def test_existing_version_and_file_constraints_survive_sync(self):
        from sync_deps import merge_dependencies
        pinned = {"project_id": "p", "version_id": "v", "dependency_type": "optional"}
        file = {"file_name": "example.jar", "dependency_type": "embedded"}
        merged = merge_dependencies([pinned, file], {"p": "required", "q": "optional"})
        self.assertEqual([{**pinned, "dependency_type": "required"}, file,
                          {"project_id": "q", "dependency_type": "optional"}], merged)
        self.assertEqual("optional", pinned["dependency_type"])

    def test_ledger_failure_preserves_successful_remote_id(self):
        import curseforge
        with tempfile.TemporaryDirectory() as tmp, patch.object(curseforge, "open_api") as post, \
                patch.object(curseforge, "remember", side_effect=OSError):
            jar = Path(tmp) / "fixture.jar"
            jar.write_bytes(b"fixture")
            post.return_value.__enter__.return_value = io.BytesIO(b'{"id":123}')
            with self.assertRaises(curseforge.LedgerFailure) as result:
                curseforge.upload(1, {}, jar, "fixture", ("test", "1", "2"))
            self.assertEqual(123, result.exception.file_id)
            post.assert_called_once()


class PublisherTest(unittest.TestCase):
    @staticmethod
    def run_publisher(modules, arguments):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            (root / "mod.jar").write_bytes(b"test artifact")
            (root / "CHANGELOG.md").write_text("## 1.1.0\n\nRelease notes.\n")
            mapping = root / "projects.json"
            mapping.write_text(json.dumps({"modules": modules}))
            output = io.StringIO()
            with patch.object(publish, "ROOT", root), patch.object(publish, "MAP", mapping), \
                    patch("sys.argv", ["publish.py", *arguments]), \
                    patch.object(publish, "published_versions", return_value=set()) as lookup, \
                    patch.object(publish, "upload") as upload, \
                    contextlib.redirect_stdout(output):
                status = publish.main()
            upload.assert_not_called()
            return status, output.getvalue(), lookup

    @staticmethod
    def module(addon, project):
        return {"addon": addon, "project_id": project, "publish": True,
                "name": addon + " 1.1.0", "version_number": "1.1.0", "loader": "fabric",
                "game_version": "1.21.1", "file": "mod.jar", "changelog": "CHANGELOG.md",
                "dependencies": []}

    def test_filters_never_select_unpublished_or_wrong_loader_builds(self):
        chosen = self.module("chosen", "target")
        others = [self.module("other", "other"), dict(chosen, publish=False),
                  dict(chosen, loader="forge"), dict(chosen, game_version="26.3")]
        filters = ["--only", "chosen", "--loader", "fabric", "--mc", "1.21.1"]
        status, _, lookup = self.run_publisher(others, filters)
        self.assertEqual(1, status)
        lookup.assert_not_called()
        status, output, lookup = self.run_publisher([chosen, *others], [*filters, "--show-payload"])
        self.assertEqual(0, status)
        lookup.assert_called_once_with("target", ANY)
        self.assertIn('"project_id": "target"', output)

    def test_curseforge_only_selection_never_contacts_modrinth_even_with_upload(self):
        status, output, lookup = self.run_publisher([self.module("cf_only", None)], ["--upload"])
        self.assertEqual(status, 0)
        self.assertIn("no Modrinth project", output)
        self.assertIn("publish_tui.py", output)
        lookup.assert_not_called()

    def test_mixed_map_keeps_modrinth_dry_run_and_skips_curseforge_only(self):
        status, output, lookup = self.run_publisher(
            [self.module("cf_only", None), self.module("both_sites", "mr-id")], [])
        self.assertEqual(status, 0)
        self.assertIn("to upload: 1", output)
        self.assertIn("problems: 0", output)
        self.assertIn("dry run: nothing was sent", output)
        lookup.assert_called_once_with("mr-id", ANY)


if __name__ == "__main__":
    unittest.main()
