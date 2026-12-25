#!/usr/bin/env python3
"""Run the JS, wasmJs and wasmWasi tests in Node.

`./kotlin test` cannot run the JS and wasmWasi tests, and it runs the wasmJs tests only in a browser.
This script links the tests with the toolchain, then runs them in Node: JS through runner.mjs, and wasmJs
and wasmWasi through the test entry point that the module exports.
"""
import argparse
import glob
from pathlib import Path
import re
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[3]
HERE = Path(__file__).resolve().parent
MODULES = ("kiteqr",)
PLATFORMS = ("js", "wasmJs", "wasmWasi")
ARTIFACTS = ROOT / "build/artifacts/CompiledWebArtifact"
CACHE = Path.home() / ("Library/Caches/JetBrains/Kotlin" if sys.platform == "darwin" else ".cache/JetBrains/Kotlin")


MIN_NODE = (24, 4)  # the wasmWasi tests call wasi.finalizeBindings, which came with it


def node_version(executable):
    text = subprocess.run([executable, "--version"], capture_output=True, text=True).stdout
    match = re.match(r"v(\d+)\.(\d+)", text)
    return (int(match[1]), int(match[2])) if match else (0, 0)


def node(platforms):
    """Node from PATH, else the newest one the Kotlin Toolchain downloaded."""
    found = {}
    on_path = shutil.which("node")
    if on_path:
        found[on_path] = node_version(on_path)
        if found[on_path] >= MIN_NODE:
            return on_path
    for downloaded in glob.glob(str(CACHE / "extract.cache/*node-v*/bin/node")):
        found[downloaded] = node_version(downloaded)
    if not found:
        raise RuntimeError(f"No node executable on PATH or in {CACHE}")
    newest = max(found, key=found.get)
    if found[newest] < MIN_NODE and "wasmWasi" in platforms:
        versions = ", ".join(f"{path} is {major}.{minor}" for path, (major, minor) in found.items())
        raise RuntimeError(f"The wasmWasi tests need Node {MIN_NODE[0]}.{MIN_NODE[1]} or newer: {versions}")
    return newest


def run(*args, capture=False, env=None):
    print("Running " + " ".join(str(a) for a in args[:3]) + (" ..." if len(args) > 3 else ""), flush=True)
    result = subprocess.run([str(a) for a in args], cwd=ROOT, text=True, check=not capture, env=env,
                            stdout=subprocess.PIPE if capture else None, stderr=subprocess.STDOUT if capture else None)
    return result


def kotlin(*args):
    run(ROOT / ("kotlin.bat" if sys.platform == "win32" else "kotlin"), *args)


def js_tests(module, executable):
    kotlin("task", f":{module}:linkJsTest")
    entry = ARTIFACTS / f"{module}jsTestrelease/kotlin-output/{module}_test.mjs"
    run(executable, HERE / "runner.mjs", entry)


def wasm_tests(module, platform, executable):
    task = platform[0].upper() + platform[1:]
    kotlin("task", f":{module}:link{task}TestDebug")
    entry = ARTIFACTS / f"{module}{platform}Testdebug/kotlin-output/{module}_test.mjs"
    script = f"const tests = await import({entry.as_uri()!r}); tests.startUnitTests();"
    result = run(executable, "--input-type=module", "-e", script, capture=True)
    # kotlin-test for Wasm reports in the TeamCity service message format.
    output = result.stdout
    finished = len(re.findall(r"##teamcity\[testFinished ", output))
    failed = re.findall(r"##teamcity\[testFailed name='((?:\|.|[^'|])*)' message='((?:\|.|[^'|])*)'", output)
    failures = output.count("##teamcity[testFailed ")  # also the ones that the expression above does not match
    ignored = len(re.findall(r"##teamcity\[testIgnored ", output))
    for name, message in failed:
        print(f"Failed {name}: {message}", flush=True)
    print(f"{module} {platform}: {finished - failures} passed, {failures} failed, {ignored} ignored", flush=True)
    if result.returncode != 0 or finished == 0:
        print(output[-4000:], flush=True)
    if result.returncode != 0 or failures or finished == 0:
        raise RuntimeError(f"{platform} tests of {module} failed")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--platform", choices=PLATFORMS, action="append",
                        help="run one platform; repeat it for more (default: all three)")
    args = parser.parse_args()
    platforms = args.platform or PLATFORMS
    executable = node(platforms)
    for module in MODULES:
        for platform in platforms:
            if platform == "js":
                js_tests(module, executable)
            else:
                wasm_tests(module, platform, executable)


if __name__ == "__main__":
    try:
        main()
    except (subprocess.CalledProcessError, RuntimeError, OSError) as error:
        print(str(error), file=sys.stderr)
        sys.exit(1)
