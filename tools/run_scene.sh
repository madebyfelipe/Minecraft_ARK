#!/usr/bin/env bash
# Roda um roteiro de cena no cliente de desenvolvimento sem monitor (Xvfb + OpenGL por software).
#   tools/run_scene.sh tools/scenes/raptor.txt     → capturas em run/cenas/
#   … -Ppasta=run/cenas/jogo2     em outra pasta, para rodar duas ao mesmo tempo
set -euo pipefail
cd "$(dirname "$0")/.."
export LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe
exec xvfb-run -a -s "-screen 0 1600x900x24" ./gradlew runClient -Pcena="$1" "${@:2}" --console=plain
