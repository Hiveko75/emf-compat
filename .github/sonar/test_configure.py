"""Verify analysis configuration against the real Gradle metadata on CI."""
import unittest
from unittest.mock import patch

import configure


class AnalysisConfigurationTest(unittest.TestCase):
    def test_scanner_inputs(self):
        roots = configure.source_roots()
        self.assertIn("src/client/java", roots["extensions/essential/fabric"])
        self.assertIn("platform/fabric-26.4/java", roots["extensions/touch_n_motion"])
        self.assertIn("src/test/java", roots["core/neoforge/1.21.1"])
        for folder, consumer in configure.CONSUMERS.items():
            self.assertIn(folder, roots)
            self.assertIn(consumer, roots)
        self.assertGreaterEqual(len(roots), 65)

    def test_unknown_paths_fail(self):
        for path in ("other/Unknown.java", "core/src/invalid/Unknown.java"):
            with patch.object(configure.subprocess, "check_output", return_value=path):
                with self.assertRaises(ValueError):
                    configure.source_roots()

    def test_missing_coverage_fails(self):
        with patch.object(configure.ET, "parse") as parse:
            parse.return_value.find.return_value = None
            with self.assertRaises(ValueError):
                configure.coverage("core/fabric/26.4")

    def test_new_java_suites_require_nonempty_reports(self):
        for folder in ("extensions/equipments/neoforge/1.21.1", "extensions/touch_n_motion"):
            with self.subTest(folder=folder), patch.object(configure.ET, "parse") as parse:
                counter = parse.return_value.find.return_value
                counter.attrib = {"covered": "0"}
                with self.assertRaises(ValueError):
                    configure.coverage(folder)
                counter.attrib = {"covered": "1"}
                self.assertEqual("sonar-jacoco.xml", configure.coverage(folder).name)

    def test_empty_metadata_fails(self):
        with patch.object(configure.Path, "read_text", return_value="[]"):
            with self.assertRaises(ValueError):
                configure.bytecode("core/fabric/26.4")
