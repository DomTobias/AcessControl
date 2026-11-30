#!/usr/bin/env bash
# Uso: tools/pjsip/build-pjsip.sh  (requer Docker). Gera third_party/pjsip/{jniLibs,java}.
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
OUT="$HERE/../../third_party/pjsip"
mkdir -p "$OUT"
docker build -t accesscontrol-pjsip "$HERE"
docker run --rm -v "$(cd "$OUT" && pwd -W 2>/dev/null || pwd)":/out accesscontrol-pjsip
