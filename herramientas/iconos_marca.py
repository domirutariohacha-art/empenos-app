"""
Genera app/src/main/java/com/empenos/app/ui/tema/IconosMarca.kt con los logos de Simple Icons
(https://simpleicons.org, licencia CC0) de las marcas de la lista.

Uso, desde la carpeta del proyecto:
    python herramientas/iconos_marca.py

Para agregar una marca: ponerla en MARCAS (nombre como lo escribe la app -> nombre en Simple Icons)
y volver a correr el script. Si Simple Icons no la tiene, el script avisa y la salta.
"""
import json
import re
import sys
import unicodedata
import urllib.request
from pathlib import Path

BASE = "https://raw.githubusercontent.com/simple-icons/simple-icons/develop"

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

SALIDA = Path("app/src/main/java/com/empenos/app/ui/tema/IconosMarca.kt")


def bajar(url: str) -> str:
    with urllib.request.urlopen(url, timeout=30) as r:
        return r.read().decode("utf-8")


def slug(titulo: str) -> str:
    """Misma regla de Simple Icons para el nombre del archivo."""
    t = titulo.lower().replace("+", "plus").replace(".", "dot").replace("&", "and")
    t = unicodedata.normalize("NFD", t)
    return re.sub(r"[^a-z0-9]", "", t)


def clave(texto: str) -> str:
    t = unicodedata.normalize("NFD", texto.strip().lower())
    return re.sub(r"[^a-z0-9]", "", t)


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
        lineas.append(f'        "{clave(nombre)}" to LogoMarca("{titulo}", 0xFF{icono["hex"]}.toInt(), "{trazo}"),')
        print(f"{nombre}: {titulo} #{icono['hex']}")
    SALIDA.write_text(PLANTILLA.replace("@LOGOS@", "\n".join(lineas)), encoding="utf-8")
    print(f"Listo: {len(lineas)} logos en {SALIDA}")


PLANTILLA = '''package com.empenos.app.ui.tema

// Archivo generado por herramientas/iconos_marca.py: no editar a mano.
// Logos de Simple Icons (https://simpleicons.org), licencia CC0. Las marcas son de sus dueños.

/** Logo de una marca: nombre en Simple Icons, color oficial (ARGB) y trazo SVG de 24x24. */
data class LogoMarca(val titulo: String, val color: Int, val trazo: String)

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
