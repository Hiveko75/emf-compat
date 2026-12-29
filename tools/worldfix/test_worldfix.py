import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import nbt


class WorldCopyTest(unittest.TestCase):
    def test_rejects_nonworld_and_symbolic_links(self):
        with tempfile.TemporaryDirectory() as tmp:
            src = Path(tmp) / "original"
            src.mkdir()
            cmd = [sys.executable, str(Path(__file__).with_name("atlas_to_1_20_1.py"))]
            for args in ([], [str(src)]):
                with self.assertRaises(subprocess.CalledProcessError):
                    subprocess.run(cmd + args, check=True)
            nbt.save(src / "level.dat", "", {})
            (src / "redirect").symlink_to(src / "level.dat")
            with self.assertRaises(subprocess.CalledProcessError):
                subprocess.run(cmd + [str(src)], check=True)
            self.assertFalse((src.parent / "original-1.20.1").exists())

    def test_write_failure_preserves_previous_file(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "level.dat"
            nbt.save(path, "", {})
            with patch.object(Path, "replace", side_effect=OSError):
                with self.assertRaises(OSError):
                    nbt.save(path, "new", {})
            self.assertEqual(("", {}), nbt.load(path))
            self.assertEqual([path], list(path.parent.iterdir()))

    def test_only_the_new_copy_changes(self):
        with tempfile.TemporaryDirectory() as tmp:
            src = Path(tmp) / "original"
            src.mkdir()
            level = src / "level.dat"
            data = {
                "WorldGenSettings": (nbt.COMPOUND, {"dimensions": (nbt.COMPOUND, {"mod:x": (nbt.COMPOUND, {})})}),
                "Player": (nbt.COMPOUND, {}),
                "DataPacks": (nbt.COMPOUND, {"Enabled": (nbt.LIST, (nbt.STRING, ["vanilla", "mod"]))}),
            }
            nbt.save(level, "", {"Data": (nbt.COMPOUND, data)})
            before = level.read_bytes()
            cmd = [sys.executable, str(Path(__file__).with_name("atlas_to_1_20_1.py")), str(src)]
            subprocess.run(cmd, check=True)
            copy = Path(tmp) / "original-1.20.1" / "level.dat"
            converted = nbt.load(copy)[1]["Data"][1]
            self.assertNotIn("Player", converted)
            self.assertEqual((nbt.INT, 3465), converted["DataVersion"])
            for args in ([], [str(src)], [str(src / "nested")]):
                with self.assertRaises(subprocess.CalledProcessError):
                    subprocess.run(cmd + args, check=True)
            self.assertEqual(before, level.read_bytes())
            self.assertFalse((src / "nested").exists())
