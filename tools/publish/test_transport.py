"""Offline publisher safety tests."""
import io
import json
import subprocess
import unittest
from unittest.mock import patch
from urllib.error import HTTPError
from urllib.request import Request

import curseforge
import publish
import publish_tui as ui
import sync_deps
import transport


class TransportTest(unittest.TestCase):
    def test_api_hosts_and_schemes(self):
        with patch.object(transport, "build_opener") as build:
            for url in ("file:///tmp/sample", "http://api.modrinth.com", "https://api.modrinth.com.example.org"):
                with self.assertRaises(ValueError):
                    transport.open_api(Request(url), timeout=1)
            build.assert_not_called()
            for origin in (publish.API, curseforge.UPLOAD_API, curseforge.WIDGET):
                req = Request(origin)
                transport.open_api(req, timeout=30)
                build.return_value.open.assert_called_with(req, timeout=30)

    def test_redirects(self):
        redirect = transport.SameOriginRedirect()
        req = Request(publish.API, headers={"Authorization": "fixture"})
        for target in ("https://example.org/", "http://api.modrinth.com/", curseforge.WIDGET):
            with self.assertRaises(HTTPError):
                redirect.redirect_request(req, None, 302, "", {}, target)
        moved = redirect.redirect_request(req, None, 302, "", {}, publish.API + "/user")
        self.assertEqual(req.host, moved.host)

    def test_authenticated_and_public_reads(self):
        with patch.object(ui, "open_api") as api:
            api.return_value.__enter__.return_value = io.BytesIO(b'{"username":"fixture"}')
            self.assertEqual("fixture", ui.modrinth_user("test"))
        with patch.object(publish, "open_api") as api:
            api.return_value.__enter__.return_value = io.BytesIO(b'[]')
            self.assertEqual([], publish.api_get("/projects"))
        with patch.object(curseforge, "open_api") as api, patch.object(curseforge, "ledger", return_value={}):
            api.return_value.__enter__.return_value = io.BytesIO(b'[]')
            curseforge.check_token("test")
            api.return_value.__enter__.return_value = io.BytesIO(b'{"files":[]}')
            self.assertEqual(set(), curseforge.published_keys(1, {}))
        with patch.object(sync_deps, "open_api") as api:
            api.return_value.__enter__.return_value.status = 204
            sync_deps.patch("v", [], "test")
            api.return_value.__enter__.return_value.status = 200
            with self.assertRaises(RuntimeError):
                sync_deps.patch("v", [], "test")


class KeychainTest(unittest.TestCase):
    def test_keychain_command_and_readback(self):
        with patch.object(ui.subprocess, "run") as run:
            run.return_value.stdout = "fixture\n"
            self.assertTrue(ui.keychain_write("Modrinth", "fixture"))
            write, read = run.call_args_list
            self.assertEqual(["/usr/bin/security", "-i"], write.args[0])
            self.assertIn('"fixture"', write.kwargs["input"])
            self.assertTrue(write.kwargs["check"])
            self.assertTrue(read.kwargs["check"])
            self.assertFalse(ui.keychain_write("Modrinth", "different"))
            run.reset_mock()
            for value in ("", "a\nb", 'a"b', "a\\b", "a\rb", "\0"):
                self.assertFalse(ui.keychain_write("Modrinth", value))
            run.assert_not_called()

    def test_keychain_errors(self):
        for exc in (OSError(), subprocess.CalledProcessError(1, "test"), subprocess.TimeoutExpired("test", 15)):
            with patch.object(ui.subprocess, "run", side_effect=exc):
                self.assertEqual("", ui.keychain_read("CurseForge"))
                self.assertFalse(ui.keychain_write("CurseForge", "fixture"))

    def test_verification(self):
        use = dict.fromkeys(ui.SITES, True)
        tokens = dict.fromkeys(ui.SITES, "fixture")
        stored = dict.fromkeys(ui.SITES, "")
        notes = {}
        with patch.object(ui, "message"), patch.object(ui, "modrinth_user") as user, \
                patch.object(ui, "keychain_write", return_value=False) as save, \
                patch.object(curseforge, "check_token") as check, patch.object(ui, "NOTICES", []):
            user.return_value = "test"
            self.assertEqual(tokens, ui.verify_sites(None, use, tokens, stored, notes, True))
            self.assertEqual(2, save.call_count)
            self.assertIn("Keychain", notes["CurseForge"][0])
            check.side_effect = OSError("offline")
            self.assertIsNone(ui.verify_sites(None, use, tokens, stored, notes, True))
            self.assertIn("offline", notes["CurseForge"][0])
            use["CurseForge"] = False
            user.side_effect = HTTPError(publish.API, 401, "", {}, None)
            self.assertEqual({"Modrinth": "fixture"}, ui.verify_sites(None, use, tokens, stored, notes, False))
            self.assertTrue(ui.NOTICES)
            user.side_effect = HTTPError(publish.API, 403, "", {}, None)
            self.assertIsNone(ui.verify_sites(None, use, tokens, stored, notes, False))
            self.assertEqual("", tokens["Modrinth"])


class SyncTest(unittest.TestCase):
    def test_exact_loader_then_latest(self):
        mod = dict(loader="fabric", game_version="26.4", version_number="1")
        old = dict(loaders=["fabric"], game_versions=["26.4"], version_number="1", date_published="2025")
        recent = dict(old, version_number="2", date_published="2026")
        self.assertEqual(old, sync_deps.matching_version(mod, [recent, old]))
        self.assertEqual(recent, sync_deps.matching_version(dict(mod, version_number="3"), [old, recent]))
        self.assertIsNone(sync_deps.matching_version(dict(mod, loader="forge"), [old]))
        self.assertIsNone(sync_deps.matching_version(dict(mod, game_version="26.3"), [old]))

    def test_missing_projects_or_versions(self):
        mods = [{"project_id": None}, {"project_id": "missing"}, {"project_id": "empty"}]
        with patch.object(sync_deps, "MAP") as manifest, patch.object(sync_deps.time, "sleep"), \
                patch.object(sync_deps, "versions", side_effect=[None, []]) as lookup:
            manifest.read_text.return_value = json.dumps({"modules": mods})
            self.assertEqual([], sync_deps.plan_changes())
            self.assertEqual(["missing", "empty"], [c.args[0] for c in lookup.call_args_list])
