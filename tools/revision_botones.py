#!/usr/bin/env python3
"""Recorrido temporal por los botones de la 1.0.16 y la 1.0.17 (no va a main)."""
import os
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import recorrido_en_emulador as r  # noqa: E402
from probar_en_emulador import PACKAGE, adb, find, has, start, tap  # noqa: E402


def swipe_up():
    adb("shell", "input", "swipe", "540", "2150", "540", "1800", "400")
    time.sleep(1)


def swipe_down():
    adb("shell", "input", "swipe", "540", "1800", "540", "2150", "400")
    time.sleep(1)


def reach(label):
    for _ in range(14):
        if has(label):
            return
        swipe_up()
    for _ in range(20):
        if has(label):
            return
        swipe_down()
    find(label, timeout=1)


def tab(name):
    if has("Ocultar teclado"):
        tap("Ocultar teclado")
    for _ in range(3):
        if has(name):
            break
        adb("shell", "input", "swipe", "900", "1500", "200", "1500", "300")
    tap(name)


def section(name):
    reach(name)
    tap(name)
    time.sleep(1)


def press(label):
    reach(label)
    tap(label)
    time.sleep(2)


def write(text):
    adb("shell", "input", "text", text.replace(" ", "%s"))


def main(apk, folder):
    r.salida = folder
    os.makedirs(folder, exist_ok=True)
    adb("install", "-r", apk)
    for key in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale"):
        adb("shell", "settings", "put", "global", key, "0", check=False)
    adb("logcat", "-c")
    start()

    def documento():
        tap("En blanco")
        time.sleep(3)
        tap("Hoja del documento")
        for index, line in enumerate(("cereza", "banana  con   espacios", "manzana")):
            if index:
                adb("shell", "input", "keyevent", "66")
            write(line)
        time.sleep(3)
        r.shot("documento")

    r.step("documento", documento)

    def mover():
        tab("Inicio")
        section("Mover y niveles")
        r.shot("mover-y-niveles")
        for button in ("Subir párrafo", "Bajar párrafo", "Duplicar párrafo", "Subir nivel de título"):
            press(button)
            r.shot(button.lower().replace(" ", "-"))
        press("Bajar nivel de título")

    r.step("mover", mover)

    def limpiar():
        tab("Inicio")
        section("Limpiar texto")
        r.shot("limpiar")
        press("Quitar espacios dobles")
        r.shot("sin-espacios-dobles")

    r.step("limpiar", limpiar)

    def seleccionar():
        tab("Inicio")
        section("Seleccionar texto")
        press("Oración")
        r.shot("oracion")
        section_name = "Subrayado doble y orden"
        section(section_name)
        press("Subrayado doble")
        r.shot("subrayado-doble")

    r.step("seleccionar y subrayar", seleccionar)

    def marcas():
        tab("Vista")
        press("Marcas de formato")
        r.shot("marcas-de-formato")

    r.step("marcas", marcas)

    def insertar():
        tab("Insertar")
        section("Páginas")
        r.shot("insertar-paginas")
        press("Portada")
        r.shot("portada")
        tab("Insertar")
        section("Texto")
        reach("Guion de no separación")
        r.shot("insertar-texto")

    r.step("insertar", insertar)

    def buscar():
        tap("Más opciones")
        r.shot("menu")
        press("Buscar y reemplazar")
        r.shot("buscar")

    r.step("buscar", buscar)

    def plantilla():
        if has("Cerrar búsqueda"):
            tap("Cerrar búsqueda")
        tap("Más opciones")
        press("Guardar como plantilla")
        r.shot("plantilla-guardada")
        adb("shell", "am", "force-stop", PACKAGE)
        start()
        tap("Plantillas")
        r.shot("mis-plantillas")
        find("Mis plantillas")
        tap("Documento sin título")
        time.sleep(3)
        r.shot("desde-mi-plantilla")

    r.step("plantilla", plantilla)

    r.check_alive("final")
    print("Pasos con problemas:", r.fallos or "ninguno")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
