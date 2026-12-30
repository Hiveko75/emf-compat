"""Verify analysis configuration against the real Gradle metadata on CI."""
import unittest
from unittest.mock import patch

import configure


class AnalysisConfigurationTest(unittest.TestCase):
    def test_scanner_inputs(self):
        roots = configure.source_roots()
        essential = "extensions/essential/fabric"
        for root in ("src/client/java", "src/modern/java", "src/contrails16/java", "src/test/modern/java"):
            self.assertIn(root, roots[essential])
        for version in ("26.1.2", "1.21.11", "1.21.1"):
            self.assertIn("src/client/java", roots[f"{essential}/{version}"])
        self.assertIn("src/test/java", roots[f"{essential}/1.21.1"])
        self.assertIn("platform/fabric-26.4/java", roots["extensions/touch_n_motion"])
        self.assertIn("src/test/java", roots["extensions/touch_n_motion"])
        self.assertIn("src/test/neoforge/java", roots["extensions/touch_n_motion"])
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
        for folder in ("extensions/essential/fabric/1.21.1",
                       "extensions/equipments/neoforge/1.21.1", "extensions/touch_n_motion",
                       "extensions/nea/shared", "extensions/nea/neoforge/1.21.1",
                       "extensions/watut/shared", "extensions/watut/neoforge/1.21.1",
                       "extensions/parcool/neoforge/1.21.1", "extensions/hackers_and_slashers/neoforge/1.21.1",
                       "extensions/takeaseat/shared", "extensions/takeaseat/neoforge/1.21.1"):
            with self.subTest(folder=folder), patch.object(configure.ET, "parse") as parse:
                counter = parse.return_value.find.return_value
                counter.attrib = {"covered": "0"}
                with self.assertRaises(ValueError):
                    configure.coverage(folder)
                counter.attrib = {"covered": "1"}
                with self.assertRaises(ValueError):
                    configure.coverage(folder)
                sources = []
                for name in configure.REQUIRED_SOURCES[folder]:
                    source = configure.ET.Element("sourcefile", name=name)
                    configure.ET.SubElement(source, "counter", type="LINE", covered="1")
                    sources.append(source)
                parse.return_value.iter.return_value = sources
                self.assertEqual("sonar-jacoco.xml", configure.coverage(folder).name)

    def test_partially_measured_source_set_is_rejected(self):
        root = configure.ET.Element("report")
        for name in configure.REQUIRED_SOURCES["extensions/essential/fabric"]:
            source = configure.ET.SubElement(root, "sourcefile", name=name)
            covered = "0" if name == "CosmeticCatalog.java" else "1"
            configure.ET.SubElement(source, "counter", type="LINE", covered=covered)
        configure.ET.SubElement(root, "sourcefile", name="Other.java")
        with self.assertRaisesRegex(ValueError, "CosmeticCatalog.java"):
            configure.verify_sources("extensions/essential/fabric", root)

    def test_26_4_requires_live_settings_and_frame_coverage(self):
        report = configure.ET.Element("report")
        for name in configure.REQUIRED_SOURCES["core/shared"]:
            source = configure.ET.SubElement(report, "sourcefile", name=name)
            configure.ET.SubElement(source, "counter", type="LINE", covered="1")
        for name in ("EMFCompatConfig.java", "PoseManager.java"):
            with self.assertRaisesRegex(ValueError, name):
                configure.verify_sources("core/fabric/26.4", report)
            source = configure.ET.SubElement(report, "sourcefile", name=name)
            configure.ET.SubElement(source, "counter", type="LINE", covered="1")
        configure.verify_sources("core/fabric/26.4", report)

    def test_pose_tests_must_measure_every_loader(self):
        required = configure.REQUIRED_SOURCES["core/shared"]
        report = configure.ET.Element("report")
        for name in required - {"PoseRestoration.java"}:
            source = configure.ET.SubElement(report, "sourcefile", name=name)
            configure.ET.SubElement(source, "counter", type="LINE", covered="1")
        for folder in ("core/fabric/26.4", "core/forge/1.20.1", "core/neoforge/1.21.1"):
            with self.subTest(folder=folder), self.assertRaisesRegex(ValueError, "PoseRestoration.java"):
                configure.verify_sources(folder, report)

    def test_adapter_tests_alone_cannot_cover_game_fallbacks(self):
        folder = "extensions/touch_n_motion"
        fallbacks = {"SubLevels.java", "AeronauticRopes.java"}
        required = configure.REQUIRED_SOURCES[folder]
        self.assertTrue(fallbacks | {"SableAccess.java", "RopeAccess.java"} <= required)
        report = configure.ET.Element("report")
        for name in required - fallbacks:
            source = configure.ET.SubElement(report, "sourcefile", name=name)
            configure.ET.SubElement(source, "counter", type="LINE", covered="1")
        with self.assertRaises(ValueError) as error:
            configure.verify_sources(folder, report)
        for name in fallbacks:
            self.assertIn(name, str(error.exception))

    def test_client_reports_require_executed_game_code(self):
        folder = "extensions/touch_n_motion"
        required = configure.REQUIRED_SOURCES[folder]
        for missing in ("ClientHands.java", "Gesture.java", "LookAt.java", "SignRead.java", "PoseRunner.java",
                        "HandContacts.java", "ContactAim.java", "PlaneContact.java", "CanopyContact.java",
                        "BoatRide.java", "SupportSearch.java", "BraceMath.java", "RopePoseMath.java"):
            with self.subTest(missing=missing):
                self.assertIn(missing, required)
                report = configure.ET.Element("report")
                for name in required:
                    source = configure.ET.SubElement(report, "sourcefile", name=name)
                    covered = "0" if name == missing else "1"
                    configure.ET.SubElement(source, "counter", type="LINE", covered=covered)
                with self.assertRaises(ValueError) as error:
                    configure.verify_sources(folder, report)
                self.assertIn(missing, str(error.exception))

    def test_python_sources_are_not_tests(self):
        tests = configure.python_tests().split(",")
        self.assertIn("tools/publish/test_selection.py", tests)
        self.assertIn(".github/sonar/test_configure.py", tests)
        self.assertNotIn("tools/publish/publish.py", tests)
        self.assertNotIn("tools/dev/jfmt.py", tests)
        for files in ("tools/publish/publish.py", "unsupported/test_file.py"):
            with patch.object(configure.subprocess, "check_output", return_value=files):
                with self.assertRaises(ValueError):
                    configure.python_tests()

    def test_empty_metadata_fails(self):
        with patch.object(configure.Path, "read_text", return_value="[]"):
            with self.assertRaises(ValueError):
                configure.bytecode("core/fabric/26.4")
