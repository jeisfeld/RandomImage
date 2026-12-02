#!/usr/bin/env python3
"""Build a Google Play native debug-symbol ZIP for an existing RandomImage AAB."""

import argparse
import os
from pathlib import Path, PurePosixPath
import re
import subprocess
import tempfile
from zipfile import ZIP_DEFLATED, BadZipFile, ZipFile

GIF_VERSION = "1.2.32"
GIF_COMMIT = "4684ce7067e7b741fef43574dc165d730a6cb4f2"
GIF_REPOSITORY = "https://github.com/koral--/android-gif-drawable.git"
LIBRARY = "libpl_droidsonroids_gif.so"
NDK_VERSION = "29.0.14206865"
CMAKE_VERSION = "4.1.2"
ABIS = {"arm64-v8a", "armeabi-v7a", "x86", "x86_64"}


def run(*command):
    result = subprocess.run(command, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
    if result.returncode:
        raise RuntimeError(f"{command[0]} exited with code {result.returncode}\n{result.stdout}")
    return result.stdout.strip()


def bundle_libraries(bundle):
    libraries = {}
    for entry in bundle.infolist():
        if not entry.filename.endswith(".so"):
            continue
        path = PurePosixPath(entry.filename)
        if path.parts[:2] != ("base", "lib") or len(path.parts) != 4 or path.name != LIBRARY:
            raise RuntimeError(f"Unsupported native library in bundle: {entry.filename}")
        abi = path.parts[2]
        if abi not in ABIS or abi in libraries:
            raise RuntimeError(f"Unsupported or duplicate ABI: {abi}")
        libraries[abi] = bundle.read(entry)
    if not libraries:
        raise RuntimeError("The bundle does not contain the supported GIF library")
    return libraries


def build_symbol_file(abi, shipped, source, build, ndk, cmake, tools):
    build.mkdir()
    run(
        cmake / "bin/cmake", "-S", source, "-B", build, "-G", "Ninja",
        f"-DCMAKE_MAKE_PROGRAM={cmake / 'bin/ninja'}",
        f"-DCMAKE_TOOLCHAIN_FILE={ndk / 'build/cmake/android.toolchain.cmake'}",
        f"-DANDROID_ABI={abi}", "-DANDROID_PLATFORM=android-21", "-DANDROID_STL=none",
        "-DCMAKE_BUILD_TYPE=RelWithDebInfo", "-DCMAKE_POLICY_VERSION_MINIMUM=3.5",
        "-DCMAKE_C_FLAGS=-std=c11 -Weverything -Wall -DNDEBUG -Os -g0 -fvisibility=hidden",
    )
    run(cmake / "bin/cmake", "--build", build)

    published = build / "published.so"
    published.write_bytes(shipped)
    comment = build / "published.comment"
    build_id = build / "published.build-id"
    objcopy = tools / "llvm-objcopy"
    run(objcopy, "--dump-section", f".comment={comment}", "--dump-section",
        f".note.gnu.build-id={build_id}", published, build / "published-copy.so")

    # The upstream build ran on a different host. Restore its ELF metadata in
    # the reconstructed symbol file, then require an exact stripped match.
    symbols = build / "symbols.so"
    run(objcopy, "--update-section", f".comment={comment}", "--update-section",
        f".note.gnu.build-id={build_id}", build / LIBRARY, symbols)
    stripped = build / "stripped.so"
    run(tools / "llvm-strip", "--strip-unneeded", "-o", stripped, symbols)
    if stripped.read_bytes() != shipped:
        raise RuntimeError(f"{abi}: rebuilt library does not match the shipped binary")
    sections = run(tools / "llvm-readelf", "--sections", "--wide", symbols)
    if not all(name in sections for name in (".symtab", ".debug_info")):
        raise RuntimeError(f"{abi}: reconstructed library is missing debug symbols")
    print(f"{abi}: exact stripped match with DWARF and symbol table", flush=True)
    return symbols


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("bundle", type=Path, help="exact .aab uploaded to Google Play")
    parser.add_argument("output", type=Path, help="destination .zip file")
    parser.add_argument("--ndk", type=Path, required=True, help=f"Android NDK {NDK_VERSION} directory")
    parser.add_argument("--cmake", type=Path, required=True, help=f"Android SDK CMake {CMAKE_VERSION} directory")
    args = parser.parse_args()
    ndk = args.ndk.resolve()
    cmake = args.cmake.resolve()
    output = args.output.resolve()

    try:
        if output.suffix != ".zip" or output == args.bundle.resolve():
            raise RuntimeError("Choose a separate .zip output file")
        with ZipFile(args.bundle) as bundle:
            libraries = bundle_libraries(bundle)
        properties = (ndk / "source.properties").read_text()
        if not re.search(rf"(?m)^Pkg\.Revision\s*=\s*{re.escape(NDK_VERSION)}\s*$", properties):
            raise RuntimeError(f"Android NDK {NDK_VERSION} is required")
        if run(cmake / "bin/cmake", "--version").splitlines()[0] != f"cmake version {CMAKE_VERSION}":
            raise RuntimeError(f"CMake {CMAKE_VERSION} is required")
        candidates = sorted((ndk / "toolchains/llvm/prebuilt").glob("*/bin/llvm-objcopy"))
        if len(candidates) != 1:
            raise RuntimeError("Expected one host toolchain in the Android NDK")
        tools = candidates[0].parent

        with tempfile.TemporaryDirectory() as work, tempfile.TemporaryDirectory(dir=output.parent) as stage:
            build_root = Path(work)
            checkout = build_root / "upstream"
            run("git", "clone", "--quiet", "--depth", "1", "--branch", f"v{GIF_VERSION}", GIF_REPOSITORY, checkout)
            if run("git", "-C", checkout, "rev-parse", "HEAD") != GIF_COMMIT:
                raise RuntimeError("The upstream GIF tag does not match the pinned commit")
            source = checkout / "android-gif-drawable/src/main/c"
            staged_zip = Path(stage) / "symbols.zip"
            with ZipFile(staged_zip, "w", compression=ZIP_DEFLATED) as archive:
                for abi, shipped in sorted(libraries.items()):
                    symbols = build_symbol_file(abi, shipped, source, build_root / abi, ndk, cmake, tools)
                    archive.write(symbols, f"{abi}/{LIBRARY}")
            os.replace(staged_zip, output)
    except (BadZipFile, OSError, RuntimeError, ValueError) as error:
        parser.exit(1, f"{error}\n")
    print(output)


if __name__ == "__main__":
    main()
