"""Use isolated fixtures. Never start the game or signal a real process."""
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import devrun as driver


class HarnessTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.run_dir = Path(tmp.name) / "run"
        self.profile = Path(tmp.name) / "profile"
        self.queue = self.run_dir / "mctest"
        self.queue.mkdir(parents=True)
        self.enterContext(patch.multiple(driver, RUN=self.run_dir, PROFILE=self.profile))
        self.start = self.enterContext(patch.object(driver.subprocess, "Popen"))
        self.kill = self.enterContext(patch.object(driver.os, "killpg", create=True))
        self.enterContext(patch.object(driver.time, "sleep"))

    def test_prepare_separate_copy_and_reuse(self):
        resources = self.profile / "resourcepacks"
        (resources / driver.PACKS[0]).mkdir(parents=True)
        archive = resources / driver.PACKS[1]
        archive.write_bytes(b"fixture")
        (self.profile / "saves/test").mkdir(parents=True)
        (self.profile / "options.txt").write_text("fullscreen:true\nkey_other:0\nkey_key.jump:1\n")
        dest = self.run_dir / "resourcepacks"
        dest.mkdir()
        (dest / archive.name).symlink_to(archive)
        self.start.return_value.pid = 123
        self.assertEqual(123, driver.launch()["pid"])
        self.assertFalse((dest / archive.name).is_symlink())
        self.assertEqual(b"fixture", (dest / archive.name).read_bytes())
        self.assertTrue((dest / driver.PACKS[0]).is_dir())
        self.assertTrue((self.run_dir / "saves/test").is_dir())
        options = (self.run_dir / "options.txt").read_text()
        self.assertIn("fullscreen:false", options)
        self.assertIn("key_key.jump:1", options)
        self.assertNotIn("key_other", options)
        with self.assertRaises(SystemExit):
            driver.launch()
        stale = self.queue / "inbox/stale"
        stale.touch()
        (self.queue / "pid").unlink()
        archive.write_bytes(b"new")
        driver.launch()
        self.assertFalse(stale.exists())
        self.assertEqual(b"fixture", (dest / archive.name).read_bytes())

    def test_bad_world_and_invalid_pid(self):
        for name in ("", ".", "..", "../copy", "/root"):
            with self.assertRaises(SystemExit):
                driver.launch(name)
        self.start.assert_not_called()
        for value in ("bad", "-2", "0", "1"):
            (self.queue / "pid").write_text(value)
            self.assertIsNone(driver.pid())
        self.kill.assert_not_called()
        (self.queue / "pid").write_text("123")
        self.kill.side_effect = ProcessLookupError
        self.assertIsNone(driver.pid())

    def test_status_and_reply(self):
        status = self.queue / "status.json"
        status.write_text("{")
        self.assertIsNone(driver.status()["driver"])
        status.write_text('{"ready":true}')
        self.assertTrue(driver.status()["driver"]["ready"])
        with self.assertRaises(SystemExit):
            driver.steps([])
        (self.queue / "inbox").mkdir()
        (self.queue / "outbox").mkdir()
        answer = self.queue / "outbox/2000.json"
        answer.write_text('{"ok":true}')
        with patch.object(driver, "pid", return_value=123), patch.object(driver.time, "time", return_value=2):
            self.assertEqual({"ok": True}, driver.steps([{"wait": 5}]))
        self.assertFalse(answer.exists())
        self.assertEqual([{"wait": 5}], json.loads((self.queue / "inbox/2000.json").read_text())["steps"])
        with patch.object(driver, "pid", side_effect=[123, None]):
            self.assertEqual({"error": "game exited"}, driver.steps([]))
        with patch.object(driver, "pid", return_value=123), patch.object(driver.time, "time", side_effect=[3, 3, 200, 201]):
            self.assertIn("no answer", driver.steps([])["error"])

    def test_stop_only_mock_process_group(self):
        self.assertEqual("not running", driver.stop())
        with patch.object(driver, "pid", side_effect=[123, None]):
            self.assertEqual("stopped 123", driver.stop())
        self.kill.assert_called_once_with(123, driver.signal.SIGTERM)
        with patch.object(driver, "pid", return_value=123):
            self.assertEqual("killed 123", driver.stop())
        self.kill.assert_called_with(123, driver.signal.SIGKILL)
