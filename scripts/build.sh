#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
python_bin=python3
if ! "$python_bin" -c 'import tomllib' 2>/dev/null; then
    python_bin=python
    "$python_bin" -c 'import tomllib' || { echo "Python 3.11+ required" >&2; exit 1; }
fi
mc=1.21.1
args=()
for option in "$@"; do
    case "$option" in
        -PminecraftTarget=*) mc="${option#*=}" ;;
        *) args+=("$option") ;;
    esac
done
"$python_bin" scripts/release_targets.py "$mc"
"$python_bin" scripts/release.py --minecraft "$mc"
./gradlew "-PminecraftTarget=$mc" check build --console=plain "${args[@]}"
"$python_bin" scripts/release.py --minecraft "$mc" --stage
