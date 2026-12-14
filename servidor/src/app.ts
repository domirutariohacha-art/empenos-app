import http from "node:http";
import { validarImei } from "./imei.ts";
import type { ProveedorImei } from "./proveedor.ts";
import type { IdentificadorArticulo, TipoArticulo } from "./identificador.ts";

const RUTA = "/imei/consulta";
const TAMANO_MAXIMO = 1_024;
const RUTA_FOTO = "/articulo/identificar";
const TAMANO_MAXIMO_FOTO = 1_500_000; // la app manda la foto reducida (unos 100-300 KB)
const TIPOS: TipoArticulo[] = ["CELULAR", "MOTO", "BICICLETA"];

/**
 * Servidor HTTP:
 * - POST /imei/consulta { "imei": "..." } → { "estado": "..." }
 * - POST /articulo/identificar { "imagen": base64 JPEG, "tipo": "CELULAR" } → { "marca": "...", "modelo": "..." }
 *   (si no hay IA configurada responde 503 y la app sigue sin ella)
 */
export function crearServidor(proveedor: ProveedorImei, identificador: IdentificadorArticulo | null = null): http.Server {
  return http.createServer(async (req, res) => {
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
