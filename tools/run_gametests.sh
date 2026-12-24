#!/usr/bin/env bash
# Roda os GameTests em partes, ao mesmo tempo, cada uma na própria pasta (run/partes/N).
#
#   tools/run_gametests.sh              a suíte inteira, em 3 partes
#   tools/run_gametests.sh Mount,Taming só essas classes, uma parte por classe (até 3 de cada vez)
#
# Só dá certo se toda parte rodar testes de fato (o build.gradle confere) e nenhum obrigatório falhar.
set -u
cd "$(dirname "$0")/.."
TESTS=src/main/java/dev/madebyfelipe/iceagesurvival/gametest
PARTS=${PARTS:-3}
mapfile -t parts < <(python3 - "$TESTS" "$PARTS" "${1:-}" <<'PY'
import re, sys
from pathlib import Path
folder, count, wanted = Path(sys.argv[1]), int(sys.argv[2]), [w for w in sys.argv[3].split(',') if w]
size = {p.stem.removesuffix('Tests'): len(re.findall(r'@GameTest\(', p.read_text())) for p in folder.glob('*Tests.java')}
if wanted:
    size = {k: v for k, v in size.items() if k in wanted}
bins = [[0, []] for _ in range(min(count, len(size)))]
for name in sorted(size, key=size.get, reverse=True):
    smallest = min(bins, key=lambda b: b[0])
    smallest[0] += size[name]
    smallest[1].append(name)
print('\n'.join(','.join(b[1]) for b in bins))
PY
)
./gradlew classes -q >/dev/null 2>&1 || { ./gradlew classes; exit 1; }
mkdir -p build/gametests
pids=()
for i in "${!parts[@]}"; do
  # Mundo novo a cada rodada: regra do jogo e bicho deixados por uma rodada não passam para a outra.
  rm -rf "run/partes/$i/world"
  ./gradlew runGameTestServer -Ppasta="run/partes/$i" -Ptests="${parts[$i]}" >"build/gametests/$i.log" 2>&1 &
  pids+=($!)
done
status=0
for i in "${!pids[@]}"; do
  wait "${pids[$i]}" || status=1
  grep -q 'GAME TESTS COMPLETE' "build/gametests/$i.log" || { echo "parte $i: NÃO TERMINOU (${parts[$i]}); veja build/gametests/$i.log"; status=1; }
  grep -hE 'required tests passed|required tests failed|GAME TESTS COMPLETE|Nenhum GameTest rodou' "build/gametests/$i.log" | sed "s/^\[[^]]*\] *\[[^]]*\] *\[[^]]*\]: *//; s/^/parte $i: /"
  grep -hE ' failed! ' "build/gametests/$i.log" | sed 's/^.*\]: //' | cut -c1-400 | sort -u
done
exit $status
