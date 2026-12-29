"""Exercise terminal state changes without access to publishing services."""
import io
from pathlib import Path
import tempfile
import unittest
from unittest.mock import Mock, patch
from urllib.error import HTTPError

import publish
import publish_tui as ui


class SelectionTest(unittest.TestCase):
    def setUp(self):
        self.win = Mock()
        self.win.getmaxyx.return_value = (28, 120)
        self.enterContext(patch.object(ui.curses, "color_pair", return_value=0))
        self.enterContext(patch.object(ui.curses, "curs_set"))
        self.enterContext(patch.object(ui, "ACTIVE", list(ui.SITES)))
        self.enterContext(patch.object(ui, "NOTICES", ["Fixture notice"]))
        self.enterContext(patch.object(ui, "keychain_read", return_value=""))
        self.enterContext(patch.object(ui, "keychain_write"))
        self.enterContext(patch.object(ui, "upload_all"))
        self.enterContext(patch.object(ui.cf, "remember"))
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        root = Path(tmp.name)
        self.enterContext(patch.object(publish, "ROOT", root))
        (root / "fixture.jar").write_bytes(b"fixture")
        (root / "log.md").write_text("## 1.0\n\nNotes\n")
        self.mod = dict(file="fixture.jar", name="EMF Compat: Test 1.0", version_number="1.0",
                        loader="fabric", game_version="26.4", project_id="fixture", changelog="log.md",
                        dependencies=[dict(project_id="a", slug="first", dependency_type="required"),
                                      dict(project_id="b", slug="second", cf_slug="second", dependency_type="optional")])
        self.version = ui.Version(self.mod, {"cf_id": 10})
        self.addon = ui.Addon("example", [self.version])

    def test_login_rejects_empty_selection_and_masks_input(self):
        with patch.object(ui, "verify_sites", return_value={"Modrinth": "fixture"}) as verify, \
                patch.object(ui, "read_key", side_effect=[None, "\n", " ", "\n", "x", "\b", "\x15",
                                                        "\t", "\t", "\x0b", "fixture", "\n"]):
            self.assertEqual({"Modrinth": "fixture"}, ui.login(self.win))
            verify.assert_called_once()
            self.assertFalse(verify.call_args.args[-1])
            self.assertNotIn("fixture", str(self.win.addstr.call_args_list))
        with patch.object(ui, "read_key", return_value="\x1b"):
            self.assertIsNone(ui.login(self.win))

    def test_no_retry_or_rewrite_for_unchanged_saved_login(self):
        used = {site: True for site in ui.SITES}
        tokens = {site: "fixture" for site in ui.SITES}
        stored = dict(tokens, Modrinth="earlier")
        notes = {}
        ui.keychain_write.return_value = False
        with patch.object(ui, "modrinth_user", return_value="sample"), patch.object(ui.cf, "check_token"):
            result = ui.verify_sites(self.win, used, tokens, stored, notes, True)
        self.assertEqual(tokens, result)
        ui.keychain_write.assert_called_once_with("Modrinth", "fixture")
        self.assertIn("did not take", notes["Modrinth"][0])

    def test_cancel_after_unsuccessful_login_and_ignore_nontext_keys(self):
        tokens = {"Modrinth": "before"}
        for key in (" ", "\x01", ui.curses.KEY_RIGHT):
            ui.edit_token(key, "Modrinth", tokens, {}, {})
        self.assertEqual({"Modrinth": "before"}, tokens)
        with patch.object(ui, "verify_sites", return_value=None) as verify, \
                patch.object(ui, "read_key", side_effect=["x", "\n", "\x1b"]):
            self.assertIsNone(ui.login(self.win))
        verify.assert_called_once()

    def test_cursor_clamps_and_long_changelogs_leave_the_footer_visible(self):
        self.addon.versions.append(ui.Version(dict(self.mod, version_number="1.1"), {"cf_id": 10}))
        self.win.getch.side_effect = [ui.curses.KEY_UP, ui.curses.KEY_DOWN, ui.curses.KEY_DOWN, 27]
        with patch.object(ui, "draw_addon") as draw:
            ui.addon_screen(self.win, self.addon, {})
        self.assertEqual([0, 0, 1, 1], [call.args[2] for call in draw.call_args_list])
        self.version.changelog = "long text " * 120
        with patch.object(ui, "put") as put:
            ui.draw_details(self.win, self.version, 0, 12, 40)
        self.assertEqual(9, max(call.args[1] for call in put.call_args_list))
        ui.upload_all.assert_not_called()

    def test_list_and_details(self):
        self.win.getch.side_effect = [ord(" "), ord("p")]
        self.assertEqual("publish", ui.addon_list(self.win, [self.addon], {}, ["error"]))
        self.assertEqual(2, len(self.addon.ticked()))
        self.win.getch.side_effect = [ord("n"), ord("p"), ord("m"), ord("c"), ord("p"), ord("q")]
        with patch.object(ui, "confirm", return_value=False) as confirm:
            ui.addon_screen(self.win, self.addon, {})
            confirm.assert_called_once()
            ui.upload_all.assert_not_called()
        self.assertEqual(2, len(self.addon.ticked()))
        self.win.getch.side_effect = [ord("u"), ord("a"), 27]
        ui.addon_screen(self.win, self.addon, {})
        ui.cf.remember.assert_called_once_with(10, ("fabric", "26.4", "1.0"))
        self.assertEqual([(self.version, "Modrinth")], self.addon.ticked())
        ui.select_versions(self.addon, self.version, ord(" "))
        self.assertEqual([], self.addon.ticked())

    def test_unavailable_versions_cannot_be_selected(self):
        missing = ui.Version(dict(self.mod, file="absent"), {})
        unavailable = ui.Version(dict(self.mod, project_id=None), {})
        addons = [ui.Addon("missing", [missing]), ui.Addon("unavailable", [unavailable])]
        self.win.getch.side_effect = [ui.curses.KEY_DOWN, ord(" "), ui.curses.KEY_UP, ord(" "), ord("q")]
        self.assertEqual("quit", ui.addon_list(self.win, addons, {}, []))
        for addon in addons:
            ui.draw_addon(self.win, addon, 0, "test")
            self.assertFalse(addon.ticked())
        with patch.object(ui, "ACTIVE", ["Modrinth"]):
            ui.draw_addon(self.win, self.addon, 0, "")
            ui.select_versions(self.addon, self.version, ord("c"))
            self.assertFalse(self.version.tick["CurseForge"])

    def test_plan_separates_skips_and_invalid_files(self):
        broken = dict(self.mod, file="missing.jar")
        incomplete = dict(self.mod, changelog="missing.md")
        with patch.object(publish, "published_versions", return_value={("fabric", "26.4", "1.0")}):
            planned, skipped, problems = publish.plan_uploads([self.mod, broken, incomplete])
        self.assertEqual([], planned)
        self.assertEqual(1, len(skipped))
        self.assertEqual(2, len(problems))
        self.assertIn("no jar", problems[0])
        self.assertIn("section", problems[1])
        with patch("builtins.print") as output:
            publish.show_plan([], skipped, problems, False)
            self.assertIn("already published", str(output.call_args_list))
            self.assertIn("PROBLEM", str(output.call_args_list))

    def test_upload_plan_stops_on_error(self):
        plan = [(self.mod, self.version.jar, "notes")] * 2
        with patch.object(publish, "upload", return_value="fake") as post, patch.object(publish.time, "sleep"):
            self.assertEqual(0, publish.upload_plan(plan, "fixture"))
            self.assertEqual(2, post.call_count)
            post.reset_mock()
            post.side_effect = HTTPError(publish.API, 400, "", {}, io.BytesIO(b"error"))
            self.assertEqual(1, publish.upload_plan(plan, "fixture"))
            post.assert_called_once()
