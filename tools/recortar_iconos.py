#!/usr/bin/env python3
"""Recorta de la hoja tools/iconos/hoja-de-iconos.jpg los siete iconos de Amaranto, uno por acento.

Cada uno queda como dibujo maestro en tools/iconos/<acento>.png (512 px, con transparencia fuera del
cuadrado redondeado). Después `python3 tools/generar_iconos.py` los convierte en los iconos del lanzador.
Uso: python3 tools/recortar_iconos.py
"""
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter
from scipy import ndimage as ndi

RAIZ = Path(__file__).resolve().parent.parent
HOJA = RAIZ / "tools/iconos/hoja-de-iconos.jpg"
# De izquierda a derecha y de arriba abajo, como aparecen en la hoja.
ORDEN = ["red", "orange", "green", "sky", "violet", "purple", "pink"]
LADO = 512
FONDO = np.array([32, 37, 44])  # el gris oscuro de la hoja


def main():
    hoja = Image.open(HOJA).convert("RGB")
    datos = np.asarray(hoja).astype(np.int16)
    fuera = np.abs(datos - FONDO).sum(-1) > 70
    etiquetas, cuantas = ndi.label(fuera)
    tamanos = ndi.sum(fuera, etiquetas, range(1, cuantas + 1))
    cajas = ndi.find_objects(etiquetas)
    # Los iconos son las siete manchas grandes; el resto son las letras de los pies de foto.
    iconos = [(i + 1, cajas[i]) for i, t in enumerate(tamanos) if t > 20000]
    if len(iconos) != len(ORDEN):
        raise SystemExit(f"Se esperaban {len(ORDEN)} iconos y hay {len(iconos)}")
    # Fila de arriba primero (la mitad de la hoja separa las dos filas), luego de izquierda a derecha.
    iconos.sort(key=lambda it: (it[1][0].start > hoja.height / 2, it[1][1].start))
    for nombre, (marca, caja) in zip(ORDEN, iconos):
        mascara = ndi.binary_fill_holes(etiquetas == marca)
        mascara = ndi.binary_erosion(mascara, iterations=2)
        alfa = Image.fromarray((mascara * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(0.9))
        recorte = hoja.convert("RGBA")
        recorte.putalpha(alfa)
        arriba, abajo, izq, der = caja[0].start, caja[0].stop, caja[1].start, caja[1].stop
        lado = max(abajo - arriba, der - izq)
        cx, cy = (izq + der) // 2, (arriba + abajo) // 2
        cuadro = recorte.crop((cx - lado // 2, cy - lado // 2, cx - lado // 2 + lado, cy - lado // 2 + lado))
        cuadro.resize((LADO, LADO), Image.LANCZOS).save(RAIZ / f"tools/iconos/{nombre}.png", optimize=True)
        print(nombre, "ok", lado, "px")


main()
