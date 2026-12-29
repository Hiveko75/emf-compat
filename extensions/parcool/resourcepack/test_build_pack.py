import tempfile
import unittest
from pathlib import Path

import build_pack


class PackSafetyTest(unittest.TestCase):
    def test_missing_anchor_rejected(self):
        with self.assertRaisesRegex(SystemExit, 'insertion point'):
            build_pack.patch('{"models": []}')

    def test_output_must_not_own_source(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            out = root / build_pack.PACK_NAME
            out.mkdir()
            archive = out / "input.zip"
            archive.write_bytes(b"fixture")
            for source in (out, archive):
                with self.assertRaises(SystemExit):
                    build_pack.main([str(source), str(root)])
                self.assertEqual(b"fixture", archive.read_bytes())

    def test_linked_output_rejected(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            (root / build_pack.BUILTIN_ID).symlink_to(root, target_is_directory=True)
            with self.assertRaises(SystemExit):
                build_pack.main(["--builtin", str(root), str(root)])
