#!/usr/bin/env python3
"""Genera CHANGELOG.md a partir de docs/versiones/*.md (novedades de cada versión)."""
import re
from pathlib import Path

raiz = Path(__file__).resolve().parent.parent
versiones = sorted(
    (p for p in (raiz / "docs" / "versiones").glob("*.md")),
    key=lambda p: tuple(int(x) for x in p.stem.split(".")),
    reverse=True,
)
salida = [
    "# Historial de cambios",
    "",
    "Generado desde [docs/versiones](docs/versiones) con `python3 tools/generar_changelog.py`.",
    "Cada versión está en [Releases](../../releases) con su APK firmado.",
    "",
]
for archivo in versiones:
    texto = archivo.read_text(encoding="utf-8")
    titulo = re.search(r"<!-- titulo: (.*) -->", texto)
    novedades = re.search(r"## ✨ Novedades\n(.*?)(?=\n## |\Z)", texto, re.S)
    cuerpo = novedades.group(1).strip() if novedades else ""
    nombre = titulo.group(1).strip() if titulo else archivo.stem
    salida += [f"## {archivo.stem} · {nombre.replace(f'Amaranto {archivo.stem} · ', '')}", "", cuerpo, ""]
(raiz / "CHANGELOG.md").write_text("\n".join(salida), encoding="utf-8")
