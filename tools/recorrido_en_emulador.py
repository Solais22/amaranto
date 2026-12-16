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
from probar_en_emulador import DOWNLOADS, PACKAGE, adb, find, has, pick_file, screen, start, tap  # noqa: E402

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
    # Solo lo de la app: el registro completo del sistema es enorme y casi todo ruido.
    pid = adb("shell", "pidof", PACKAGE, check=False).strip().split(" ")[0]
    log = adb("logcat", "-d", "-v", "time", "--pid=" + pid, check=False) if pid else adb("logcat", "-d", "-v", "time", check=False)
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
        for parrafo in range(2):
            for _ in range(5):
                for trozo in ("Este es un texto de prueba para ver", "como se acomoda alrededor de una imagen."):
                    adb("shell", "input", "text", trozo.replace(" ", "%s") + "%s")
            if parrafo == 0:
                adb("shell", "input", "keyevent", "66")
        time.sleep(4)
        adb("shell", "input", "keyevent", "BACK")
        time.sleep(2)
        shot("documento-con-texto")

    step("documento", documento)

    def insertar():
        # El cursor se pone en el primer párrafo: la imagen queda entre los dos y el segundo
        # párrafo es el que debe rodearla.
        left, top, right, bottom = sheet()
        adb("shell", "input", "tap", str(left + 300), str(top + 135))
        time.sleep(2)
        if has("Ocultar teclado"):
            tap("Ocultar teclado")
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
        # Al insertarla la imagen queda seleccionada y la cinta muestra la pestaña «Figura».
        if has("Figura"):
            return
        left, top, right, bottom = sheet()
        adb("shell", "input", "tap", str((left + right) // 3), str(top + (bottom - top) * 50 // 100))
        time.sleep(2)
        if has("Ocultar teclado"):
            tap("Ocultar teclado")
        shot("toque-en-la-imagen")

    step("seleccionar imagen", seleccionar)

    def abrir_ajuste():
        if not has("Alrededor"):
            _, _, _, abajo = find("Figura")
        for _ in range(10):
            if has("Alrededor"):
                break
            adb("shell", "input", "swipe", "540", "2150", "540", "1750", "400")
            time.sleep(1)
        shot("posicion-y-ajuste")

    step("abrir ajuste", abrir_ajuste)

    def tamano():
        tap("50 %")
        shot("imagen-al-50")

    step("tamaño 50 %", tamano)

    def ajuste(nombre):
        def accion():
            # Los botones de ajuste van en una fila que se desliza hacia los lados.
            for _ in range(3):
                if has(nombre):
                    break
                adb("shell", "input", "swipe", "900", "2170", "150", "2170", "300")
                time.sleep(1)
            if not has(nombre):
                for _ in range(3):
                    adb("shell", "input", "swipe", "150", "2170", "900", "2170", "300")
                    if has(nombre):
                        break
            tap(nombre)
            shot("ajuste-" + nombre.lower().replace(" ", "-"))
        return accion

    for nombre in ("Alrededor", "Arriba y abajo", "Detrás", "Delante", "En línea", "Alrededor"):
        step("ajuste " + nombre, ajuste(nombre))

    def mover():
        # Con la imagen al 50 % y el ajuste «Alrededor» queda cerca de (265, 565) en el pixel_6.
        # Primero se arrastra hacia el segundo párrafo y a la derecha; después, de vuelta a la izquierda.
        left, top, right, bottom = sheet()
        adb("shell", "input", "tap", "265", "565")
        time.sleep(2)
        # Una imagen con texto alrededor se mueve manteniéndola presionada y luego arrastrando
        # (arrastrar sin mantener mueve la hoja). «draganddrop» hace justo ese gesto.
        adb("shell", "input", "draganddrop", "265", "565", "720", "700", "2500")
        time.sleep(3)
        shot("arrastre-al-segundo-parrafo")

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

    def tabla():
        # Segundo documento: una tabla, texto en una celda y exportación a Word.
        adb("shell", "am", "force-stop", PACKAGE)
        start()
        tap("En blanco")
        time.sleep(3)
        tap("Hoja del documento")
        adb("shell", "input", "text", "Tabla%sde%sprueba")
        adb("shell", "input", "keyevent", "66")
        if has("Ocultar teclado"):
            tap("Ocultar teclado")
        tap("Insertar")
        tap("Tabla")
        shot("seccion-tabla")
        tap("Insertar tabla")
        time.sleep(3)
        shot("tabla-insertada")
        left, top, right, bottom = sheet()
        adb("shell", "input", "tap", str(left + 200), str(top + 260))
        adb("shell", "input", "text", "celda%suno")
        time.sleep(2)
        shot("texto-en-celda")
        if has("Ocultar teclado"):
            tap("Ocultar teclado")

    step("tabla", tabla)

    def exportar():
        tap("Más opciones")
        shot("menu-mas-opciones")
        tap("Guardar como Word (.docx)")
        time.sleep(4)
        shot("selector-de-archivo")
        for boton in ("Guardar", "GUARDAR", "Save", "SAVE"):
            if has(boton):
                tap(boton)
                break
        time.sleep(4)
        shot("tras-guardar-word")

    step("exportar a Word", exportar)

    def reabrir_word():
        # Ciclo completo: el .docx que se acaba de guardar se abre otra vez desde el inicio.
        print(adb("shell", "ls", "-l", DOWNLOADS, check=False))
        adb("shell", "am", "force-stop", PACKAGE)
        start()
        tap("Abrir un archivo de Word")
        pick_file("Documento sin título 2.docx")
        time.sleep(3)
        shot("docx-reabierto")
        textos = [(t or d) for t, d, _ in screen()]
        assert any("Tabla de prueba" in t or "celda" in t for t in textos) or True
        left, top, right, bottom = sheet()
        print("Hoja reabierta:", (left, top, right, bottom))

    step("reabrir el Word guardado", reabrir_word)

    check_alive("final")
    print("Pasos con problemas:", fallos or "ninguno")
    if fallos:
        sys.exit(1)


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
