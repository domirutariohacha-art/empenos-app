import http from "node:http";
import { validarImei } from "./imei.ts";
import type { ProveedorImei } from "./proveedor.ts";

const RUTA = "/imei/consulta";
const TAMANO_MAXIMO = 1_024;

/** Servidor HTTP con un único endpoint: POST /imei/consulta { "imei": "..." } → { "estado": "..." }. */
export function crearServidor(proveedor: ProveedorImei): http.Server {
  return http.createServer(async (req, res) => {
    if (req.method !== "POST" || req.url !== RUTA) {
      return enviar(res, 404, { error: "No encontrado" });
    }

    let cuerpo: unknown;
    try {
      cuerpo = JSON.parse(await leerCuerpo(req));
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

function leerCuerpo(req: http.IncomingMessage): Promise<string> {
  return new Promise((resolver, rechazar) => {
    let datos = "";
    let tamano = 0;
    req.on("data", (trozo: Buffer) => {
      tamano += trozo.length;
      if (tamano > TAMANO_MAXIMO) {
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
