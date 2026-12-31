"""Fail the 26.4 port workflow before upload if a production jar is incomplete."""
import json
import os
from pathlib import Path
from zipfile import ZipFile

ESSENTIAL = "emf_compat_essential"
PORT = {
    "emf_compat_core": ("2.4.0+26.4", "~26.4", "emf_compat_core.mixins.json"),
    "emf_compat_not_enough_animations": ("1.2.1+26.4", "~26.4", "nea_emf_compat.client.mixins.json"),
    ESSENTIAL: ("1.0.1+26.4", "~26.4", "essential_emf_compat.client.mixins.json"),
    "touch_n_motion": ("1.0.5+26.4", ["26.4", "26.4.1"], "touch_n_motion.mixins.json"),
}


def verify_config(jar, name):
    """Check all declared sides, including optional client hooks."""
    config = json.loads(jar.read(name))
    count = 0
    for side in ("client", "mixins", "server"):
        classes = config.get(side, [])
        if not isinstance(classes, list):
            raise ValueError(f"{name}: invalid {side} list")
        for cls in classes:
            path = (config["package"] + "." + cls).replace(".", "/") + ".class"
            jar.getinfo(path)
            count += 1
    if not count:
        raise ValueError(f"{name}: no mixin classes")


def verify_jar(jar):
    """Accept Fabric string and object declarations, checking every entry."""
    meta = json.loads(jar.read("fabric.mod.json"))
    mod = meta["id"]
    version, minecraft, required = PORT[mod]
    if (meta["version"], meta["depends"]["minecraft"]) != (version, minecraft):
        raise ValueError(f"{mod}: wrong version or Minecraft target")
    entries = meta["mixins"]
    if not isinstance(entries, list):
        raise ValueError(f"{mod}: invalid mixin list")
    names = [entry if isinstance(entry, str) else entry["config"] for entry in entries]
    if required not in names:
        raise ValueError(f"{mod}: missing declaration for {required}")
    if mod == ESSENTIAL:
        # Essential registers this additional config after its loader starts.
        names.append("essential_emf_compat.essential.mixins.json")
    for name in names:
        verify_config(jar, name)
    return mod


def verify_bundle(paths, essential_only):
    """Never upload a partial bundle or duplicate module."""
    expected = {ESSENTIAL} if essential_only else set(PORT)
    for path in paths:
        with ZipFile(path) as jar:
            mod = verify_jar(jar)
        if mod not in expected:
            raise ValueError(f"{path}: unexpected or duplicate module {mod}")
        expected.remove(mod)
    if expected:
        raise ValueError(f"Missing modules: {sorted(expected)}")


if __name__ == "__main__":
    verify_bundle(Path("out").glob("*.jar"), os.environ["ESSENTIAL_TEST"] == "true")
