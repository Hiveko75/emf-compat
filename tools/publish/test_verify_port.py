"""Offline packaging checks using in-memory ZIP fixtures."""
import io
import json
import unittest
from zipfile import ZipFile

from verify_port import ESSENTIAL, PORT, verify_bundle

LATE = "essential_emf_compat.essential.mixins.json"


def fixture(mod=ESSENTIAL, *, omit=None, entries=None, version=None, classes=None, minecraft=None):
    data = io.BytesIO()
    release, game, name = PORT[mod]
    if entries is None:
        entries = [{"config": name, "environment": "client"}] if mod == ESSENTIAL else [name]
    meta = {"id": mod, "version": version or release, "depends": {"minecraft": game if minecraft is None else minecraft}, "mixins": entries}
    config = {"package": "example", "client": ["Hook"] if classes is None else classes}
    with ZipFile(data, "w") as jar:
        jar.writestr("fabric.mod.json", json.dumps(meta))
        for path in [name, LATE] if mod == ESSENTIAL else [name]:
            if path != omit:
                jar.writestr(path, json.dumps(config))
        if omit != "class":
            jar.writestr("example/Hook.class", b"fixture")
    return data


class PortTest(unittest.TestCase):
    def test_complete_port_and_essential_only(self):
        verify_bundle([fixture(mod) for mod in PORT], False)
        verify_bundle([fixture()], True)
        with self.assertRaisesRegex(ValueError, "unexpected"):
            verify_bundle([fixture("emf_compat_core")], True)

    def test_motion_requires_exact_minecraft_pair(self):
        mod = "touch_n_motion"
        self.assertEqual(PORT[mod][1], ["26.4", "26.4.1"])
        for target in ("26.4", "26.4.1", "~26.4", ["26.4", "26.4.1", "26.4.2"]):
            with self.subTest(target=target), self.assertRaisesRegex(ValueError, "Minecraft target"):
                verify_bundle([fixture(mod, minecraft=target)], False)

    def test_malformed_or_missing_configs(self):
        name = PORT[ESSENTIAL][2]
        for options in ({"omit": name}, {"omit": LATE}, {"omit": "class"},
                        {"entries": [name, {"config": "missing.json"}]}, {"entries": [{}]},
                        {"entries": []}, {"entries": name}, {"classes": []},
                        {"classes": "Hook"}, {"version": "1.0.0+26.4"}):
            with self.subTest(options=options), self.assertRaises((KeyError, ValueError)):
                verify_bundle([fixture(**options)], True)

    def test_missing_and_duplicate_modules(self):
        with self.assertRaisesRegex(ValueError, "Missing modules"):
            verify_bundle([fixture()], False)
        with self.assertRaisesRegex(ValueError, "duplicate"):
            verify_bundle([fixture(), fixture()], True)
