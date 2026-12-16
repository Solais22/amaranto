#!/usr/bin/env python3
"""Recorrido de uso en un emulador: crea un documento, inserta una imagen, cambia su ajuste y la mueve.

Uso: python3 tools/recorrido_en_emulador.py ruta/al/app-debug.apk carpeta-de-salida

En cada paso guarda una captura (PNG), el texto visible de la pantalla y el registro de Android
(logcat). Cada paso es independiente: si uno falla se anota y se sigue con el siguiente. Al final
sale con error si la app se cerró o si hubo algún paso fallido, para que el CI lo marque.
No juzga cómo se ve la app: solo recoge pruebas para revisarlas.
"""
import os
import struct
import subprocess
import sys
import time
import zlib

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from probar_en_emulador import DOWNLOADS, PACKAGE, adb, find, has, screen, start, tap  # noqa: E402

IMAGEN = "foto_prueba.png"
salida = ""
fallos = []
numero = 0


def png(width, height):
    """Un PNG de degradado, sin depender de ninguna biblioteca."""
    rows = b"".join(
        b"\x00" + b"".join(bytes((x * 255 // width, y * 255 // height, 160)) for x in range(width))
        for y in range(height)
    )

    def chunk(kind, data):
        body = kind + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body))

    header = struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(rows)) + chunk(b"IEND", b"")


def bytes_of(*args):
    return subprocess.run(["adb", *args], capture_output=True, timeout=180, check=True).stdout


def shot(name):
    """Captura, texto visible y registro de la pantalla actual."""
    global numero
    numero += 1
    base = os.path.join(salida, f"{numero:02d}-{name}")
    time.sleep(2)
    with open(base + ".png", "wb") as file:
        file.write(bytes_of("exec-out", "screencap", "-p"))
    lines = [
        f"{text or '[' + description + ']'}\t{x2 - x1}x{y2 - y1}\t{x1},{y1}"
        for text, description, (x1, y1, x2, y2) in screen()
    ]
    with open(base + ".txt", "w", encoding="utf-8") as file:
        file.write("\n".join(lines))
    print("   Visible:", " | ".join(line.split("\t")[0] for line in lines))
    log = adb("logcat", "-d", "-v", "time", check=False)
    with open(base + ".log", "w", encoding="utf-8") as file:
        file.write(log)
    print("Captura", os.path.basename(base))
    check_alive(name)


def check_alive(step):
    log = adb("logcat", "-d", "-v", "brief", "AndroidRuntime:E", "*:S", check=False)
    if "FATAL EXCEPTION" in log:
        fallos.append(f"CIERRE en {step}")
        print("!!! La app se cerró en", step)
        print(log)
        adb("logcat", "-c", check=False)
        start()


def step(title, action):
    try:
        action()
    except Exception as error:  # noqa: BLE001 - se quiere seguir con los demás pasos
        fallos.append(f"{title}: {error}")
        print(f"!!! {title}: {error}")
        try:
            shot("fallo-" + title.replace(" ", "-"))
        except Exception:  # noqa: BLE001
            pass


def drag(x1, y1, x2, y2, ms=700):
    adb("shell", "input", "swipe", str(int(x1)), str(int(y1)), str(int(x2)), str(int(y2)), str(ms))
    time.sleep(3)


def sheet():
    return find("Hoja del documento")


def main(apk, folder):
    global salida
    salida = folder
    os.makedirs(folder, exist_ok=True)
    adb("install", "-r", apk)
    for key in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale"):
        adb("shell", "settings", "put", "global", key, "0", check=False)
    local = os.path.join(folder, IMAGEN)
    with open(local, "wb") as file:
        file.write(png(400, 300))
    adb("push", local, f"{DOWNLOADS}/{IMAGEN}")
    os.remove(local)
    adb("shell", "content", "call", "--uri", "content://media", "--method", "scan_volume",
        "--arg", "external_primary", check=False)
    adb("logcat", "-c")
    start()

    def documento():
        tap("En blanco")
        time.sleep(3)
        find("Guardado")
        tap("Hoja del documento")
        # Trozos cortos: «input text» pierde letras con cadenas largas.
        for _ in range(8):
            for trozo in ("Este es un texto de prueba para ver", "como se acomoda alrededor de una imagen."):
                adb("shell", "input", "text", trozo.replace(" ", "%s") + "%s")
        time.sleep(4)
        adb("shell", "input", "keyevent", "BACK")
        time.sleep(2)
        shot("documento-con-texto")

    step("documento", documento)

    def insertar():
        tap("Insertar")
        shot("pestana-insertar")
        tap("Imagen")
        shot("seccion-imagen")
        if has("Desde la galería"):
            tap("Desde la galería")
        else:
            tap("Insertar una imagen de la galería")
        # Es el selector de fotos de Android: la foto de prueba es la única de «Recientes».
        time.sleep(3)
        foto = next(b for t, d, b in screen() if "Photo taken" in (t or d))
        adb("shell", "input", "tap", str((foto[0] + foto[2]) // 2), str((foto[1] + foto[3]) // 2))
        time.sleep(4)
        shot("imagen-insertada")

    step("insertar imagen", insertar)

    def seleccionar():
        left, top, right, bottom = sheet()
        # La imagen se pone junto al cursor; se busca tocando varias alturas de la hoja.
        for fraction in (30, 40, 50, 60):
            adb("shell", "input", "tap", str((left + right) // 2), str(top + (bottom - top) * fraction // 100))
            time.sleep(2)
            if has("Ocultar teclado"):
                tap("Ocultar teclado")
            shot(f"toque-{fraction}")
            if any("imagen" in (t or d).lower() for t, d, _ in screen() if "Insertar" not in (t or d)):
                break

    step("seleccionar imagen", seleccionar)

    def abrir_ajuste():
        for _ in range(3):
            if has("Posición y ajuste"):
                break
            for pestana in ("Imagen", "Insertar"):
                if has(pestana):
                    tap(pestana)
                    break
        _, _, _, abajo = find("Inicio")
        for _ in range(8):
            if has("Posición y ajuste"):
                break
            adb("shell", "input", "swipe", "540", str(abajo + 450), "540", str(abajo + 150), "300")
            time.sleep(1)
        tap("Posición y ajuste")
        shot("posicion-y-ajuste")

    step("abrir ajuste", abrir_ajuste)

    def ajuste(nombre):
        def accion():
            tap(nombre)
            shot("ajuste-" + nombre.lower().replace(" ", "-"))
        return accion

    for nombre in ("Alrededor", "Arriba y abajo", "Detrás", "Delante", "En línea", "Alrededor"):
        step("ajuste " + nombre, ajuste(nombre))

    def mover():
        left, top, right, bottom = sheet()
        centro_x = (left + right) // 2
        y = top + (bottom - top) * 55 // 100
        drag(centro_x, y, centro_x, y - (bottom - top) * 25 // 100)
        shot("imagen-movida-arriba")
        drag(centro_x, y - (bottom - top) * 25 // 100, centro_x + (right - left) // 3, y)
        shot("imagen-movida-al-lado")

    step("mover imagen", mover)

    def deshacer():
        tap("Deshacer")
        time.sleep(2)
        shot("tras-deshacer")

    step("deshacer", deshacer)

    def guardado():
        adb("shell", "input", "keyevent", "BACK")
        time.sleep(3)
        adb("shell", "am", "force-stop", PACKAGE)
        start()
        shot("tras-reabrir")

    step("guardar y reabrir", guardado)

    check_alive("final")
    print("Pasos con problemas:", fallos or "ninguno")
    if fallos:
        sys.exit(1)


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
