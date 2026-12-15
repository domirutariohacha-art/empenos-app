/** Un logo guardado: el nombre del archivo (por ejemplo "blu.png") y algo que cambia cuando lo cambian. */
export interface LogoGuardado {
  nombre: string;
  version: string;
}

/** Dónde viven los logos de las marcas que comparten los teléfonos. */
export interface FuenteLogos {
  listar(): Promise<LogoGuardado[]>;
  /** Enlaces de descarga que vencen, en el mismo orden de los nombres. */
  enlaces(nombres: string[]): Promise<string[]>;
  subir(nombre: string, png: Buffer): Promise<void>;
  borrar(nombre: string): Promise<void>;
}

/** Solo letras minúsculas y números, como los arma la app: nada de rutas ni otros archivos del balde. */
export const NOMBRE_LOGO = /^[a-z0-9]{1,60}\.png$/;
export const TAMANO_MAXIMO_LOGO = 300_000; // la app los deja de unos 10-60 KB
const FIRMA_PNG = Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]);

export function esPng(datos: Buffer): boolean {
  return datos.length > FIRMA_PNG.length && datos.subarray(0, FIRMA_PNG.length).equals(FIRMA_PNG);
}

/** Para las pruebas. */
export class LogosMemoria implements FuenteLogos {
  archivos = new Map<string, Buffer>();
  private cambios = 0;
  private versiones = new Map<string, string>();
  async listar(): Promise<LogoGuardado[]> {
    return [...this.archivos.keys()].map((nombre) => ({ nombre, version: this.versiones.get(nombre) ?? "0" }));
  }
  async enlaces(nombres: string[]): Promise<string[]> {
    return nombres.map((n) => `https://almacen.example/logos/${n}?firmado`);
  }
  async subir(nombre: string, png: Buffer): Promise<void> {
    this.archivos.set(nombre, png);
    this.versiones.set(nombre, String(++this.cambios));
  }
  async borrar(nombre: string): Promise<void> {
    this.archivos.delete(nombre);
  }
}

const BALDE = "logos";
const VENCE_SEGUNDOS = 30 * 60;

/** El balde privado "logos" de Supabase. Se crea solo la primera vez que alguien sube un logo. */
export class LogosSupabase implements FuenteLogos {
  base: string;
  clave: string;
  constructor(url: string, clave: string) {
    this.base = url.replace(/\/+$/, "") + "/storage/v1";
    this.clave = clave;
  }

  private cabeceras(extra: Record<string, string> = {}): Record<string, string> {
    return { apikey: this.clave, ...extra };
  }

  async listar(): Promise<LogoGuardado[]> {
    const r = await fetch(`${this.base}/object/list/${BALDE}`, {
      method: "POST",
      headers: this.cabeceras({ "Content-Type": "application/json" }),
      body: JSON.stringify({ prefix: "", limit: 1000 }),
      signal: AbortSignal.timeout(15_000),
    });
    if (r.status === 400 || r.status === 404) return []; // el balde todavía no existe
    if (!r.ok) throw new Error(`Supabase respondió ${r.status} al listar`);
    const filas = (await r.json()) as { name?: string; updated_at?: string; metadata?: { eTag?: string } | null }[];
    return filas
      .filter((f) => typeof f.name === "string" && NOMBRE_LOGO.test(f.name))
      .map((f) => ({ nombre: f.name!, version: f.updated_at ?? f.metadata?.eTag ?? "0" }));
  }

  async enlaces(nombres: string[]): Promise<string[]> {
    if (nombres.length === 0) return [];
    const r = await fetch(`${this.base}/object/sign/${BALDE}`, {
      method: "POST",
      headers: this.cabeceras({ "Content-Type": "application/json" }),
      body: JSON.stringify({ expiresIn: VENCE_SEGUNDOS, paths: nombres }),
      signal: AbortSignal.timeout(15_000),
    });
    if (!r.ok) throw new Error(`Supabase respondió ${r.status} al firmar`);
    const firmados = (await r.json()) as { path?: string; signedURL?: string | null }[];
    return nombres.map((n) => {
      const f = firmados.find((x) => x.path === n);
      if (!f?.signedURL) throw new Error("Supabase no dio el enlace de un logo");
      return this.base + f.signedURL;
    });
  }

  async subir(nombre: string, png: Buffer): Promise<void> {
    let r = await this.enviarArchivo(nombre, png);
    if (r.status === 400 || r.status === 404) {
      await this.crearBalde();
      r = await this.enviarArchivo(nombre, png);
    }
    if (!r.ok) throw new Error(`Supabase respondió ${r.status} al subir`);
  }

  async borrar(nombre: string): Promise<void> {
    const r = await fetch(`${this.base}/object/${BALDE}`, {
      method: "DELETE",
      headers: this.cabeceras({ "Content-Type": "application/json" }),
      body: JSON.stringify({ prefixes: [nombre] }),
      signal: AbortSignal.timeout(15_000),
    });
    if (!r.ok && r.status !== 404) throw new Error(`Supabase respondió ${r.status} al borrar`);
  }

  private enviarArchivo(nombre: string, png: Buffer): Promise<Response> {
    return fetch(`${this.base}/object/${BALDE}/${nombre}`, {
      method: "POST",
      headers: this.cabeceras({ "Content-Type": "image/png", "x-upsert": "true" }),
      body: new Uint8Array(png),
      signal: AbortSignal.timeout(20_000),
    });
  }

  private async crearBalde(): Promise<void> {
    const r = await fetch(`${this.base}/bucket`, {
      method: "POST",
      headers: this.cabeceras({ "Content-Type": "application/json" }),
      body: JSON.stringify({ id: BALDE, name: BALDE, public: false }),
      signal: AbortSignal.timeout(15_000),
    });
    // Si ya existe, Supabase dice 400 o 409: no es un problema.
    if (!r.ok && r.status !== 400 && r.status !== 409) throw new Error(`Supabase respondió ${r.status} al crear el balde`);
  }
}

export function crearLogosDesdeEntorno(entorno: Record<string, string | undefined>): FuenteLogos | null {
  const url = entorno.SUPABASE_URL?.trim();
  const clave = entorno.SUPABASE_CLAVE_SECRETA?.trim();
  return url && clave ? new LogosSupabase(url, clave) : null;
}
