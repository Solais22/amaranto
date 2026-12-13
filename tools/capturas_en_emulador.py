#!/usr/bin/env python3
"""Toma capturas de las pantallas principales de Amaranto en un emulador.

Uso: python3 tools/capturas_en_emulador.py ruta/al/app-debug.apk carpeta-de-salida

Cada paso es independiente: si una pantalla no se encuentra, se anota en el registro y se sigue
con la siguiente, para que siempre salga el mayor número posible de capturas.
"""
import os
import sys
import time

# Se reutilizan las funciones de adb y de lectura de pantalla de la prueba de humo.
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from probar_en_emulador import DOWNLOADS, adb, find, has, pick_file, screen, show, start, tap, PACKAGE  # noqa: E402

salida = ""


def shot(name):
    """Guarda una captura de la pantalla actual como [name].png."""
    time.sleep(2)
    data = adb_bytes("exec-out", "screencap", "-p")
    with open(os.path.join(salida, name + ".png"), "wb") as file:
        file.write(data)
    print(f"Captura {name}.png ({len(data)} bytes)")


def adb_bytes(*args):
    import subprocess
    return subprocess.run(["adb", *args], capture_output=True, timeout=180, check=True).stdout


def tap_xy(x, y):
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(2)


def step(title, action):
    """Ejecuta [action]; si falla lo anota y sigue."""
    try:
        action()
    except Exception as error:  # noqa: BLE001 - se quiere seguir con las demás pantallas
        print(f"!!! {title}: {error}")
        try:
            show(f"pantalla tras el fallo en {title}")
        except Exception:  # noqa: BLE001
            pass


def tap_containing(fragment, last=False):
    """Toca el primer (o el último, con [last]) nodo cuyo texto contiene [fragment]."""
    found = [
        bounds for text, description, bounds in screen()
        if fragment.lower() in (text or description).lower()
    ]
    if not found:
        show(f"no hay nada con {fragment!r}")
        raise AssertionError(f"No hay nada con {fragment!r}")
    x1, y1, x2, y2 = found[-1] if last else found[0]
    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
    time.sleep(3)


def main(apk, folder):
    global salida
    salida = folder
    os.makedirs(folder, exist_ok=True)
    adb("install", "-r", apk)
    # Modo claro de datos mínimos: sin animaciones para que las capturas salgan estables.
    for key in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale"):
        adb("shell", "settings", "put", "global", key, "0", check=False)
    start()
    step("inicio", lambda: shot("inicio"))

    def plantillas():
        # La barra de abajo es lo último de la pantalla; el título de la sección va más arriba.
        tap_containing("Plantillas", last=True)
        shot("plantillas")
        tap_containing("Inicio", last=True)

    step("plantillas", plantillas)

    def informe():
        tap_containing("Informe")
        time.sleep(4)
        find("Guardado")

    step("abrir un informe", informe)
    step("editor", lambda: shot("editor"))
    for tab in ("Inicio", "Insertar", "Diseño"):
        def pestaña(tab=tab):
            tap(tab)
            shot("pestana-" + tab.lower().replace("ñ", "n").replace("ó", "o"))
        step(f"pestaña {tab}", pestaña)

    def disposicion():
        tap("Disposición")
        shot("pestana-disposicion")

    step("pestaña Disposición", disposicion)

    def referencias():
        # Las referencias están al final de «Insertar»: se desliza el panel hasta verlas.
        tap("Insertar")
        _, _, _, tab_bottom = find("Insertar")
        for _ in range(8):
            if has("Índice de figuras"):
                break
            adb("shell", "input", "swipe", "540", str(tab_bottom + 450), "540", str(tab_bottom + 150), "300")
            time.sleep(1)
        shot("pestana-referencias")

    step("referencias", referencias)

    def tabla():
        # Se toca una celda de la tabla de «Resultados» para que se vean sus puntos de arrastre.
        left, top, right, bottom = find("Hoja del documento")
        x = left + (right - left) * 3 // 10
        y = top + (bottom - top) * 59 // 100
        tap_xy(x, y)
        # Al tocar la hoja sale el teclado y tapa la cinta; se oculta con su botón.
        tap_containing("Ocultar teclado")
        shot("tabla")

    step("tabla", tabla)

    def revision():
        # La pestaña Revisar queda fuera de la fila: se desliza hacia la izquierda.
        _, top, _, bottom = find("Disposición")
        row = str((top + bottom) // 2)
        adb("shell", "input", "swipe", "900", row, "150", row, "300")
        time.sleep(2)
        tap("Revisar")
        shot("pestana-revision")
        tap("Vista")
        shot("pestana-vista")

    step("pestaña Revisar", revision)

    def biblioteca():
        # Un BACK cierra el panel de la cinta y otro vuelve a la pantalla anterior.
        for _ in range(2):
            adb("shell", "input", "keyevent", "BACK")
            time.sleep(3)
        shot("inicio-con-documentos")
        tap_containing("Biblioteca", last=True)
        shot("biblioteca")

    step("biblioteca", biblioteca)

    def demostracion():
        # Un documento de ejemplo hecho con el propio motor (tools/generar_demo.sh).
        nombre = "Informe-de-demostracion.docx"
        local = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "docs", "demo", nombre)
        adb("push", local, f"{DOWNLOADS}/{nombre}")
        adb("shell", "content", "call", "--uri", "content://media", "--method", "scan_volume",
            "--arg", "external_primary", check=False)
        tap_containing("Inicio", last=True)
        tap("Menú")
        tap("Abrir un archivo de Word")
        pick_file(nombre)
        if has("Entendido"):
            tap("Entendido")
        find("Guardado")
        shot("demo-pagina")
        # Con números de página en el índice.
        tap("Insertar")
        _, _, _, tab_bottom = find("Insertar")
        for _ in range(8):
            if has("Actualizar índice"):
                break
            adb("shell", "input", "swipe", "540", str(tab_bottom + 450), "540", str(tab_bottom + 150), "300")
            time.sleep(1)
        tap("Actualizar índice")
        adb("shell", "input", "keyevent", "BACK")
        time.sleep(2)
        shot("demo-indice")
        adb("shell", "input", "swipe", "540", "1500", "540", "500", "400")
        shot("demo-pagina-2")
        adb("shell", "input", "keyevent", "BACK")
        time.sleep(3)

    step("documento de demostración", demostracion)

    def ajustes():
        tap_containing("Ajustes", last=True)
        shot("ajustes")
        tap_containing("Apariencia")
        time.sleep(3)
        shot("apariencia")

    step("ajustes", ajustes)

    def oscuro():
        # El tema se elige en Ajustes › Apariencia; el modo del sistema no lo cambia.
        tap_containing("Oscuro")
        time.sleep(3)
        shot("apariencia-oscuro")
        adb("shell", "input", "keyevent", "BACK")
        time.sleep(2)
        tap_containing("Biblioteca", last=True)
        shot("biblioteca-oscuro")
        tap_containing("Plantillas", last=True)
        shot("plantillas-oscuro")
        tap_containing("Inicio", last=True)
        shot("inicio-oscuro")
        tap_containing("Informe")
        time.sleep(4)
        find("Guardado")
        shot("editor-oscuro")
        for tab in ("Insertar", "Diseño"):
            tap(tab)
            shot("pestana-" + tab.lower().replace("ñ", "n") + "-oscuro")

    step("modo oscuro", oscuro)
    print("Capturas hechas:", sorted(os.listdir(folder)))


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
