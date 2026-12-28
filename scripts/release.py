"""Validate release metadata and stage only verified production artifacts."""

import argparse
import datetime
import hashlib
import io
import json
import os
import re
import shutil
import tomllib
import zipfile
from pathlib import Path

from release_targets import resolve

ROOT = Path(__file__).resolve().parents[1]
MC = "1.21.1"
REMNANT_SHA512 = {
    "1.20.1": {
        "fabric": "a48871904b959e86d3b9427d6021a579bb82f6fa10848deae4581ef4fdcc1943a019736aee5ae3395fc9af3cfb74fc68e8f5e3a0437b3aa58d719e86a7720b41",
        "forge": "e9e10448feeb4060ee1c6e59478f382775a4f0acc10dad5d1c12f10fe71cc3980eb37dd2a9a7e39a956c15500fcbb7e378b1d34eae3b969f889ee9d973658a1c",
    },
    "26.3": {
        "fabric": "8c5401c83f18b7e8f41c85c151e41161cbfcf242ab46c8a836064fcff4803f53c2011a7e7ebfe4af70ee566c6eb912ba3c89c5484b52d1c21bf7129302ad0503",
        "neoforge": "fe75d990178f3715c585079479d2cb7381d8342d8f35c848735a565e1e24c2b20a36a8eef594238e378e03a9d73662241ba03c664df0d96e559894a4a3c5eaab",
    },
    "1.21.1": {
        "fabric": "aade3ba83f79721890c9c6891550e547c2c423b77c5c00443805261a79e584400e864072d83634b5118957fe583179a42f0a55786ca641bf8e6e16af134b113d",
        "neoforge": "165ac5c165d762df3daa8e9ec0da8f51558face42aaefcaa6d48b1785b2483906e26d01c4d3c8bf8a4018cdec99a8daee706f7c88449e439bcb8aee890e9b12a",
    },
}


def release_metadata():
    properties = dict(re.findall(r"^([a-z_]+)=(.+)$", (ROOT / "gradle.properties").read_text(), re.MULTILINE))
    version = properties["mod_version"].strip()
    if not re.fullmatch(r"(?:0|[1-9]\d*)\.(?:0|[1-9]\d*)\.(?:0|[1-9]\d*)", version):
        raise ValueError("Release version must be a plain major.minor.patch value")
    tag = f"v{version}+{MC}"
    if MC == "1.21.1" and os.environ.get("GITHUB_REF_NAME") == f"v{version}":
        tag = f"v{version}"
    if os.environ.get("GITHUB_REF_TYPE") == "tag" and os.environ.get("GITHUB_REF_NAME") != tag:
        raise ValueError(f"Release tag must match {tag}")
    text = (ROOT / "CHANGELOG.md").read_text(encoding="utf-8")
    headings = list(re.finditer(r"^## (.+)$", text, re.MULTILINE))
    if not headings or headings[0][1] != "[Unreleased]":
        raise ValueError("CHANGELOG.md must begin its release sections with [Unreleased]")
    expected = re.compile(r"\[" + re.escape(version) + r"\] - (\d{4}-\d{2}-\d{2})")
    if len(headings) < 2 or not (current := expected.fullmatch(headings[1][1])):
        raise ValueError(f"The first dated changelog section must be [{version}] - YYYY-MM-DD")
    if sum(expected.fullmatch(heading[1]) is not None for heading in headings) != 1:
        raise ValueError(f"Duplicate [{version}] changelog section")
    date = datetime.date.fromisoformat(current[1])
    if date > datetime.date.today():
        raise ValueError("Release date is in the future")

    end = headings[2].start() if len(headings) > 2 else len(text)
    notes = text[headings[1].end() : end].strip()
    # The oldest section may be followed by the changelog's comparison links.
    notes = re.split(r"^\[(?:Unreleased|\d+\.\d+\.\d+)\]:", notes, maxsplit=1, flags=re.MULTILINE)[0].strip()
    categories = re.split(r"^### (.+)$", notes, flags=re.MULTILINE)
    allowed = {"Added", "Changed", "Deprecated", "Removed", "Fixed", "Security"}
    seen = set()
    for name, changes in zip(categories[1::2], categories[2::2]):
        if name not in allowed or name in seen:
            raise ValueError(f"Invalid or duplicate changelog category: {name}")
        if not re.search(r"^[-*] \S", changes, re.MULTILINE):
            raise ValueError(f"Changelog category {name} has no entries")
        seen.add(name)
    if not seen:
        raise ValueError("Release notes must contain Keep a Changelog categories")
    # Publishing hosts render this file outside CHANGELOG.md.
    return version, tag, f"## {version} - {date.isoformat()}\n\n{notes}\n"


def verify_jar(path, loader, version):
    remnant, attributes = ("3.0.1", "3.1.1") if MC == "1.21.1" else ("3.1.0", "3.2.0")
    toml = "META-INF/mods.toml" if loader == "forge" else "META-INF/neoforge.mods.toml"
    with zipfile.ZipFile(path) as jar:
        names = jar.namelist()
        if jar.testzip():
            raise ValueError(f"Invalid archive: {path}")
        if any("RelicProbe" in n or n.startswith("net/bms/remnant/") for n in names):
            raise ValueError(f"Test code or shaded Remnant in {path}")
        adapter = "com/bibireden/playerex/compat/iron/NeoForgeIronSpells.class"
        assert (adapter in names) == (loader == "neoforge" and MC == "1.21.1"), (
            "Iron adapter must be NeoForge-only"
        )
        assert not any(n.startswith("io/redspace/ironsspellbooks/") for n in names), (
            "Iron classes must not be shaded"
        )
        nested = []
        for name in names:
            if name.endswith(".jar"):
                with zipfile.ZipFile(io.BytesIO(jar.read(name))) as dependency:
                    assert not any(
                        n.startswith("io/redspace/ironsspellbooks/") for n in dependency.namelist()
                    ), "Iron must not be bundled"
                    if "net/bms/remnant/api/PlayerLedger.class" in dependency.namelist():
                        nested.append(name)
        if len(nested) != 1:
            raise ValueError(f"Expected one nested Remnant in {path}")
        raw = jar.read(nested[0])
        if hashlib.sha512(raw).hexdigest() != REMNANT_SHA512[MC][loader]:
            raise ValueError(f"Nested Remnant differs from the verified public {loader} release")
        with zipfile.ZipFile(io.BytesIO(raw)) as dep:
            if loader == "fabric":
                metadata = json.loads(jar.read("fabric.mod.json"))
                assert metadata["id"] == "playerex" and metadata["version"] == version
                assert "irons_spellbooks" not in metadata.get("depends", {})
                assert "irons_spellbooks" not in metadata.get("suggests", {})
                assert metadata["depends"]["remnant"] == ">=" + remnant
                assert metadata["depends"]["data_attributes"] == ">=" + attributes
                assert nested[0] in [item["file"] for item in metadata["jars"]]
                assert json.loads(dep.read("fabric.mod.json"))["version"] == remnant
            else:
                metadata = tomllib.loads(jar.read(toml).decode())
                assert any(m["modId"] == "playerex" and m["version"] == version for m in metadata["mods"])
                dependencies = {d["modId"]: d for d in metadata["dependencies"]["playerex"]}
                if MC == "1.21.1":
                    assert dependencies["irons_spellbooks"]["type"] == "optional"
                    assert dependencies["irons_spellbooks"]["versionRange"] == "[1.21.1-3.16.4,)"
                for name, minimum in (("remnant", remnant), ("data_attributes", attributes)):
                    assert (
                        dependencies[name].get("mandatory") is True
                        if loader == "forge"
                        else dependencies[name]["type"] == "required"
                    )
                    assert dependencies[name]["versionRange"] == f"[{minimum},)"
                nested_metadata = json.loads(jar.read("META-INF/jarjar/metadata.json"))
                assert nested[0] in [item["path"] for item in nested_metadata["jars"]]
                assert tomllib.loads(dep.read(toml).decode())["mods"][0]["version"] == remnant
        for name in names:
            if name.endswith(".json"):
                value = json.loads(jar.read(name))
                if "/lang/" in name:
                    assert isinstance(value, dict) and all(isinstance(v, str) for v in value.values())
        assert "META-INF/licenses/Remnant-LICENSE" in names


def stage(version, notes):
    destination = ROOT / "build/release" / MC
    source = ROOT / "build" if MC == "1.21.1" else ROOT / "build" / MC
    checksums = []
    destination.mkdir(parents=True, exist_ok=True)
    artifacts = {loader: source / f"libs/PlayerEx-{version}-{loader}-{MC}.jar" for loader in resolve(MC)[1]}
    for loader, path in artifacts.items():
        verify_jar(path, loader, version)
    for loader, path in artifacts.items():
        target = destination / path.name
        shutil.copy2(path, target)
        checksums.append(hashlib.sha256(target.read_bytes()).hexdigest() + "  " + target.name + "\n")
        print(f"Verified {loader}: {target.name}")
    (destination / "CHANGELOG.md").write_bytes(notes.encode())
    checksums.append(hashlib.sha256(notes.encode()).hexdigest() + "  CHANGELOG.md\n")
    (destination / "SHA256SUMS.txt").write_bytes("".join(checksums).encode())


if __name__ == "__main__":
    if not __debug__:
        raise SystemExit("Release validation requires Python assertions. Run without -O.")
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--stage", action="store_true")
    parser.add_argument("--minecraft", default=MC)
    args = parser.parse_args()
    MC = args.minecraft
    resolve(MC)
    version, tag, notes = release_metadata()
    if args.stage:
        stage(version, notes)
    else:
        print(f"version={version}\ntag={tag}")
        if os.environ.get("GITHUB_OUTPUT"):
            with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
                output.write(f"version={version}\ntag={tag}\n")
