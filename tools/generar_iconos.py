#!/usr/bin/env python3
"""Genera los iconos del lanzador de Amaranto a partir del dibujo maestro (rosa, modo claro).

Para cada color de acento y cada modo (claro y oscuro) escribe:
  - la capa frontal del icono adaptable (el dibujo dentro de la zona segura);
  - la capa de fondo (el mismo dibujo ampliado y desenfocado, para que el borde se funda con él);
y una sola capa monocroma para el icono con tema de Android 13.
También deja la hoja de vistas previas docs/portada/iconos.png. Uso: python3 tools/generar_iconos.py
"""
import colorsys
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter

RAIZ = Path(__file__).resolve().parent.parent
MAESTRO = RAIZ / "tools/iconos/amaranto-rosa.png"
RES = RAIZ / "app/src/main/res/drawable-nodpi"

# Matiz (0..360) de cada acento: los mismos de AppIcon.kt.
ACENTOS = {"red": 0, "orange": 36, "green": 140, "sky": 195, "violet": 247, "purple": 285, "pink": 340}
LADO = 432          # 108 dp a xxxhdpi
DIBUJO_DP = 70      # ancho del cuadrado redondeado dentro de los 108 dp (zona segura de 72 dp)


def matiz_medio(rgba: np.ndarray) -> float:
    """Matiz medio (0..1) de los píxeles opacos y saturados del dibujo maestro."""
    rgb = rgba[..., :3] / 255.0
    mx, mn = rgb.max(-1), rgb.min(-1)
    sat = (mx - mn) / np.maximum(mx, 1e-6)
    vale = (rgba[..., 3] > 240) & (sat > 0.35)
    angulos = [colorsys.rgb_to_hsv(*p)[0] * 2 * np.pi for p in rgb[vale][::97]]
    return (np.arctan2(np.mean(np.sin(angulos)), np.mean(np.cos(angulos))) % (2 * np.pi)) / (2 * np.pi)


def teñir(img: Image.Image, matiz_origen: float, grados: float, oscuro: bool) -> Image.Image:
    """Gira el matiz hasta [grados] y, en modo oscuro, baja las luces con una curva suave."""
    alfa = img.getchannel("A")
    hsv = np.asarray(img.convert("RGB").convert("HSV")).astype(np.float32)
    giro = (grados / 360.0 - matiz_origen) * 255.0
    hsv[..., 0] = (hsv[..., 0] + giro) % 255.0
    hsv[..., 1] = np.clip(hsv[..., 1] * 0.93, 0, 255)  # un poco menos saturado: se ve más fino
    if oscuro:
        v = hsv[..., 2] / 255.0
        hsv[..., 2] = np.clip((v ** 1.7) * 0.86, 0, 1) * 255.0
        hsv[..., 1] = np.clip(hsv[..., 1] * 0.95, 0, 255)
    rgb = Image.fromarray(hsv.astype(np.uint8), "HSV").convert("RGB")
    rgb.putalpha(alfa)
    return rgb


def caja_opaca(img: Image.Image):
    """Rectángulo que ocupa el cuadrado redondeado (sin el resplandor difuso)."""
    return Image.fromarray((np.asarray(img.getchannel("A")) > 200).astype(np.uint8) * 255).getbbox()


def frente(img: Image.Image) -> Image.Image:
    izq, arr, der, aba = caja_opaca(img)
    escala = (DIBUJO_DP / 108 * LADO) / (der - izq)
    cuadro = img.resize((round(img.width * escala), round(img.height * escala)), Image.LANCZOS)
    lienzo = Image.new("RGBA", (LADO, LADO), (0, 0, 0, 0))
    cx, cy = (izq + der) / 2 * escala, (arr + aba) / 2 * escala
    lienzo.alpha_composite(cuadro, (round(LADO / 2 - cx), round(LADO / 2 - cy)))
    return lienzo


def fondo(img: Image.Image) -> Image.Image:
    """El dibujo ampliado y muy desenfocado, sobre el color medio de su borde."""
    izq, arr, der, aba = caja_opaca(img)
    centro = img.crop((izq, arr, der, aba)).convert("RGBA")
    medio = tuple(int(c) for c in np.asarray(centro).reshape(-1, 4)[::53, :3].mean(0))
    base = Image.new("RGBA", centro.size, medio + (255,))
    base.alpha_composite(centro)
    return base.resize((LADO, LADO), Image.LANCZOS).filter(ImageFilter.GaussianBlur(46)).convert("RGB")


def monocromo(maestro: Image.Image) -> Image.Image:
    """Siluetas claras del dibujo (la A, la hoja, la flor y la pluma) en blanco sobre transparente."""
    f = frente(maestro).convert("RGBA")
    a = np.asarray(f).astype(np.float32) / 255.0
    luz = a[..., :3] @ np.array([0.299, 0.587, 0.114], dtype=np.float32)
    mascara = np.clip((luz - 0.72) / 0.10, 0, 1) * a[..., 3]
    # Solo dentro de la zona segura: el borde brillante del vidrio no es parte de la silueta.
    y, x = np.mgrid[0:LADO, 0:LADO]
    # Fuera el borde brillante del vidrio: la zona segura se cierra con un borde suave, sin cortes secos.
    radio = 36 / 108 * LADO
    distancia = np.sqrt((x - LADO / 2) ** 2 + (y - LADO / 2) ** 2)
    mascara *= np.clip((radio - distancia) / 14, 0, 1).astype(np.float32)
    salida = np.zeros((LADO, LADO, 4), np.uint8)
    salida[..., :3] = 255
    salida[..., 3] = (mascara * 255).astype(np.uint8)
    return Image.fromarray(salida, "RGBA")


def main():
    maestro = Image.open(MAESTRO).convert("RGBA")
    origen = matiz_medio(np.asarray(maestro))
    RES.mkdir(parents=True, exist_ok=True)
    # Los logos de la pantalla «Acerca de»: uno por acento, a 384 px.
    logo = RAIZ / "feature/settings/src/main/res/drawable-nodpi"
    logo.mkdir(parents=True, exist_ok=True)
    monocromo(maestro).save(RES / "ic_amaranto_mono.webp", lossless=True)
    hoja = Image.new("RGBA", (len(ACENTOS) * 260 + 20, 2 * 260 + 20), (0, 0, 0, 0))
    for fila, modo in enumerate(("claro", "oscuro")):
        for col, (nombre, grados) in enumerate(ACENTOS.items()):
            img = teñir(maestro, origen, grados, modo == "oscuro")
            if modo == "claro":
                img.resize((384, 384), Image.LANCZOS).save(logo / f"logo_amaranto_{nombre}.webp", quality=92)
            frente(img).save(RES / f"ic_fg_{nombre}_{modo}.webp", lossless=True)
            fondo(img).save(RES / f"ic_bg_{nombre}_{modo}.webp", quality=90)
            mini = img.resize((240, 240), Image.LANCZOS)
            hoja.alpha_composite(mini, (20 + col * 260, 20 + fila * 260))
    hoja.save(RAIZ / "docs/portada/iconos.png", optimize=True)
    print("matiz origen", round(origen * 360))


main()
