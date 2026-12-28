"""Resolve the loader pair and game Java version before building or publishing."""

import json
import os
import sys

# Minecraft version -> (game Java, second loader alongside Fabric)
TARGETS = {"1.20.1": (17, "forge"), "1.21.1": (21, "neoforge"), "26.3": (25, "neoforge")}


def resolve(minecraft, loader="all"):
    if minecraft not in TARGETS:
        raise SystemExit(f"Unsupported Minecraft target: {minecraft}")
    java, second = TARGETS[minecraft]
    if loader == "all":
        return java, ("fabric", second)
    if loader not in ("fabric", second):
        raise SystemExit(f"Minecraft {minecraft} requires fabric or {second}, got {loader}")
    return java, (loader,)


if __name__ == "__main__":
    java, loaders = resolve(*sys.argv[1:])
    result = f"java={java}\nloaders={json.dumps(loaders)}"
    if "GITHUB_OUTPUT" in os.environ:
        with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
            print(result, file=output)
    else:
        print(result)
