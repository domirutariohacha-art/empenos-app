package com.empenos.app.ui.registro

import android.net.Uri
import com.empenos.app.domain.ModeloTac
import com.empenos.app.domain.marcaDelCatalogo
import org.json.JSONObject

/** Lo que la app alcanza a leer de la página de imei.info: el título, los encabezados y las parejas etiqueta-valor. */
data class FichaCruda(
    val titulo: String = "",
    val encabezados: List<String> = emptyList(),
    val pares: Map<String, String> = emptyMap(),
    /** Filas de "Información básica": etiqueta y valor tal como salen. */
    val especificaciones: List<Pair<String, String>> = emptyList(),
    /** Dirección de la imagen del modelo en la página. */
    val imagen: String = "",
    /** La imagen ya descargada por la página (JPEG, PNG...), o null mientras no llega. */
    val imagenDatos: ByteArray? = null,
)

/**
 * Ficha del teléfono en imei.info a partir del IMEI. La página tiene una verificación contra robots:
 * la pasa la persona dentro de la app, nunca la app. Cuando la ficha aparece, se lee la marca y el modelo
 * y se ofrecen para llenar el formulario; la persona decide si los usa.
 */
object ImeiInfo {
    const val FUENTE = "imei.info"

    fun direccion(imei: String): String = "https://www.imei.info/es/?imei=" + imei.filter(Char::isDigit).take(15)

    /** Solo se navega en imei.info y en la verificación de seguridad que usa la página. */
    fun esDeLaPagina(url: String): Boolean {
        val host = runCatching { Uri.parse(url).host }.getOrNull()
            ?: url.substringAfter("://").substringBefore('/')
        return host == "imei.info" || host.endsWith(".imei.info") || host == "challenges.cloudflare.com"
    }

    /** JavaScript que junta lo necesario de la página; devuelve un objeto que llega como JSON. */
    val GUION_LEER = """
        (function() {
          function limpio(t) { return (t || '').replace(/\s+/g, ' ').trim(); }
          var og = document.querySelector('meta[property="og:title"]');
          var encabezados = [];
          document.querySelectorAll('h1, h2').forEach(function(h) {
            var t = limpio(h.innerText); if (t && t.length < 80) encabezados.push(t);
          });
          if (og) encabezados.push(limpio(og.content));
          var pares = [];
          var etiquetas = /^(marca|modelo|brand|model|fabricante|manufacturer)\s*:?$/i;
          document.querySelectorAll('body *').forEach(function(el) {
            if (el.children.length > 0) return;
            var t = limpio(el.innerText);
            if (!etiquetas.test(t)) return;
            var valor = el.nextElementSibling || (el.parentElement && el.parentElement.nextElementSibling);
            if (valor) { var v = limpio(valor.innerText); if (v && v.length < 60) pares.push([t, v]); }
          });
          // "Información básica": cada fila es un div con la etiqueta y el valor; un chulo vale "Sí".
          var especificaciones = [];
          var titulo = Array.prototype.find.call(document.querySelectorAll('h1,h2,h3,h4,p,span,div'), function(e) {
            return e.children.length === 0 && /^informaci[oó]n b[aá]sica$/i.test(limpio(e.innerText));
          });
          var tarjeta = titulo;
          for (var i = 0; tarjeta && i < 6 && tarjeta.querySelectorAll('svg').length < 2; i++) tarjeta = tarjeta.parentElement;
          if (tarjeta) {
            tarjeta.querySelectorAll('div').forEach(function(fila) {
              if (fila.children.length !== 2) return;
              var etiqueta = fila.children[0], valor = fila.children[1];
              if (etiqueta.tagName !== 'DIV' || valor.tagName !== 'DIV') return;
              if (etiqueta.querySelectorAll('div').length > 0 || !etiqueta.querySelector('p')) return;
              var nombre = limpio(etiqueta.innerText);
              if (!nombre || nombre.length > 40) return;
              var texto = limpio(Array.prototype.map.call(valor.querySelectorAll('p'), function(p) { return p.innerText; }).join(' '));
              var iconos = Array.prototype.map.call(valor.querySelectorAll('svg'), function(s) {
                var id = s.getAttribute('data-testid') || '';
                return /done|check/i.test(id) ? 'Sí' : (/close|clear/i.test(id) ? 'No' : '');
              }).filter(function(x) { return x; });
              if (iconos.length) texto = iconos.join(' / ');
              especificaciones.push([nombre, texto]);
            });
          }
          // Imagen del modelo: se descarga desde la misma página (con sus cookies) y queda en window
          // para la siguiente lectura. Solo imágenes pequeñas.
          var foto = document.querySelector('img[alt="phone image"]') ||
            Array.prototype.find.call(document.images, function(i) { return /gsm-cache/.test(i.currentSrc || i.src); });
          var imagen = foto ? (foto.currentSrc || foto.src) : '';
          if (imagen && !window.__empenosImagenPedida) {
            window.__empenosImagenPedida = true;
            var original = imagen;
            try { var u = new URL(imagen); if (u.searchParams.get('url')) original = u.searchParams.get('url'); } catch (e) {}
            fetch(original).then(function(r) { return r.blob(); }).then(function(b) {
              if (b.size > 2000000 || !/^image\//.test(b.type)) return;
              var lector = new FileReader();
              lector.onload = function() { window.__empenosImagen = lector.result; };
              lector.readAsDataURL(b);
            }).catch(function() {});
          }
          return { titulo: limpio(document.title), encabezados: encabezados, pares: pares,
                   especificaciones: especificaciones, imagen: imagen, imagenDatos: window.__empenosImagen || null };
        })();
    """.trimIndent()

    fun datosDeJson(json: String): FichaCruda = runCatching {
        val o = JSONObject(json)
        val encabezados = o.optJSONArray("encabezados")?.let { a -> List(a.length()) { a.optString(it) } }.orEmpty()
        val pares = o.optJSONArray("pares")?.let { a ->
            (0 until a.length()).mapNotNull { i ->
                a.optJSONArray(i)?.takeIf { it.length() == 2 }?.let { it.optString(0) to it.optString(1) }
            }.toMap()
        }.orEmpty()
        val especificaciones = o.optJSONArray("especificaciones")?.let { a ->
            (0 until a.length()).mapNotNull { i ->
                a.optJSONArray(i)?.takeIf { it.length() == 2 }?.let { it.optString(0) to it.optString(1) }
            }
        }.orEmpty()
        val imagenDatos = o.optString("imagenDatos").takeIf { it.startsWith("data:image/") }?.let { datos ->
            runCatching { java.util.Base64.getDecoder().decode(datos.substringAfter("base64,")) }.getOrNull()
        }
        FichaCruda(o.optString("titulo"), encabezados, pares, especificaciones, o.optString("imagen"), imagenDatos)
    }.getOrDefault(FichaCruda())

    /** Marca y modelo de la ficha, o null si todavía no se ve (por ejemplo, durante la verificación). */
    fun leerFicha(ficha: FichaCruda): ModeloTac? {
        fun valor(vararg nombres: String) = ficha.pares.entries.firstOrNull { (etiqueta, _) ->
            etiqueta.trimEnd(':', ' ').lowercase() in nombres
        }?.value?.trim()
        val marca = valor("marca", "brand", "fabricante", "manufacturer")
        val modelo = valor("modelo", "model")
        if (!marca.isNullOrBlank() && !modelo.isNullOrBlank()) {
            return ModeloTac(nombreMarca(marca), quitarMarca(modelo, marca), FUENTE)
        }
        // imei.info pone "MARCA / códigos" en un subtítulo, el modelo en el título grande
        // y el nombre completo en el título de la página: "Detalles del IMEI: <imei> MARCA Modelo - IMEI.info".
        val marcaPagina = ficha.encabezados.firstOrNull { it.contains(" / ") }?.substringBefore(" / ")?.trim()
        val enTitulo = ficha.titulo.substringAfter(Regex("\\d{14,17}").find(ficha.titulo)?.value ?: "\u0000", "")
            .replace(Regex("(?i)\\s*[-|–]\\s*imei\\.info.*$"), "").trim()
        if (!marcaPagina.isNullOrBlank()) {
            if (enTitulo.lowercase().startsWith(marcaPagina.lowercase() + " ")) {
                return ModeloTac(nombreMarca(marcaPagina), enTitulo.substring(marcaPagina.length).trim(), FUENTE)
            }
            ficha.encabezados.firstOrNull { !it.contains("/") && it.any(Char::isLetter) }?.let { grande ->
                return ModeloTac(nombreMarca(marcaPagina), quitarMarca(grande, marcaPagina), FUENTE)
            }
        }
        // Si no, un encabezado o el título que empiece por una marca conocida.
        return (listOf(enTitulo) + ficha.encabezados + ficha.titulo).firstNotNullOfOrNull { desdeTexto(it) }
    }

    /** Las características que sirven, con los espacios y números arreglados. Los colores se dejan:
     *  son los que vende la marca, no el color de este teléfono. */
    fun leerEspecificaciones(ficha: FichaCruda): List<Pair<String, String>> =
        ficha.especificaciones.mapNotNull { (etiqueta, valor) ->
            val nombre = etiqueta.replace(Regex("\\s+"), " ").replace(Regex("\\s+x$"), "").trim().trimEnd(':', ' ')
            if (nombre.isEmpty() || nombre.lowercase().startsWith("colores")) return@mapNotNull null
            val limpio = valor.replace(Regex("\\s+"), " ")
                .replace(" ,", ",")
                .replace(Regex("(\\d+)\\.0\\b"), "$1")
                .replace(Regex("\\s*/\\s*px\\b"), "")
                .replace(Regex("\\bx( x)+\\b"), "x")
                .trim()
            if (limpio.isEmpty() || limpio == "/") null else nombre to limpio
        }.distinctBy { it.first }

    /** Dirección original de la imagen del modelo (sin el redimensionado de la página), solo si es de imei.info. */
    fun direccionImagen(ficha: FichaCruda): String? {
        val dada = ficha.imagen.trim().ifEmpty { return null }
        val original = runCatching { Uri.parse(dada).getQueryParameter("url") }.getOrNull()?.takeIf { it.isNotBlank() } ?: dada
        val uri = runCatching { Uri.parse(original) }.getOrNull() ?: return null
        val host = uri.host ?: return null
        return if (uri.scheme == "https" && (host == "imei.info" || host.endsWith(".imei.info"))) original else null
    }

    private fun desdeTexto(texto: String): ModeloTac? {
        val limpio = texto
            .replace(Regex("(?i)imei\\.info"), " ")
            .replace(Regex("\\d{14,17}"), " ")
            .replace(Regex("[|–—]"), " ")
            .replace(Regex("\\s-\\s"), " ")
            .replace(Regex("\\s+"), " ")
            .trim(' ', '-')
        val primera = limpio.substringBefore(' ')
        val marca = marcaDelCatalogo(primera, RegistroViewModel.TIPO_CELULAR) ?: return null
        val modelo = limpio.substringAfter(' ', "").trim()
        return if (modelo.isBlank() || modelo.startsWith("/")) null else ModeloTac(marca, modelo, FUENTE)
    }

    private fun nombreMarca(marca: String): String =
        marcaDelCatalogo(marca, RegistroViewModel.TIPO_CELULAR)
            ?: marca.lowercase().split(' ').joinToString(" ") { p -> p.replaceFirstChar { it.uppercase() } }

    /** Algunas fichas repiten la marca en el modelo ("TECNO Camon 40"); se deja solo el modelo. */
    private fun quitarMarca(modelo: String, marca: String): String {
        val m = modelo.trim()
        return if (m.lowercase().startsWith(marca.lowercase() + " ")) m.substring(marca.length).trim() else m
    }
}
