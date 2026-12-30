"""Map tracked sources to distinct scanner modules for each loader and version."""
import json
import subprocess
import xml.etree.ElementTree as ET
from pathlib import Path


def source_roots():
    files = subprocess.check_output(["git", "ls-files", "*.java"], text=True).splitlines()
    roots = {}
    for path in files:
        if "/src/" in path:
            folder, relative = path.split("/src/", 1)
            root = "src/" + relative.split("/java/", 1)[0] + "/java"
        elif "/platform/fabric-26.4/java/" in path:
            folder = path.split("/platform/", 1)[0]
            root = "platform/fabric-26.4/java"
        else:
            raise ValueError(f"Unmapped Java file {path}")
        if not path.startswith(f"{folder}/{root}/"):
            raise ValueError(path)
        roots.setdefault(folder, set()).add(root)
    return roots


# Shared sources are compiled by each consumer. Index once using a real
# consumer's classpath, with its matching coverage report when available.
CONSUMERS = {
    "extensions/nea/shared": "extensions/nea/neoforge/1.21.1",
    "extensions/watut/shared": "extensions/watut/neoforge/1.21.1",
    "core/shared": "core/fabric/26.4",
    "extensions/takeaseat/shared": "extensions/takeaseat/neoforge/1.21.1",
    "extensions/takeaseat/fabric/shared": "extensions/takeaseat/fabric/26.2",
    "extensions/gliders/shared": "extensions/gliders/fabric/26.2",
    "extensions/exposure/shared": "extensions/exposure/fabric/1.21.1",
    "extensions/immersive_melodies/shared": "extensions/immersive_melodies/fabric/1.21.1",
    "extensions/supplementaries/shared": "extensions/supplementaries/fabric/1.21.1",
}


def bytecode(folder):
    base = Path(CONSUMERS.get(folder, folder))
    if folder == "extensions/essential/fabric":
        base /= "26.4"
    if folder in {"extensions/touch_n_motion", "extensions/better_combat/fabric"}:
        # The checked-in Stonecutter node comes first, then platform-only types.
        primary = "26.2" if folder.endswith("/fabric") else "1.21.1-neoforge"
        paths = sorted(base.glob("versions/*/sonar-bytecode.json"),
                       key=lambda path: (path.parent.name != primary, path))
    else:
        paths = [base / "sonar-bytecode.json"]
    outputs = [item for path in paths for item in json.loads(path.read_text())]
    binaries = [item["classes"] for item in outputs if not item["test"]]
    tests = [item["classes"] for item in outputs if item["test"]]
    libraries = sorted({jar for item in outputs if not item["test"] for jar in item["libraries"]})
    test_libraries = sorted({jar for item in outputs if item["test"] for jar in item["libraries"]})
    if not binaries or not libraries:
        raise ValueError(f"No analysis bytecode or dependencies for {folder}")
    source = next(item["source"] for item in outputs if not item["test"])
    return binaries, tests, libraries, test_libraries, source


REQUIRED_SOURCES = {
    "extensions/nea/shared": {"AnimationSelection.java"},
    "extensions/nea/neoforge/1.21.1": {"AnimationSelection.java"},
    "extensions/watut/shared": {"WatutCompat.java"},
    "extensions/watut/neoforge/1.21.1": {"WatutCompat.java"},
    "extensions/takeaseat/shared": {"SeatCapture.java"},
    "extensions/takeaseat/neoforge/1.21.1": {"SeatCapture.java"},
    "core/shared": {"BodyStates.java", "ConfigRegistry.java", "PoseSources.java", "CrouchCapture.java",
                    "PoseRestoration.java", "PoseInterpolator.java", "ConfigRows.java"},
    "extensions/essential/fabric": {"WingTips.java", "WingPairs.java", "CosmeticCatalog.java",
                                    "WingMeasurement.java", "WingTracking.java", "EmptyVertices.java", "WingAccess.java", "MixinRegistration.java",
                                    "WingCapture.java", "WingEmitters.java", "EssentialWings.java"},
    "extensions/essential/fabric/1.21.1": {"LegacyTrails.java", "WingCapture.java"},
    "extensions/touch_n_motion": {
        "HandInput.java", "ModAccess.java", "CanopySearch.java", "CannonMethods.java",
        "ModBinding.java", "SimControls.java", "ShadowPass.java", "PlayerApis.java",
        "CannonMotion.java", "CuriosAccess.java", "BoardPicture.java", "TrainAccess.java",
        "WheelReading.java", "LeverAccess.java", "ThrottleEffort.java", "MenuChanges.java", "PlantGesture.java", "PlantReach.java",
        "PartInertia.java", "InertiaFrame.java", "CanopyExtent.java",
        "CockpitContact.java", "MountGeometry.java", "HandTarget.java",
        "PaddleStroke.java", "TurnFooting.java", "FootGrounding.java", "ReachTarget.java", "LowReach.java",
        "BoatRide.java", "HandsDetails.java", "HandsState.java",
        "TerrainBalance.java", "LeverStep.java", "NeaCompat.java", "CannonAim.java",
        "Gesture.java", "ShakeOff.java", "ButtonPress.java", "Fright.java", "LookAt.java", "Fishing.java",
        "AnimalCare.java", "Mining.java", "LeadHold.java", "BlockUse.java", "CockpitControls.java",
        "MountShape.java", "Crafter.java", "CraftingTable.java", "ValuePanel.java",
        "ItemRest.java", "DoorHold.java", "HeavyThrottle.java",
        "WallSqueeze.java", "WallStance.java", "TorsoLean.java", "Anchor.java", "FenceLean.java",
        "TransportGrip.java", "TransportStance.java", "CrankStance.java", "TableSupport.java",
        "InteractionRuntime.java", "ContactRelease.java", "ContactPose.java", "ClientHands.java",
        "SignRead.java", "CameraMotion.java", "PoseRunner.java", "Candidate.java",
        "HandContacts.java", "ContactAim.java", "PlaneContact.java", "CanopyContact.java",
        "SupportSearch.java", "BraceMath.java", "RopePoseMath.java", "ToolSwing.java", "ContactReach.java",
        "SableAccess.java", "RopeAccess.java", "SubLevels.java", "AeronauticRopes.java",
        "PoseInertia.java", "PhysicsAssembler.java", "ClientWorld.java", "WheelAnchor.java", "CitadelParts.java",
    },
    "extensions/equipments/neoforge/1.21.1": {"TextureLayout.java", "ShellPart.java"},
    "extensions/parcool/neoforge/1.21.1": {
        "ActionAccess.java", "CarryAccess.java", "BarSwing.java", "LedgeSearch.java",
        "ParCoolHandIK.java", "PackBlend.java", "ParCoolPackVariables.java",
    },
    "extensions/hackers_and_slashers/neoforge/1.21.1": {"StanceAccess.java", "BodyBridge.java"},
}


def verify_sources(folder, report):
    """A populated module report can still lose an entire source set."""
    required = REQUIRED_SOURCES.get("core/shared" if folder.startswith("core/") else folder)
    if folder == "core/fabric/26.4":
        required = required | {"PoseManager.java", "EMFCompatConfig.java"}
    if not required:
        return
    measured = set()
    for source in report.iter("sourcefile"):
        counter = source.find("./counter[@type='LINE']")
        if counter is not None and int(counter.attrib["covered"]) > 0:
            measured.add(source.attrib["name"])
    missing = required - measured
    if missing:
        raise ValueError(f"No measured lines in {folder} for {sorted(missing)}")


def coverage(folder):
    base = Path(CONSUMERS.get(folder, folder))
    if folder == "extensions/essential/fabric":
        base /= "26.4"
    elif folder == "extensions/touch_n_motion":
        base /= "versions/1.21.1-neoforge"
    elif not folder.startswith(("core/", "extensions/essential/fabric/")) and base not in (
            Path("extensions/gliders/fabric/26.2"), Path("extensions/equipments/neoforge/1.21.1"),
            Path("extensions/parcool/neoforge/1.21.1"), Path("extensions/hackers_and_slashers/neoforge/1.21.1"),
            Path("extensions/takeaseat/neoforge/1.21.1"), Path("extensions/nea/neoforge/1.21.1"),
            Path("extensions/watut/neoforge/1.21.1")):
        return None
    report = base / "build/reports/sonar-jacoco.xml"
    data = ET.parse(report)
    counter = data.find("./counter[@type='LINE']")
    if counter is None or int(counter.attrib["covered"]) == 0:
        raise ValueError(f"No measured Java lines for {folder}")
    verify_sources(folder, data)
    print(folder, "covered lines", counter.attrib["covered"])
    return report.resolve()


def python_tests():
    files = subprocess.check_output(["git", "ls-files", "*.py"], text=True).splitlines()
    tests = []
    for path in files:
        if not Path(path).name.startswith("test_"):
            continue
        if not path.startswith(("tools/", ".github/sonar/", "extensions/parcool/resourcepack/")):
            raise ValueError(f"Unmapped Python test {path}")
        tests.append(path)
    if not tests:
        raise ValueError("No tracked Python tests")
    return ",".join(sorted(tests))


def configure():
    tests = python_tests()
    settings = {
        "sonar.projectKey": "Hiveko75_emf-compat",
        "sonar.organization": "hiveko75",
        "sonar.sourceEncoding": "UTF-8",
        "sonar.sources": ".github,tools,extensions/parcool/resourcepack",
        # A tracked QA script lives in an ignored docs directory. The scanner
        # runs on a fresh checkout with explicit roots outside build outputs.
        "sonar.scm.exclusions.disabled": "true",
        "sonar.exclusions": tests,
        "sonar.tests": tests,
        "sonar.python.coverage.reportPaths": "coverage.xml",
        "sonar.python.version": "3.13",
    }
    modules = []
    for folder, roots in sorted(source_roots().items()):
        module = folder.replace("/", "_").replace(".", "_")
        modules.append(module)
        prefix = module + ".sonar."
        binaries, tests, libraries, test_libraries, source = bytecode(folder)
        settings.setdefault("sonar.java.binaries", binaries[0])
        settings[prefix + "projectBaseDir"] = folder
        test_roots = roots & {"src/test/java", "src/test/neoforge/java", "src/test/modern/java"}
        sources = roots - test_roots
        if (Path(folder) / "stonecutter.gradle.kts").is_file():
            sources.add("stonecutter.gradle.kts")
        settings[prefix + "sources"] = ",".join(sorted(sources))
        settings[prefix + "java.binaries"] = ",".join(binaries)
        settings[prefix + "java.source"] = str(source)
        settings[prefix + "java.libraries"] = ",".join(libraries)
        report = coverage(folder)
        if report:
            settings[prefix + "coverage.jacoco.xmlReportPaths"] = str(report)
        if test_roots:
            if not tests or not test_libraries:
                raise ValueError(f"Missing test bytecode or dependencies for {folder}")
            settings[prefix + "tests"] = ",".join(sorted(test_roots))
            if folder == "extensions/touch_n_motion":
                settings[prefix + "tests"] += ",docs/contact_cleanup_qa.py"
            settings[prefix + "java.test.binaries"] = ",".join(tests)
            settings[prefix + "java.test.libraries"] = ",".join(test_libraries)
    settings["sonar.modules"] = ",".join(modules)
    Path("sonar-project.properties").write_text(
        "".join(f"{key}={value}\n" for key, value in settings.items()), encoding="utf-8")


if __name__ == "__main__":
    configure()
