import tempfile
import unittest
from pathlib import Path

import build_pack
import animations


class PackSafetyTest(unittest.TestCase):
    def test_existing_layers_and_missing_movement(self):
        with self.assertRaisesRegex(SystemExit, "movement layer"):
            animations.build(set())
        channels = set(animations.movement_additions())
        variables = {"var.mvmnt_" + channel for channel in channels}
        result = animations.build(variables | {"var.idl_bodyrx", "var.other"})
        state, layers = result["animations"]
        self.assertEqual(animations.STATE, state)
        self.assertEqual(variables | {"var.idl_bodyrx"}, set(layers))
        self.assertIn(animations.CAPE_LIFT, layers["var.mvmnt_bodyrx"])
        self.assertIn("-(" + animations.CAPE_LIFT + ")", layers["var.idl_bodyrx"])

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
