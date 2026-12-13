export type EstadoProveedor = "LIMPIO" | "ROBADO" | "BLOQUEADO_MORA";

export interface ProveedorImei {
  consultar(imei: string): Promise<EstadoProveedor>;
}

/** Proveedor en memoria: para desarrollo y pruebas. No consulta a nadie real. */
export class ProveedorMemoria implements ProveedorImei {
  reportes: Map<string, EstadoProveedor>;

  constructor(reportes: Map<string, EstadoProveedor> = new Map()) {
    this.reportes = reportes;
  }

  async consultar(imei: string): Promise<EstadoProveedor> {
    return this.reportes.get(imei) ?? "LIMPIO";
  }
}

/**
 * Adaptador al proveedor real. El contrato real (GSMA Device Check u otro) aún no está confirmado:
 * cuando se contrate, se ajustan la URL, la forma de la petición y el mapeo de la respuesta.
 * La clave viaja solo en la cabecera Authorization hacia el proveedor, nunca hacia la app.
 */
export class ProveedorHttp implements ProveedorImei {
  url: string;
  clave: string;

  constructor(url: string, clave: string) {
    this.url = url;
    this.clave = clave;
  }

  async consultar(imei: string): Promise<EstadoProveedor> {
    const respuesta = await fetch(`${this.url}?imei=${encodeURIComponent(imei)}`, {
      headers: { Authorization: `Bearer ${this.clave}` },
      signal: AbortSignal.timeout(8_000),
    });
    if (!respuesta.ok) throw new Error(`El proveedor respondió ${respuesta.status}`);
    const cuerpo = (await respuesta.json()) as { estado?: unknown };
    if (cuerpo.estado === "LIMPIO" || cuerpo.estado === "ROBADO" || cuerpo.estado === "BLOQUEADO_MORA") {
      return cuerpo.estado;
    }
    throw new Error("Respuesta del proveedor no reconocida");
  }
}

/**
 * Elige el proveedor según variables de entorno.
 * PROVEEDOR_MODO=memoria usa el proveedor de prueba; si no, exige PROVEEDOR_URL y PROVEEDOR_CLAVE.
 */
export function crearProveedorDesdeEntorno(entorno: Record<string, string | undefined>): ProveedorImei {
  if (entorno.PROVEEDOR_MODO === "memoria") return new ProveedorMemoria();
  const url = entorno.PROVEEDOR_URL;
  const clave = entorno.PROVEEDOR_CLAVE;
  if (!url || !clave) {
    throw new Error("Faltan PROVEEDOR_URL o PROVEEDOR_CLAVE en el entorno");
  }
  return new ProveedorHttp(url, clave);
}
