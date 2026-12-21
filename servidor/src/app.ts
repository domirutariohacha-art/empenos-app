import http from "node:http";
import { validarImei } from "./imei.ts";
import type { ProveedorImei } from "./proveedor.ts";
import type { IdentificadorArticulo, TipoArticulo } from "./identificador.ts";
import type { FuenteFichas } from "./gsmarena.ts";
import type { Respondedor } from "./preguntas.ts";
import { ContadorDiario, SIN_CANDADO, claveCorrecta, type Seguridad } from "./seguridad.ts";
import type { FuenteVersiones } from "./versiones.ts";
import { NOMBRE_LOGO, TAMANO_MAXIMO_LOGO, esPng, type FuenteLogos } from "./logos.ts";
import { atenderCopias, type Copias } from "./copias.ts";

export type { Seguridad };

const RUTA = "/imei/consulta";
const TAMANO_MAXIMO = 1_024;
const RUTA_FOTO = "/articulo/identificar";
const TAMANO_MAXIMO_FOTO = 1_500_000; // la app manda la foto reducida (unos 100-300 KB)
const TIPOS: TipoArticulo[] = ["CELULAR", "MOTO", "BICICLETA"];
const RUTA_PREGUNTA = "/telefono/preguntar";
const TAMANO_MAXIMO_PREGUNTA = 4_096;
const RUTA_VERSION = "/app/version";
const RUTA_LOGOS = "/logos";
const RUTA_COPIAS = "/copias";

/** Para preguntar sobre un teléfono: de dónde sale la ficha y quién responde. */
export interface Preguntas {
  fuente: FuenteFichas | null;
  respondedor: Respondedor | null;
}

/**
 * Servidor HTTP:
 * - POST /imei/consulta { "imei": "..." } → { "estado": "..." }
 * - POST /articulo/identificar { "imagen": base64 JPEG, "tipo": "CELULAR" } → { "marca": "...", "modelo": "..." }
 *   (si no hay IA configurada responde 503 y la app sigue sin ella)
 * - POST /telefono/preguntar { "marca", "modelo", "pregunta" } → { "respuesta", "fuente": { titulo, url, sitio } }
 *   (la ficha sale de GSMArena por TollBit; sin TOLLBIT_CLAVE o sin IA responde 503)
 * - GET /app/version → { versionCode, versionName, sha256, tamano, notas, url } para que la app se actualice sola
 * - GET /logos → { logos: [{ nombre, version, url }] }; PUT /logos/<nombre>.png (el PNG); DELETE /logos/<nombre>.png
 *   (logos de marcas que comparten todos los teléfonos)
 * - /copias/... copias de seguridad cifradas de cada teléfono (ver copias.ts)
 */
export function crearServidor(
  proveedor: ProveedorImei,
  identificador: IdentificadorArticulo | null = null,
  preguntas: Preguntas = { fuente: null, respondedor: null },
  seguridad: Seguridad = SIN_CANDADO,
  versiones: FuenteVersiones | null = null,
  logos: FuenteLogos | null = null,
  copias: Copias | null = null,
): http.Server {
  const contador = new ContadorDiario(seguridad.limiteDia);
  return http.createServer(async (req, res) => {
    // Para que el hospedaje sepa que el servidor está vivo. No dice nada más.
    if (req.method === "GET" && req.url === "/") {
      return enviar(res, 200, { ok: true });
    }
    if (!claveCorrecta(seguridad.claveApp, req.headers["x-clave-app"])) {
      req.resume();
      return enviar(res, 401, { error: "Esta app no está autorizada en el servidor" });
    }
    const pagada = req.method === "POST" && (req.url === RUTA_PREGUNTA || req.url === RUTA_FOTO);
    if (pagada && !contador.tomar()) {
      req.resume();
      return enviar(res, 429, { error: "Se alcanzó el límite de hoy en el servidor. Intenta mañana." });
    }
    if (req.method === "GET" && req.url === RUTA_VERSION) {
      return darVersion(res, versiones);
    }
    if (req.url === RUTA_LOGOS || req.url?.startsWith(RUTA_LOGOS + "/")) {
      return atenderLogos(req, res, logos);
    }
    if (req.url === RUTA_COPIAS || req.url?.startsWith(RUTA_COPIAS + "/")) {
      return atenderCopias(req, res, copias);
    }
    if (req.method === "POST" && req.url === RUTA_PREGUNTA) {
      return preguntarTelefono(req, res, preguntas);
    }
    if (req.method === "POST" && req.url === RUTA_FOTO) {
      return identificarArticulo(req, res, identificador);
    }
    if (req.method !== "POST" || req.url !== RUTA) {
      return enviar(res, 404, { error: "No encontrado" });
    }

    let cuerpo: unknown;
    try {
      cuerpo = JSON.parse(await leerCuerpo(req, TAMANO_MAXIMO));
    } catch {
      return enviar(res, 400, { error: "El cuerpo debe ser JSON válido" });
    }

    const imeiTexto = typeof cuerpo === "object" && cuerpo !== null && "imei" in cuerpo ? (cuerpo as { imei: unknown }).imei : undefined;
    if (typeof imeiTexto !== "string") {
      return enviar(res, 400, { error: "Falta el campo imei" });
    }

    const validado = validarImei(imeiTexto);
    if (!validado.valido) {
      return enviar(res, 400, { error: validado.motivo });
    }

    try {
      const estado = await proveedor.consultar(validado.imei);
      return enviar(res, 200, { estado });
    } catch {
      // No devolvemos el detalle del error: puede incluir datos del proveedor o de la clave.
      return enviar(res, 502, { error: "No se pudo consultar el proveedor" });
    }
  });
}

async function identificarArticulo(
  req: http.IncomingMessage,
  res: http.ServerResponse,
  identificador: IdentificadorArticulo | null,
): Promise<void> {
  if (!identificador) {
    req.resume();
    return enviar(res, 503, { error: "La lectura de fotos no está activada en el servidor" });
  }

  let cuerpo: { imagen?: unknown; tipo?: unknown };
  try {
    cuerpo = JSON.parse(await leerCuerpo(req, TAMANO_MAXIMO_FOTO)) as typeof cuerpo;
  } catch {
    return enviar(res, 400, { error: "El cuerpo debe ser JSON válido y no pasar de 1,5 MB" });
  }

  const tipo = cuerpo?.tipo;
  if (typeof tipo !== "string" || !TIPOS.includes(tipo as TipoArticulo)) {
    return enviar(res, 400, { error: "Tipo de artículo no válido" });
  }
  const imagen = cuerpo.imagen;
  if (typeof imagen !== "string" || imagen.length < 100 || !/^[A-Za-z0-9+/]+={0,2}$/.test(imagen)) {
    return enviar(res, 400, { error: "La imagen debe venir en base64" });
  }

  try {
    const articulo = await identificador.identificar(imagen, tipo as TipoArticulo);
    return enviar(res, 200, articulo);
  } catch (e) {
    // A la app no le llega el detalle. En la consola solo el mensaje propio (código HTTP), nunca la clave.
    console.error(`Lectura de foto falló: ${e instanceof Error ? e.message : "error desconocido"}`);
    return enviar(res, 502, { error: "No se pudo leer la foto" });
  }
}

async function preguntarTelefono(req: http.IncomingMessage, res: http.ServerResponse, { fuente, respondedor }: Preguntas): Promise<void> {
  if (!fuente || !respondedor) {
    req.resume();
    return enviar(res, 503, { error: "Las preguntas sobre teléfonos no están activadas en el servidor" });
  }

  let cuerpo: { marca?: unknown; modelo?: unknown; pregunta?: unknown };
  try {
    cuerpo = JSON.parse(await leerCuerpo(req, TAMANO_MAXIMO_PREGUNTA)) as typeof cuerpo;
  } catch {
    return enviar(res, 400, { error: "El cuerpo debe ser JSON válido" });
  }
  const texto = (valor: unknown, maximo: number) =>
    typeof valor === "string" && valor.trim() && valor.trim().length <= maximo ? valor.trim().replace(/\s+/g, " ") : null;
  const marca = texto(cuerpo?.marca, 40);
  const modelo = texto(cuerpo?.modelo, 60);
  if (!marca || !modelo) return enviar(res, 400, { error: "Falta la marca o el modelo del teléfono" });
  const pregunta = texto(cuerpo.pregunta, 500);
  if (!pregunta) return enviar(res, 400, { error: "Escribe una pregunta de hasta 500 letras" });

  let ficha;
  try {
    ficha = await fuente.buscar(marca, modelo);
  } catch (e) {
    console.error(`Consulta a GSMArena falló: ${e instanceof Error ? e.message : "error desconocido"}`);
    return enviar(res, 502, { error: "No se pudo consultar GSMArena" });
  }
  if (!ficha) return enviar(res, 404, { error: "GSMArena no tiene la ficha de ese modelo. Revisa la marca y el modelo." });
  console.log(`Ficha pagada en GSMArena: ${ficha.url}`);

  try {
    const respuesta = await respondedor.responder(pregunta, ficha);
    return enviar(res, 200, { respuesta, fuente: { titulo: ficha.titulo, url: ficha.url, sitio: "GSMArena" } });
  } catch (e) {
    console.error(`Respuesta de la IA falló: ${e instanceof Error ? e.message : "error desconocido"}`);
    return enviar(res, 502, { error: "La IA no pudo responder" });
  }
}

async function darVersion(res: http.ServerResponse, versiones: FuenteVersiones | null): Promise<void> {
  if (!versiones) return enviar(res, 503, { error: "Las actualizaciones no están activadas en el servidor" });
  try {
    const v = await versiones.ultima();
    if (!v) return enviar(res, 404, { error: "Todavía no hay versiones publicadas" });
    const url = await versiones.enlace(v.archivo);
    return enviar(res, 200, {
      versionCode: v.versionCode,
      versionName: v.versionName,
      sha256: v.sha256,
      tamano: v.tamano,
      notas: v.notas,
      url,
    });
  } catch (e) {
    console.error(`Buscar la versión falló: ${e instanceof Error ? e.message : "error desconocido"}`);
    return enviar(res, 502, { error: "No se pudo revisar si hay versión nueva" });
  }
}

async function atenderLogos(req: http.IncomingMessage, res: http.ServerResponse, logos: FuenteLogos | null): Promise<void> {
  if (!logos) {
    req.resume();
    return enviar(res, 503, { error: "Los logos compartidos no están activados en el servidor" });
  }
  const url = req.url ?? "";
  try {
    if (url === RUTA_LOGOS) {
      if (req.method !== "GET") return enviar(res, 404, { error: "No encontrado" });
      const guardados = await logos.listar();
      const enlaces = await logos.enlaces(guardados.map((l) => l.nombre));
      return enviar(res, 200, { logos: guardados.map((l, i) => ({ nombre: l.nombre, version: l.version, url: enlaces[i] })) });
    }
    const nombre = url.slice(RUTA_LOGOS.length + 1);
    if (!NOMBRE_LOGO.test(nombre)) {
      req.resume();
      return enviar(res, 400, { error: "Nombre de logo no válido" });
    }
    if (req.method === "DELETE") {
      req.resume();
      await logos.borrar(nombre);
      return enviar(res, 200, { ok: true });
    }
    if (req.method !== "PUT") {
      req.resume();
      return enviar(res, 404, { error: "No encontrado" });
    }
    let png: Buffer;
    try {
      png = await leerBytes(req, TAMANO_MAXIMO_LOGO);
    } catch {
      return enviar(res, 413, { error: "El logo pesa demasiado" });
    }
    if (!esPng(png)) return enviar(res, 400, { error: "El logo debe ser una imagen PNG" });
    await logos.subir(nombre, png);
    return enviar(res, 200, { ok: true });
  } catch (e) {
    console.error(`Logos: ${e instanceof Error ? e.message : "error desconocido"}`);
    return enviar(res, 502, { error: "No se pudieron guardar o leer los logos" });
  }
}

function leerBytes(req: http.IncomingMessage, tamanoMaximo: number): Promise<Buffer> {
  return new Promise((resolver, rechazar) => {
    const trozos: Buffer[] = [];
    let tamano = 0;
    let pasado = false;
    req.on("data", (trozo: Buffer) => {
      if (pasado) return;
      tamano += trozo.length;
      if (tamano > tamanoMaximo) {
        pasado = true;
        trozos.length = 0;
        return; // se sigue leyendo sin guardar, para poder responder 413
      }
      trozos.push(trozo);
    });
    req.on("end", () => (pasado ? rechazar(new Error("Logo demasiado grande")) : resolver(Buffer.concat(trozos))));
    req.on("error", rechazar);
  });
}

function leerCuerpo(req: http.IncomingMessage, tamanoMaximo: number): Promise<string> {
  return new Promise((resolver, rechazar) => {
    let datos = "";
    let tamano = 0;
    req.on("data", (trozo: Buffer) => {
      tamano += trozo.length;
      if (tamano > tamanoMaximo) {
        rechazar(new Error("Cuerpo demasiado grande"));
        req.destroy();
        return;
      }
      datos += trozo.toString("utf8");
    });
    req.on("end", () => resolver(datos));
    req.on("error", rechazar);
  });
}

function enviar(res: http.ServerResponse, codigo: number, cuerpo: unknown): void {
  const texto = JSON.stringify(cuerpo);
  res.writeHead(codigo, {
    "Content-Type": "application/json; charset=utf-8",
    "Content-Length": Buffer.byteLength(texto),
  });
  res.end(texto);
}
