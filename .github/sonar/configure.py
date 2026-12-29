"""Map tracked sources to distinct scanner modules for each loader and version."""
import json
import subprocess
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


def bytecode(folder):
    base = Path(folder)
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


def configure():
    settings = {
        "sonar.projectKey": "Hiveko75_emf-compat",
        "sonar.organization": "hiveko75",
        "sonar.sourceEncoding": "UTF-8",
        "sonar.sources": ".github,tools,extensions/parcool/resourcepack",
        # A tracked QA script lives in an ignored docs directory. The scanner
        # runs on a fresh checkout with explicit roots outside build outputs.
        "sonar.scm.exclusions.disabled": "true",
        "sonar.exclusions": "tools/publish/test_publish.py",
        "sonar.tests": "tools/publish/test_publish.py",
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
        sources = roots - {"src/test/java"}
        if (Path(folder) / "stonecutter.gradle.kts").is_file():
            sources.add("stonecutter.gradle.kts")
        settings[prefix + "sources"] = ",".join(sorted(sources))
        settings[prefix + "java.binaries"] = ",".join(binaries)
        settings[prefix + "java.source"] = str(source)
        settings[prefix + "java.libraries"] = ",".join(libraries)
        if "src/test/java" in roots:
            if not tests or not test_libraries:
                raise ValueError(f"Missing test bytecode or dependencies for {folder}")
            settings[prefix + "tests"] = "src/test/java"
            if folder == "extensions/touch_n_motion":
                settings[prefix + "tests"] += ",docs/contact_cleanup_qa.py"
            settings[prefix + "java.test.binaries"] = ",".join(tests)
            settings[prefix + "java.test.libraries"] = ",".join(test_libraries)
    settings["sonar.modules"] = ",".join(modules)
    Path("sonar-project.properties").write_text(
        "".join(f"{key}={value}\n" for key, value in settings.items()), encoding="utf-8")


if __name__ == "__main__":
    configure()
