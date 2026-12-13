#!/usr/bin/env bash
# Regenera docs/demo/Informe-de-demostracion.docx con el motor de Amaranto (necesita kotlinc).
set -euo pipefail
cd "$(dirname "$0")/.."
salida="${TMPDIR:-/tmp}/amaranto-demo"
rm -rf "$salida"
kotlinc -nowarn -d "$salida" \
  $(find core/model core/engine core/layout core/docx -name '*.kt' -path '*src/main/*') \
  core/engine/src/test/kotlin/com/amaranto/core/engine/Fixtures.kt tools/GenerarDemo.kt
java -Dfile.encoding=UTF-8 -cp "$salida:$(dirname "$(command -v kotlinc)")/../lib/kotlin-stdlib.jar" \
  com.amaranto.core.engine.GenerarDemoKt docs/demo/Informe-de-demostracion.docx
