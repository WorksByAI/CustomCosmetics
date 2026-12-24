# SPDX-License-Identifier: AGPL-3.0-or-later
"""Build one installable Fabric JAR per edition, with Minecraft-specific nested libraries."""
import argparse
import io
import json
import os
from pathlib import Path
import subprocess
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED, ZIP_STORED

ROOT = Path(__file__).resolve().parents[1]
LIBS = ROOT / "build/libs"
OUTPUT = ROOT / "build/universal"
TARGETS = {"26.2-26.3": ">=26.2 <26.4", "26.4": ">=26.4 <=26.4.1"}
META = "fabric.mod.json"


def write(archive, files):
    with ZipFile(archive, "w") as jar:
        for path, data in sorted(files.items()):
            compression = ZIP_STORED if path.endswith(".jar") else ZIP_DEFLATED
            jar.writestr(ZipInfo(path), data, compression)


def read(path):
    with ZipFile(path) as jar:
        entries = {item.filename: jar.read(item) for item in jar.infolist() if not item.is_dir()}
    return json.loads(entries.pop(META)), entries


def bundle(version, edition):
    name = f"CustomSkyBlock-{version}-{edition}"
    base, old = read(LIBS / f"{name}.jar")
    modern, new = read(LIBS / f"{name}-mc26.4.jar")
    addon = edition == "gameplay-addon"
    expected = "csb_nearby_mining" if addon else "customcosmetics"
    for info in (base, modern):
        if info["version"] != version or info["id"] != expected:
            raise ValueError(f"Wrong input for {name}")
        if not addon and info["custom"]["customcosmetics:edition"] != edition:
            raise ValueError("Mismatched client edition")
    if base["entrypoints"] != modern["entrypoints"]:
        raise ValueError("Entrypoints must be shared")

    # Keep the installed mod identity, entrypoints and updater on the outer archive.
    # Only Fabric's selected runtime should register mixins for this game version.
    outer = {}
    for path in old.keys() & new.keys():
        if path.endswith(".mixins.json"):
            continue
        if old[path] == new[path] or path == "META-INF/MANIFEST.MF":
            outer[path] = old.pop(path)
            del new[path]
    if not addon and "com/customcosmetics/client/ClientEdition.class" not in outer:
        raise ValueError("All runtimes must share the same update asset selector")
    host = "com/customcosmetics/features/gameplay/CheatingAddon.class"
    if (host in outer) != (edition == "cheating"):
        raise ValueError("The mining plugin must find the Cheating API on the host container")
    dependencies = base["depends"]
    dependencies["minecraft"] = ">=26.2 <=26.4.1"
    if addon:
        dependencies["customcosmetics"] = ">=3.5.6"
    libraries = []
    runtime = expected + "_runtime"
    for (label, rule), info, files in zip(TARGETS.items(), (base, modern), (old, new)):
        # Dungeon libraries already carry their own Minecraft constraints.
        for entry in info.get("jars", []):
            path = entry["file"]
            if path in outer or not path.startswith("META-INF/dungeon/"):
                raise ValueError(path)
            outer[path] = files.pop(path)
            libraries.append(entry)
        hooks = info["mixins"]
        for hook in hooks:
            config = json.loads(files[hook])
            for key in ("mixins", "client"):
                for cls in config.get(key, []):
                    path = (config["package"] + "." + cls).replace(".", "/") + ".class"
                    if path not in files and path not in outer:
                        raise ValueError(f"Missing {path} for {label}")
        files[META] = json.dumps(dict(
            schemaVersion=1, id=runtime, version=version + "+" + label,
            name=base["name"] + " Runtime", environment="client", license=base["license"],
            depends={"minecraft": rule}, mixins=hooks,
            custom={"modmenu": {"parent": expected, "badges": ["library"]}}
        )).encode()
        path = f"META-INF/jars/{runtime}-{label}.jar"
        buffer = io.BytesIO()
        write(buffer, files)
        outer[path] = buffer.getvalue()
        libraries.append({"file": path})
    del base["mixins"]
    base["jars"] = libraries
    outer[META] = json.dumps(base, indent=2).encode()
    OUTPUT.mkdir(parents=True, exist_ok=True)
    dest = OUTPUT / (name + ".jar")
    write(dest, outer)
    print(dest)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("edition", choices=("legit", "cheating", "both"), default="both", nargs="?")
    parser.add_argument("--offline", action="store_true")
    args = parser.parse_args()
    wrapper = ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew")
    version = next(line.split("=")[1].strip() for line in (ROOT / "gradle.properties").read_text().splitlines()
                   if line.startswith("mod_version="))
    for edition in ("legit", "cheating"):
        if args.edition not in ("both", edition):
            continue
        tasks = [":jar"]
        if edition == "cheating":
            tasks.append(":miningAddonJar")
        for modern in ("false", "true"):
            subprocess.run([str(wrapper), "-Pclient_edition=" + edition, "-Pmc264=" + modern,
                            *tasks, *(["--offline"] if args.offline else [])], cwd=ROOT, check=True)
        bundle(version, edition)
        if edition == "cheating":
            bundle(version, "gameplay-addon")


if __name__ == "__main__":
    main()
