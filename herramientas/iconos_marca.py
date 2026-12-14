"""
Genera app/src/main/java/com/empenos/app/ui/tema/IconosMarca.kt con los logos de las marcas de la lista.
Los logos se bajan una sola vez, aquí; la app los trae adentro y no necesita internet para mostrarlos.

De dónde salen:
- Simple Icons (https://simpleicons.org, CC0): logos de 24x24 de un color.
- theSVG (https://github.com/glincker/thesvg, MIT): marcas que Simple Icons no tiene, como Tecno.
Las marcas son de sus dueños.

Uso, desde la carpeta del proyecto:
    python herramientas/iconos_marca.py

Para agregar una marca: ponerla en MARCAS (Simple Icons) o en THESVG (theSVG) y volver a correr el script.
Si no se encuentra, el script avisa y la salta.
"""
import json
import re
import sys
import unicodedata
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

BASE = "https://raw.githubusercontent.com/simple-icons/simple-icons/develop"
BASE_THESVG = "https://raw.githubusercontent.com/glincker/thesvg/main/public/icons"

# Nombre en la app -> nombre en Simple Icons.
MARCAS = {
    # Celulares
    "Samsung": "Samsung", "Xiaomi": "Xiaomi", "Motorola": "Motorola", "Apple": "Apple",
    "Huawei": "Huawei", "Oppo": "OPPO", "Honor": "Honor", "Vivo": "vivo", "Nokia": "Nokia",
    "Google": "Google", "OnePlus": "OnePlus",
    # Redmi y Poco son marcas de Xiaomi: usan su logo.
    "Redmi": "Xiaomi", "Poco": "Xiaomi",
    "Hyundai": "Hyundai", "Lenovo": "Lenovo", "Asus": "ASUS", "ROG": "Republic of Gamers",
    "Sony": "Sony", "LG": "LG", "Meizu": "Meizu", "Fairphone": "Fairphone", "HTC": "HTC",
    "BlackBerry": "Blackberry", "Kyocera": "Kyocera", "Sharp": "sharp", "CAT": "Caterpillar",
    "Caterpillar": "Caterpillar", "Panasonic": "Panasonic", "Razer": "Razer", "Siemens": "Siemens",
    "Ericsson": "Ericsson",
    # Motos
    "Yamaha": "Yamaha Motor Corporation", "Honda": "Honda", "Suzuki": "Suzuki", "KTM": "KTM",
    # Medios de pago (para finanzas)
    "Visa": "Visa", "Mastercard": "MasterCard", "PayPal": "PayPal", "Nubank": "Nubank",
}

# Nombre en la app -> carpeta en theSVG (public/icons/<carpeta>/default.svg).
THESVG = {
    "Tecno": "tecno", "ZTE": "zte",
    "Bajaj": "bajaj-auto", "Hero": "hero-motocorp",
}

SALIDA = Path("app/src/main/java/com/empenos/app/ui/tema/IconosMarca.kt")
SVG = "{http://www.w3.org/2000/svg}"


def bajar(url: str) -> str:
    peticion = urllib.request.Request(url, headers={"User-Agent": "iconos-marca"})
    with urllib.request.urlopen(peticion, timeout=30) as r:
        return r.read().decode("utf-8")


def slug(titulo: str) -> str:
    """Misma regla de Simple Icons para el nombre del archivo."""
    t = titulo.lower().replace("+", "plus").replace(".", "dot").replace("&", "and")
    t = unicodedata.normalize("NFD", t)
    return re.sub(r"[^a-z0-9]", "", t)


def clave(texto: str) -> str:
    t = unicodedata.normalize("NFD", texto.strip().lower())
    return re.sub(r"[^a-z0-9]", "", t)


def kotlin(texto: str) -> str:
    return texto.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$")


def numero(valor: float) -> str:
    return f"{round(valor, 4)}f"


def leer_estilo(texto: str) -> dict:
    return dict(
        (k.strip(), v.strip()) for k, v in (p.split(":", 1) for p in texto.split(";") if ":" in p)
    )


def partes_thesvg(svg: str):
    """Lee un SVG de theSVG: caminos y polígonos con su color, el tamaño y cuánto moverlos."""
    raiz = ET.fromstring(svg)
    clases = {}
    for estilo in raiz.iter(f"{SVG}style"):
        for nombre, cuerpo in re.findall(r"\.([\w-]+)\s*\{([^}]*)\}", estilo.text or ""):
            clases[nombre] = leer_estilo(cuerpo)
    x, y, ancho, alto = (float(v) for v in re.split(r"[\s,]+", raiz.get("viewBox").strip()))
    partes = []

    def recorrer(nodo, mover):
        transformacion = nodo.get("transform")
        if transformacion:
            m = re.fullmatch(r"translate\(\s*([-\d.e]+)[\s,]+([-\d.e]+)\s*\)", transformacion.strip())
            if not m:
                raise ValueError(f"transformación no soportada: {transformacion}")
            mover = (mover[0] + float(m.group(1)), mover[1] + float(m.group(2)))
        etiqueta = nodo.tag.replace(SVG, "")
        if etiqueta in ("path", "polygon"):
            estilo = {**clases.get(nodo.get("class", ""), {}), **leer_estilo(nodo.get("style", ""))}
            relleno = estilo.get("fill") or nodo.get("fill") or "#000000"
            regla = estilo.get("fill-rule") or nodo.get("fill-rule") or "nonzero"
            if etiqueta == "path":
                trazo = nodo.get("d")
            else:
                puntos = re.findall(r"[-\d.e]+", nodo.get("points"))
                pares = [f"{puntos[i]},{puntos[i + 1]}" for i in range(0, len(puntos), 2)]
                trazo = "M" + pares[0] + "".join(" L" + p for p in pares[1:]) + "Z"
            partes.append((" ".join(trazo.split()), relleno.lstrip("#").upper(), regla == "evenodd", mover))
        for hijo in nodo:
            recorrer(hijo, mover)

    recorrer(raiz, (0.0, 0.0))
    movimientos = {p[3] for p in partes}
    if len(movimientos) > 1:
        raise ValueError("partes con movimientos distintos")
    mx, my = movimientos.pop()
    return partes, ancho, alto, mx - x, my - y


def linea_logo(nombre, titulo, partes, ancho=24.0, alto=24.0, mover_x=0.0, mover_y=0.0) -> str:
    textos = ", ".join(
        f'ParteLogo("{kotlin(t)}", 0xFF{c}.toInt()' + (", parImpar = true)" if par else ")")
        for t, c, par in partes
    )
    extra = ""
    if (ancho, alto) != (24.0, 24.0):
        extra += f", ancho = {numero(ancho)}, alto = {numero(alto)}"
    if (mover_x, mover_y) != (0.0, 0.0):
        extra += f", moverX = {numero(mover_x)}, moverY = {numero(mover_y)}"
    return f'        "{clave(nombre)}" to LogoMarca("{titulo}", listOf({textos}){extra}),'


def main() -> None:
    datos = json.loads(bajar(f"{BASE}/data/simple-icons.json"))
    por_titulo = {i["title"]: i for i in datos}
    lineas = []
    for nombre, titulo in MARCAS.items():
        icono = por_titulo.get(titulo)
        if icono is None:
            print(f"Simple Icons no tiene {titulo}; se salta", file=sys.stderr)
            continue
        svg = bajar(f"{BASE}/icons/{icono.get('slug') or slug(titulo)}.svg")
        trazo = re.search(r'<path d="([^"]+)"', svg).group(1)
        lineas.append(linea_logo(nombre, titulo, [(trazo, icono["hex"].upper(), False)]))
        print(f"{nombre}: {titulo} #{icono['hex']}")
    for nombre, carpeta in THESVG.items():
        try:
            partes, ancho, alto, mx, my = partes_thesvg(bajar(f"{BASE_THESVG}/{carpeta}/default.svg"))
        except Exception as error:
            print(f"theSVG: no se pudo leer {carpeta} ({error}); se salta", file=sys.stderr)
            continue
        lineas.append(linea_logo(nombre, nombre, [(t, c, par) for t, c, par, _ in partes], ancho, alto, mx, my))
        print(f"{nombre}: theSVG {carpeta}, {len(partes)} partes")
    SALIDA.write_text(PLANTILLA.replace("@LOGOS@", "\n".join(lineas)), encoding="utf-8")
    print(f"Listo: {len(lineas)} logos en {SALIDA}")


PLANTILLA = '''package com.empenos.app.ui.tema

// Archivo generado por herramientas/iconos_marca.py: no editar a mano.
// Logos de Simple Icons (https://simpleicons.org, CC0) y theSVG (https://github.com/glincker/thesvg, MIT).
// Las marcas son de sus dueños.

/** Una parte del logo: trazo SVG, color (ARGB) y si se rellena con la regla par-impar. */
data class ParteLogo(val trazo: String, val color: Int, val parImpar: Boolean = false)

/**
 * Logo de una marca. Las partes se dibujan en un lienzo de ancho x alto (24x24 en Simple Icons),
 * movidas moverX y moverY para que el dibujo empiece en la esquina.
 */
data class LogoMarca(
    val titulo: String,
    val partes: List<ParteLogo>,
    val ancho: Float = 24f,
    val alto: Float = 24f,
    val moverX: Float = 0f,
    val moverY: Float = 0f,
)

object IconosMarca {
    private val LOGOS = mapOf(
@LOGOS@
    )

    /** Logo de la marca escrita, sin importar mayúsculas, tildes ni espacios; null si no hay. */
    fun de(marca: String): LogoMarca? = LOGOS[clave(marca)]

    private fun clave(texto: String): String =
        java.text.Normalizer.normalize(texto.trim().lowercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("[^a-z0-9]"), "")
}
'''

if __name__ == "__main__":
    main()
