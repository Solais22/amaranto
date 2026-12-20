#!/usr/bin/env python3
"""Genera los iconos del lanzador de Amaranto a partir de los siete dibujos maestros (uno por acento).

Los maestros salen de la hoja de iconos con `python3 tools/recortar_iconos.py` y viven en
tools/iconos/<acento>.png. Para cada acento y cada modo (claro y oscuro) escribe:
  - la capa frontal del icono adaptable (el dibujo dentro de la zona segura);
  - la capa de fondo (el mismo dibujo ampliado y desenfocado, para que el borde se funda con él);
y una sola capa monocroma para el icono con tema de Android 13. El modo claro es el dibujo tal cual;
el oscuro es el mismo con las luces más bajas. También deja los logos de «Acerca de», el icono del README
(docs/portada/icono.png) y la hoja de vistas previas docs/portada/iconos.png. Uso: python3 tools/generar_iconos.py
"""
from pathlib import Path

import numpy as np
from scipy import ndimage as ndi
from PIL import Image, ImageFilter

RAIZ = Path(__file__).resolve().parent.parent
MAESTROS = RAIZ / "tools/iconos"
RES = RAIZ / "app/src/main/res/drawable-nodpi"

# Los siete acentos de AppIcon.kt; cada uno tiene su dibujo maestro tools/iconos/<acento>.png.
ACENTOS = ["red", "orange", "green", "sky", "violet", "purple", "pink"]
LADO = 432          # 108 dp a xxxhdpi
DIBUJO_DP = 70      # ancho del cuadrado redondeado dentro de los 108 dp (zona segura de 72 dp)


def oscurecer(img: Image.Image) -> Image.Image:
    """El dibujo del modo oscuro: las luces bajan con una curva suave y el color pierde un poco de fuerza."""
    alfa = img.getchannel("A")
    hsv = np.asarray(img.convert("RGB").convert("HSV")).astype(np.float32)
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
    """El fondo del icono adaptable: los colores de justo dentro del borde del cuadrado, prolongados hacia fuera.

    Se parte del cuadrado ya colocado (como lo dibuja [frente]), se descarta su borde brillante y todo lo
    demás se rellena con el color más cercano que queda; así el fondo continúa el degradado del dibujo sin
    halos pálidos ni costuras. La parte de dentro no se ve, la tapa la capa frontal.
    """
    colocado = np.asarray(frente(img))
    firme = ndi.binary_erosion(colocado[..., 3] > 240, iterations=24)
    _, (fila, columna) = ndi.distance_transform_edt(~firme, return_indices=True)
    relleno = Image.fromarray(colocado[fila, columna][..., :3], "RGB")
    return relleno.filter(ImageFilter.GaussianBlur(10))


def monocromo(maestro: Image.Image) -> Image.Image:
    """Siluetas claras del dibujo (la A, la hoja, la flor y la pluma) en blanco sobre transparente."""
    f = frente(maestro).convert("RGBA")
    a = np.asarray(f).astype(np.float32) / 255.0
    luz = a[..., :3] @ np.array([0.299, 0.587, 0.114], dtype=np.float32)
    # Se suaviza la luz para que el grano del dibujo no deje manchas en la silueta.
    luz = np.asarray(Image.fromarray((luz * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(1.6))).astype(np.float32) / 255.0
    mascara = np.clip((luz - 0.60) / 0.08, 0, 1) * a[..., 3]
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
    RES.mkdir(parents=True, exist_ok=True)
    # Los logos de la pantalla «Acerca de»: uno por acento, a 384 px.
    logo = RAIZ / "feature/settings/src/main/res/drawable-nodpi"
    logo.mkdir(parents=True, exist_ok=True)
    maestros = {nombre: Image.open(MAESTROS / f"{nombre}.png").convert("RGBA") for nombre in ACENTOS}
    # La silueta monocroma sale del rosa: la A es la parte clara, igual en todos.
    monocromo(maestros["pink"]).save(RES / "ic_amaranto_mono.webp", lossless=True)
    hoja = Image.new("RGBA", (len(ACENTOS) * 260 + 20, 2 * 260 + 20), (0, 0, 0, 0))
    for fila, modo in enumerate(("claro", "oscuro")):
        for col, nombre in enumerate(ACENTOS):
            img = maestros[nombre] if modo == "claro" else oscurecer(maestros[nombre])
            if modo == "claro":
                img.resize((384, 384), Image.LANCZOS).save(logo / f"logo_amaranto_{nombre}.webp", quality=92)
            frente(img).save(RES / f"ic_fg_{nombre}_{modo}.webp", lossless=True)
            fondo(img).save(RES / f"ic_bg_{nombre}_{modo}.webp", quality=90)
            mini = img.resize((240, 240), Image.LANCZOS)
            hoja.alpha_composite(mini, (20 + col * 260, 20 + fila * 260))
    hoja.save(RAIZ / "docs/portada/iconos.png", optimize=True)
    # El icono de la portada del README es el del acento de siempre (violeta), en claro.
    maestros["violet"].resize((512, 512), Image.LANCZOS).save(RAIZ / "docs/portada/icono.png", optimize=True)
    print("iconos generados:", len(ACENTOS) * 2)


main()
