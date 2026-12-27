"""Verify the files players will receive, including remapped loader JARs."""
import argparse
import json
from pathlib import Path
from zipfile import ZipFile


def verify(jar):
    resources = Path("common/src/main/resources")
    assets = resources / "assets/puppyclicker"
    expected = {
        path.relative_to(resources).as_posix(): path
        for path in (assets / "lang").glob("*.json")
    }
    expected["META-INF/ASSET_LICENSES.md"] = Path("ASSET_LICENSES.md")
    for name in ("models/item/clicker.json", "textures/item/clicker.png"):
        path = assets / name
        expected[path.relative_to(resources).as_posix()] = path

    with ZipFile(jar) as archive:
        names = archive.namelist()
        for name, source in expected.items():
            if names.count(name) != 1 or archive.read(name) != source.read_bytes():
                raise SystemExit(f"{jar}: missing, duplicated or changed {name}")
    print(f"Verified {jar}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("task", nargs="?", help="Gradle build task, defaults to all targets")
    task = parser.parse_args().task
    version = next(line.split("=", 1)[1] for line in Path("gradle.properties").read_text().splitlines()
                   if line.startswith("mod_version="))
    targets = json.loads(Path(".github/release-targets.json").read_text())
    matches = [t for t in targets if not task or task == f":platforms:{t['loader']}:mc{t['minecraft']}:build"]
    if not matches or (task and len(matches) != 1):
        raise SystemExit(f"Check release manifest for {task}")
    for target in matches:
        verify(Path(target["artifact"].replace("{version}", version)))


if __name__ == "__main__":
    main()
