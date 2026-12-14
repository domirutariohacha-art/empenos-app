"""
Genera app/src/main/java/com/empenos/app/ui/tema/IconosMarca.kt con los logos de las marcas de la lista.
Los logos se bajan una sola vez, aquí; la app los trae adentro y no necesita internet para mostrarlos.

De dónde salen:
- Simple Icons (https://simpleicons.org, CC0): logos de 24x24 de un color.
- theSVG (https://github.com/glincker/thesvg, MIT): marcas que Simple Icons no tiene, como Tecno.
- Wikimedia Commons (https://commons.wikimedia.org, dominio público): motos como Keeway o Haojue.
- SVG propios en herramientas/logos (Poco, Redmi).
Los logos que solo hay en imagen (Bera, Empire Keeway, modelos de AKT) no pasan por aquí:
son PNG en app/src/main/res/drawable-nodpi y se listan en ui/tema/LogosImagen.kt.
  Estos SVG traen transformaciones y figuras sueltas; el script los aplana en trazos simples.
Las marcas son de sus dueños.

Uso, desde la carpeta del proyecto:
    python herramientas/iconos_marca.py

Para agregar una marca: ponerla en MARCAS (Simple Icons), THESVG (theSVG) o COMMONS (nombre del
archivo en Wikimedia Commons, que debe ser de dominio público) y volver a correr el script.
Si no se encuentra, el script avisa y la salta.
"""
import hashlib
import json
import math
import time
import re
import sys
import unicodedata
import urllib.parse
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

# Nombre en la app -> archivo en Wikimedia Commons. Varias marcas pueden usar el mismo logo.
COMMONS = {
    "Keeway": "Keeway logo.svg",
    "Haojue": "Haojue Holdings logo.svg", "SYM": "SYM logo of Sanyang Motor 20180408.svg",
    "CFMoto": "CFMOTO Logo.svg", "Royal Enfield": "Royal Enfield logo new.svg",
    "AKT": "Akt logo.svg", "Auteco": "Auteco logo.svg",
}

# Nombre en la app -> SVG guardado en herramientas/logos (logos que consiguió el dueño de la app).
LOCALES = {"Poco": "poco.svg", "Redmi": "redmi.svg"}
CARPETA_LOCALES = Path(__file__).parent / "logos"

SALIDA = Path("app/src/main/java/com/empenos/app/ui/tema/IconosMarca.kt")
SVG = "{http://www.w3.org/2000/svg}"


def bajar(url: str) -> str:
    """Baja un texto; si la red se demora, lo intenta otra vez hasta tres veces."""
    for intento in range(3):
        peticion = urllib.request.Request(url, headers={"User-Agent": "iconos-marca"})
        try:
            with urllib.request.urlopen(peticion, timeout=60) as r:
                return r.read().decode("utf-8")
        except TimeoutError:
            if intento == 2:
                raise
            time.sleep(3)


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


# ---------- Aplanar SVG de Commons: transformaciones, rectángulos, polígonos y colores heredados ----------

def leer_svg_texto(datos: bytes) -> str:
    if datos[:2] in (b"\xff\xfe", b"\xfe\xff"):
        return datos.decode("utf-16")
    return datos.decode("utf-8")


def matriz_de(texto: str):
    """Convierte transform="..." en una matriz (a, b, c, d, e, f)."""
    total = (1.0, 0.0, 0.0, 1.0, 0.0, 0.0)
    for nombre, args in re.findall(r"(\w+)\s*\(([^)]*)\)", texto or ""):
        n = [float(v) for v in re.findall(r"[-+]?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?", args)]
        if nombre == "matrix":
            m = tuple(n)
        elif nombre == "translate":
            m = (1, 0, 0, 1, n[0], n[1] if len(n) > 1 else 0)
        elif nombre == "scale":
            m = (n[0], 0, 0, n[1] if len(n) > 1 else n[0], 0, 0)
        elif nombre == "rotate":
            r = math.radians(n[0])
            m = (math.cos(r), math.sin(r), -math.sin(r), math.cos(r), 0, 0)
            if len(n) == 3:
                m = multiplicar(multiplicar((1, 0, 0, 1, n[1], n[2]), m), (1, 0, 0, 1, -n[1], -n[2]))
        else:
            raise ValueError(f"transformación no soportada: {nombre}")
        total = multiplicar(total, m)
    return total


def multiplicar(m1, m2):
    a1, b1, c1, d1, e1, f1 = m1
    a2, b2, c2, d2, e2, f2 = m2
    return (a1 * a2 + c1 * b2, b1 * a2 + d1 * b2, a1 * c2 + c1 * d2, b1 * c2 + d1 * d2,
            a1 * e2 + c1 * f2 + e1, b1 * e2 + d1 * f2 + f1)


def comandos_absolutos(d: str):
    """Lee un trazo SVG y lo deja en M, L, C, Q y Z absolutos (sin arcos)."""
    fichas = re.findall(r"[MmLlHhVvCcSsQqTtZzAa]|[-+]?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?", d)
    salida, i, letra = [], 0, None
    x = y = inicio_x = inicio_y = 0.0
    ultimo_control = None

    def num():
        nonlocal i
        i += 1
        return float(fichas[i - 1])

    def bandera():
        """Las banderas de un arco son una sola cifra y pueden venir pegadas: "011" son 0, 1 y 1."""
        nonlocal i
        ficha = fichas[i]
        if len(ficha) > 1 and ficha[0] in "01":
            fichas[i] = ficha[1:]
            return ficha[0] == "1"
        i += 1
        return float(ficha) != 0

    while i < len(fichas):
        if re.fullmatch(r"[A-Za-z]", fichas[i]):
            letra = fichas[i]
            i += 1
            if letra in "Zz":
                salida.append(("Z",))
                x, y = inicio_x, inicio_y
                ultimo_control = None
                continue
        relativo = letra.islower()
        base_x, base_y = (x, y) if relativo else (0.0, 0.0)
        l = letra.upper()
        if l == "A":
            rx, ry, giro = num(), num(), num()
            grande, barrido = bandera(), bandera()
            fin_x, fin_y = base_x + num(), base_y + num()
            salida.extend(arco_a_curvas(x, y, rx, ry, giro, grande, barrido, fin_x, fin_y))
            x, y = fin_x, fin_y
            ultimo_control = None
            continue
        if l == "M":
            x, y = base_x + num(), base_y + num()
            salida.append(("M", x, y))
            inicio_x, inicio_y = x, y
            letra = "l" if relativo else "L"
            ultimo_control = None
        elif l == "L":
            x, y = base_x + num(), base_y + num()
            salida.append(("L", x, y))
            ultimo_control = None
        elif l == "H":
            x = base_x + num()
            salida.append(("L", x, y))
            ultimo_control = None
        elif l == "V":
            y = (y if relativo else 0.0) + num()
            salida.append(("L", x, y))
            ultimo_control = None
        elif l in "CS":
            if l == "C":
                x1, y1 = base_x + num(), base_y + num()
            else:
                x1, y1 = (2 * x - ultimo_control[0], 2 * y - ultimo_control[1]) if ultimo_control else (x, y)
            x2, y2 = base_x + num(), base_y + num()
            x, y = base_x + num(), base_y + num()
            salida.append(("C", x1, y1, x2, y2, x, y))
            ultimo_control = (x2, y2)
        elif l in "QT":
            if l == "Q":
                x1, y1 = base_x + num(), base_y + num()
            else:
                x1, y1 = (2 * x - ultimo_control[0], 2 * y - ultimo_control[1]) if ultimo_control else (x, y)
            x, y = base_x + num(), base_y + num()
            salida.append(("Q", x1, y1, x, y))
            ultimo_control = (x1, y1)
    return salida


def arco_a_curvas(x1, y1, rx, ry, giro, grande, barrido, x2, y2):
    """Convierte un arco SVG en curvas C (cuartos de vuelta o menos), como dice la norma SVG."""
    if (x1, y1) == (x2, y2):
        return []
    if rx == 0 or ry == 0:
        return [("L", x2, y2)]
    rx, ry = abs(rx), abs(ry)
    fi = math.radians(giro)
    cos_f, sin_f = math.cos(fi), math.sin(fi)
    dx, dy = (x1 - x2) / 2, (y1 - y2) / 2
    xp, yp = cos_f * dx + sin_f * dy, -sin_f * dx + cos_f * dy
    escala = (xp * xp) / (rx * rx) + (yp * yp) / (ry * ry)
    if escala > 1:
        rx, ry = rx * math.sqrt(escala), ry * math.sqrt(escala)
    num_ = rx * rx * ry * ry - rx * rx * yp * yp - ry * ry * xp * xp
    den = rx * rx * yp * yp + ry * ry * xp * xp
    factor = math.sqrt(max(0.0, num_ / den)) * (-1 if grande == barrido else 1)
    cxp, cyp = factor * rx * yp / ry, -factor * ry * xp / rx
    cx = cos_f * cxp - sin_f * cyp + (x1 + x2) / 2
    cy = sin_f * cxp + cos_f * cyp + (y1 + y2) / 2

    def angulo(ux, uy, vx, vy):
        return math.atan2(ux * vy - uy * vx, ux * vx + uy * vy)

    t1 = angulo(1, 0, (xp - cxp) / rx, (yp - cyp) / ry)
    dt = angulo((xp - cxp) / rx, (yp - cyp) / ry, (-xp - cxp) / rx, (-yp - cyp) / ry)
    if not barrido and dt > 0:
        dt -= 2 * math.pi
    elif barrido and dt < 0:
        dt += 2 * math.pi
    pasos = max(1, math.ceil(abs(dt) / (math.pi / 2)))
    paso = dt / pasos
    k = 4 / 3 * math.tan(paso / 4)
    curvas = []

    def punto(t):
        return (cx + rx * math.cos(t) * cos_f - ry * math.sin(t) * sin_f,
                cy + rx * math.cos(t) * sin_f + ry * math.sin(t) * cos_f)

    def derivada(t):
        return (-rx * math.sin(t) * cos_f - ry * math.cos(t) * sin_f,
                -rx * math.sin(t) * sin_f + ry * math.cos(t) * cos_f)

    t = t1
    for _ in range(pasos):
        p0, p3 = punto(t), punto(t + paso)
        d0, d3 = derivada(t), derivada(t + paso)
        curvas.append(("C", p0[0] + k * d0[0], p0[1] + k * d0[1], p3[0] - k * d3[0], p3[1] - k * d3[1], p3[0], p3[1]))
        t += paso
    curvas[-1] = curvas[-1][:5] + (x2, y2)
    return curvas


def aplicar(m, comandos):
    a, b, c, d, e, f = m
    nuevos = []
    for cmd in comandos:
        puntos = cmd[1:]
        nuevos.append((cmd[0],) + tuple(
            v for k in range(0, len(puntos), 2)
            for v in (a * puntos[k] + c * puntos[k + 1] + e, b * puntos[k] + d * puntos[k + 1] + f)
        ))
    return nuevos


def partes_planas(svg: str):
    """Lee un SVG cualquiera (sin arcos ni recortes) y devuelve partes con coordenadas absolutas."""
    raiz = ET.fromstring(re.sub(r"<!DOCTYPE[^>]*>", "", svg))
    clases, degradados = {}, {}
    for estilo in raiz.iter(f"{SVG}style"):
        for nombres, cuerpo in re.findall(r"([^{}]+)\{([^}]*)\}", estilo.text or ""):
            for nombre in re.findall(r"\.([\w-]+)", nombres):
                clases.setdefault(nombre, {}).update(leer_estilo(cuerpo))
    for etiqueta in ("linearGradient", "radialGradient"):
        for g in raiz.iter(f"{SVG}{etiqueta}"):
            paradas = [leer_estilo(p.get("style", "")).get("stop-color") or p.get("stop-color") for p in g.iter(f"{SVG}stop")]
            if paradas and paradas[0]:
                degradados[g.get("id")] = paradas[0]
    partes = []

    def propiedad(nodo, nombre):
        estilo = {}
        for clase in (nodo.get("class") or "").split():
            estilo.update(clases.get(clase, {}))
        estilo.update(leer_estilo(nodo.get("style", "")))
        return estilo.get(nombre) or nodo.get(nombre)

    def recorrer(nodo, m, relleno, regla):
        etiqueta = nodo.tag.replace(SVG, "")
        if etiqueta in ("defs", "clipPath", "mask", "symbol", "metadata", "title", "desc", "image", "text", "style"):
            return
        if propiedad(nodo, "display") == "none":
            return
        m = multiplicar(m, matriz_de(nodo.get("transform")))
        relleno = propiedad(nodo, "fill") or relleno
        regla = propiedad(nodo, "fill-rule") or regla
        comandos = None
        if etiqueta == "path":
            comandos = comandos_absolutos(nodo.get("d", ""))
        elif etiqueta in ("polygon", "polyline"):
            n = [float(v) for v in re.findall(r"[-+]?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?", nodo.get("points", ""))]
            comandos = [("M", n[0], n[1])] + [("L", n[k], n[k + 1]) for k in range(2, len(n), 2)] + [("Z",)]
        elif etiqueta == "rect":
            x, y = float(nodo.get("x", 0)), float(nodo.get("y", 0))
            w, h = float(nodo.get("width")), float(nodo.get("height"))
            comandos = [("M", x, y), ("L", x + w, y), ("L", x + w, y + h), ("L", x, y + h), ("Z",)]
        if comandos:
            color = relleno.strip()
            if color.startswith("url("):
                color = degradados.get(re.search(r"#([^)]+)", color).group(1), "none")
            if color != "none":
                partes.append((aplicar(m, comandos), color_hex(color), regla == "evenodd"))
        for hijo in nodo:
            recorrer(hijo, m, relleno, regla)

    recorrer(raiz, (1.0, 0.0, 0.0, 1.0, 0.0, 0.0), "#000000", "nonzero")
    xs = [c[k] for p in partes for c in p[0] for k in range(1, len(c), 2)]
    ys = [c[k] for p in partes for c in p[0] for k in range(2, len(c), 2)]
    min_x, min_y = min(xs), min(ys)
    salida = [(trazo_texto(cmds), color, par) for cmds, color, par in partes]
    return salida, max(xs) - min_x, max(ys) - min_y, -min_x, -min_y


def color_hex(color: str) -> str:
    rgb = re.fullmatch(r"rgb\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*\)", color.strip())
    if rgb:
        return "".join(f"{int(v):02X}" for v in rgb.groups())
    color = color.strip().lstrip("#")
    if len(color) == 3:
        color = "".join(ch * 2 for ch in color)
    if not re.fullmatch(r"[0-9a-fA-F]{6}", color):
        nombres = {"black": "000000", "white": "FFFFFF", "red": "FF0000", "blue": "0000FF"}
        color = nombres.get(color.lower(), "000000")
    return color.upper()


def trazo_texto(comandos) -> str:
    def n(v):
        texto = f"{v:.2f}".rstrip("0").rstrip(".")
        return "0" if texto in ("-0", "") else texto
    return "".join(c[0] + " ".join(n(v) for v in c[1:]) for c in comandos)


def bajar_commons(archivo: str) -> str:
    nombre = archivo.replace(" ", "_")
    h = hashlib.md5(nombre.encode("utf-8")).hexdigest()
    url = f"https://upload.wikimedia.org/wikipedia/commons/{h[0]}/{h[:2]}/{urllib.parse.quote(nombre)}"
    for intento in range(4):
        peticion = urllib.request.Request(url, headers={"User-Agent": "iconos-marca (logos para una app)"})
        try:
            with urllib.request.urlopen(peticion, timeout=30) as r:
                return leer_svg_texto(r.read())
        except Exception:
            time.sleep(5 * (intento + 1))
    raise IOError(f"Wikimedia no entregó {archivo}")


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
        # Se aplana para recortar el espacio vacío del cuadro de 24x24 (Samsung es una línea delgada).
        partes, ancho, alto, mx, my = partes_planas(svg)
        color = icono["hex"].upper()
        lineas.append(linea_logo(nombre, titulo, [(t, color, par) for t, _, par in partes], ancho, alto, mx, my))
        print(f"{nombre}: {titulo} #{icono['hex']}")
    for nombre, carpeta in THESVG.items():
        try:
            partes, ancho, alto, mx, my = partes_thesvg(bajar(f"{BASE_THESVG}/{carpeta}/default.svg"))
        except Exception as error:
            print(f"theSVG: no se pudo leer {carpeta} ({error}); se salta", file=sys.stderr)
            continue
        lineas.append(linea_logo(nombre, nombre, [(t, c, par) for t, c, par, _ in partes], ancho, alto, mx, my))
        print(f"{nombre}: theSVG {carpeta}, {len(partes)} partes")
    planos = {}
    for nombre, archivo in COMMONS.items():
        try:
            if archivo not in planos:
                planos[archivo] = (nombre,) + partes_planas(bajar_commons(archivo))
                time.sleep(2)
            titulo, partes, ancho, alto, mx, my = planos[archivo]
        except Exception as error:
            print(f"Commons: no se pudo leer {archivo} ({error}); se salta", file=sys.stderr)
            continue
        lineas.append(linea_logo(nombre, titulo, partes, ancho, alto, mx, my))
        print(f"{nombre}: Commons {archivo}, {len(partes)} partes")
    for nombre, archivo in LOCALES.items():
        partes, ancho, alto, mx, my = partes_planas((CARPETA_LOCALES / archivo).read_text(encoding="utf-8"))
        lineas.append(linea_logo(nombre, nombre, partes, ancho, alto, mx, my))
        print(f"{nombre}: herramientas/logos/{archivo}, {len(partes)} partes")
    SALIDA.write_text(PLANTILLA.replace("@LOGOS@", "\n".join(lineas)), encoding="utf-8")
    print(f"Listo: {len(lineas)} logos en {SALIDA}")


PLANTILLA = '''package com.empenos.app.ui.tema

// Archivo generado por herramientas/iconos_marca.py: no editar a mano.
// Logos de Simple Icons (https://simpleicons.org, CC0), theSVG (https://github.com/glincker/thesvg, MIT)
// y Wikimedia Commons (https://commons.wikimedia.org, dominio público).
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
