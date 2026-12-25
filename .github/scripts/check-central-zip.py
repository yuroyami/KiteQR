#!/usr/bin/env python3
"""Check a Maven Central zip against the platforms in the module.yaml of each published module.

The zip must hold one artifact for each module and one for each of its platforms, all at one version.
Each artifact needs its library, sources, POM and Gradle module file, and each platform artifact a javadoc
file too. Every file needs its .asc, .md5 and .sha1 file.

Usage: python3 .github/scripts/check-central-zip.py <zip> <version> <module>...
"""
from pathlib import Path
import re
import sys
import zipfile

ROOT = Path(__file__).resolve().parents[2]
GROUP = "io/github/yuroyami"
SIDE_FILES = (".asc", ".md5", ".sha1")
EXTRA_CHECKSUMS = (".sha256", ".sha512")
WEB_NAMES = {"wasmJs": "wasm-js", "wasmWasi": "wasm-wasi"}
LIBRARIES = {"jvm": ".jar", "android": ".aar"}


def platforms(module):
    """The list below `platforms:` in the module file."""
    text = (ROOT / module / "module.yaml").read_text()
    block = re.search(r"^  platforms:\n((?:    - \w+\n)+)", text, re.M)
    if not block:
        sys.exit(f"{module}/module.yaml has no list of platforms")
    return re.findall(r"- (\w+)", block.group(1))


def main():
    if len(sys.argv) < 4:
        sys.exit(__doc__.strip().splitlines()[-1])
    zip_path, version, modules = sys.argv[1], sys.argv[2], sys.argv[3:]
    artifacts = {}
    for module in modules:
        artifacts[module] = ".jar"
        for platform in platforms(module):
            name = WEB_NAMES.get(platform, platform.lower())
            artifacts[f"{module}-{name}"] = LIBRARIES.get(platform, ".klib")

    with zipfile.ZipFile(zip_path) as bundle:
        names = {n for n in bundle.namelist() if not n.endswith("/")}
    files = {n for n in names if not n.endswith(SIDE_FILES + EXTRA_CHECKSUMS)}

    errors = []
    expected_folders = set()
    for artifact, library in artifacts.items():
        folder = f"{GROUP}/{artifact}/{version}"
        expected_folders.add(folder)
        suffixes = [library, "-sources.jar", ".pom", ".module"]
        if artifact not in modules:
            suffixes.append("-javadoc.jar")
        for suffix in suffixes:
            path = f"{folder}/{artifact}-{version}{suffix}"
            if path not in files:
                errors.append(f"missing: {path}")
    errors += [f"not expected: {n}" for n in sorted(files) if n.rsplit("/", 1)[0] not in expected_folders]
    errors += [f"no {s} file for {n}" for n in sorted(files) for s in SIDE_FILES if n + s not in names]

    if errors:
        print(f"{zip_path} has {len(errors)} problems:", file=sys.stderr)
        for error in errors:
            print(f"  {error}", file=sys.stderr)
        sys.exit(1)
    print(f"{zip_path}: {len(artifacts)} artifacts at {version}, {len(files)} files, each signed and with checksums")


if __name__ == "__main__":
    main()
