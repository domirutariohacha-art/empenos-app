import type http from "node:http";

/**
 * Copias de seguridad de cada teléfono. El servidor no puede leerlas: la app las cifra antes de subirlas.
 * Cada usuario (el id de Supabase) tiene su carpeta: base/, lista/, archivo/ y llave/ (una por cada llave de copia).
 */

/** Un objeto guardado: la ruta dentro de la carpeta del usuario, su tamaño y cuándo se guardó. */
export interface Guardado {
  nombre: string;
  tamano: number;
}

/** Dónde se guardan los bytes. Las rutas siempre empiezan con el id del usuario. */
export interface FuenteCopias {
  listar(carpeta: string): Promise<Guardado[]>;
  subir(ruta: string, datos: Buffer): Promise<void>;
  bajar(ruta: string): Promise<Buffer | null>;
  borrar(rutas: string[]): Promise<void>;
}

/** Dice de quién es un token de Supabase. null si no sirve. */
export interface VerificadorSesion {
  usuario(token: string): Promise<string | null>;
}

export interface Copias {
  fuente: FuenteCopias;
  sesion: VerificadorSesion;
}

export const BASES_GUARDADAS = 7;
/** Fecha y hora de la copia y el id de la llave con que se cifró: 20261220-021405-ab12cd34ef56. */
const NOMBRE_BASE = /^\d{8}-\d{6}-[0-9a-f]{12}$/;
const ID_LLAVE = /^[0-9a-f]{12}$/;
const NOMBRE_ARCHIVO = /^[A-Za-z0-9_-][A-Za-z0-9._-]{0,99}$/;
const MAXIMO = { base: 50_000_000, lista: 200_000, archivo: 3_000_000, llave: 4_096 };

/** Para las pruebas. */
export class CopiasMemoria implements FuenteCopias {
  objetos = new Map<string, Buffer>();
  async listar(carpeta: string): Promise<Guardado[]> {
    const prefijo = carpeta + "/";
    return [...this.objetos.entries()]
      .filter(([ruta]) => ruta.startsWith(prefijo) && !ruta.slice(prefijo.length).includes("/"))
      .map(([ruta, datos]) => ({ nombre: ruta.slice(prefijo.length), tamano: datos.length }));
  }
  async subir(ruta: string, datos: Buffer): Promise<void> {
    this.objetos.set(ruta, datos);
  }
  async bajar(ruta: string): Promise<Buffer | null> {
    return this.objetos.get(ruta) ?? null;
  }
  async borrar(rutas: string[]): Promise<void> {
    for (const r of rutas) this.objetos.delete(r);
  }
}

const BALDE = "copias";

/** El balde privado "copias" de Supabase. Se crea solo la primera vez. */
export class CopiasSupabase implements FuenteCopias {
  base: string;
  clave: string;
  constructor(url: string, clave: string) {
    this.base = url.replace(/\/+$/, "") + "/storage/v1";
    this.clave = clave;
  }

  private cabeceras(extra: Record<string, string> = {}): Record<string, string> {
    return { apikey: this.clave, ...extra };
  }

  async listar(carpeta: string): Promise<Guardado[]> {
    const filas: Guardado[] = [];
    for (let desde = 0; ; desde += 1000) {
      const r = await fetch(`${this.base}/object/list/${BALDE}`, {
        method: "POST",
        headers: this.cabeceras({ "Content-Type": "application/json" }),
        body: JSON.stringify({ prefix: carpeta + "/", limit: 1000, offset: desde }),
        signal: AbortSignal.timeout(20_000),
      });
      if (r.status === 404) return filas;
      if (r.status === 400) {
        // Solo "el balde no existe" es una lista vacía; otro error no debe parecer que no hay copias.
        const texto = await r.text();
        if (/not.?found/i.test(texto)) return filas;
        throw new Error("Supabase respondió 400 al listar");
      }
      if (!r.ok) throw new Error(`Supabase respondió ${r.status} al listar`);
      const pagina = (await r.json()) as { name?: string; id?: string | null; metadata?: { size?: number } | null }[];
      // Las carpetas vienen sin id: no son archivos.
      for (const f of pagina) {
        if (typeof f.name === "string" && f.id) filas.push({ nombre: f.name, tamano: Number(f.metadata?.size ?? 0) });
      }
      if (pagina.length < 1000) return filas;
    }
  }

  async subir(ruta: string, datos: Buffer): Promise<void> {
    let r = await this.enviar(ruta, datos);
    if (r.status === 400 || r.status === 404) {
      await this.crearBalde();
      r = await this.enviar(ruta, datos);
    }
    if (!r.ok) throw new Error(`Supabase respondió ${r.status} al subir`);
  }

  async bajar(ruta: string): Promise<Buffer | null> {
    const r = await fetch(`${this.base}/object/${BALDE}/${ruta}`, { headers: this.cabeceras(), signal: AbortSignal.timeout(60_000) });
    if (r.status === 400 || r.status === 404) return null;
    if (!r.ok) throw new Error(`Supabase respondió ${r.status} al bajar`);
    return Buffer.from(await r.arrayBuffer());
  }

  async borrar(rutas: string[]): Promise<void> {
    if (rutas.length === 0) return;
    const r = await fetch(`${this.base}/object/${BALDE}`, {
      method: "DELETE",
      headers: this.cabeceras({ "Content-Type": "application/json" }),
      body: JSON.stringify({ prefixes: rutas }),
      signal: AbortSignal.timeout(20_000),
    });
    if (!r.ok && r.status !== 404) throw new Error(`Supabase respondió ${r.status} al borrar`);
  }

  private enviar(ruta: string, datos: Buffer): Promise<Response> {
    return fetch(`${this.base}/object/${BALDE}/${ruta}`, {
      method: "POST",
      headers: this.cabeceras({ "Content-Type": "application/octet-stream", "x-upsert": "true" }),
      body: new Uint8Array(datos),
      signal: AbortSignal.timeout(120_000),
    });
  }

  private async crearBalde(): Promise<void> {
    const r = await fetch(`${this.base}/bucket`, {
      method: "POST",
      headers: this.cabeceras({ "Content-Type": "application/json" }),
      body: JSON.stringify({ id: BALDE, name: BALDE, public: false }),
      signal: AbortSignal.timeout(15_000),
    });
    if (!r.ok && r.status !== 400 && r.status !== 409) throw new Error(`Supabase respondió ${r.status} al crear el balde`);
  }
}

/** Pregunta a Supabase de quién es el token: GET /auth/v1/user. */
export class SesionSupabase implements VerificadorSesion {
  url: string;
  clave: string;
  constructor(url: string, clave: string) {
    this.url = url;
    this.clave = clave;
  }
  async usuario(token: string): Promise<string | null> {
    const r = await fetch(`${this.url.replace(/\/+$/, "")}/auth/v1/user`, {
      headers: { apikey: this.clave, Authorization: `Bearer ${token}` },
      signal: AbortSignal.timeout(15_000),
    });
    if (r.status === 401 || r.status === 403) return null;
    if (!r.ok) throw new Error(`Supabase respondió ${r.status} al revisar la sesión`);
    const { id } = (await r.json()) as { id?: unknown };
    return typeof id === "string" && /^[A-Za-z0-9-]{1,64}$/.test(id) ? id : null;
  }
}

export function crearCopiasDesdeEntorno(entorno: Record<string, string | undefined>): Copias | null {
  const url = entorno.SUPABASE_URL?.trim();
  const clave = entorno.SUPABASE_CLAVE_SECRETA?.trim();
  return url && clave ? { fuente: new CopiasSupabase(url, clave), sesion: new SesionSupabase(url, clave) } : null;
}

/**
 * Rutas (todas con la clave de la app y "Authorization: Bearer <token de Supabase>"):
 * - GET /copias → { bases: [{ nombre, tamano }], archivos: [nombre], llaves: [id], espacio }  (bases de la más nueva a la más vieja)
 * - PUT|GET /copias/llave/<id>  (la llave envuelta con la contraseña; una nueva no pisa a la vieja)
 * - PUT|GET /copias/archivo/<nombre>
 * - PUT /copias/lista/<AAAAMMDD-HHMMSS-id>  (JSON con los nombres de archivo que usa esa base)
 * - PUT|GET /copias/base/<AAAAMMDD-HHMMSS-id>  (al subir una base quedan solo las 7 más nuevas y las llaves que usan)
 */
export async function atenderCopias(req: http.IncomingMessage, res: http.ServerResponse, copias: Copias | null): Promise<void> {
  if (!copias) {
    req.resume();
    return enviar(res, 503, { error: "Las copias no están activadas en el servidor" });
  }
  const token = /^Bearer (.+)$/.exec(req.headers.authorization ?? "")?.[1];
  let usuario: string | null = null;
  try {
    usuario = token ? await copias.sesion.usuario(token) : null;
  } catch {
    req.resume();
    return enviar(res, 502, { error: "No se pudo revisar la sesión" });
  }
  if (!usuario) {
    req.resume();
    return enviar(res, 401, { error: "Vuelve a vincular Google" });
  }

  const partes = (req.url ?? "").split("?")[0].split("/").slice(2); // quita "" y "copias"
  const [carpeta, nombre, ...sobra] = partes;
  const { fuente } = copias;
  try {
    if (partes.length === 0) {
      if (req.method !== "GET") return enviar(res, 404, { error: "No encontrado" });
      return enviar(res, 200, await estado(fuente, usuario));
    }
    if (carpeta === "llave") {
      if (nombre === undefined || sobra.length > 0 || !ID_LLAVE.test(nombre)) {
        req.resume();
        return enviar(res, 400, { error: "Nombre no válido" });
      }
      return await subirOBajar(req, res, fuente, `${usuario}/llave/${nombre}`, MAXIMO.llave);
    }
    const valido =
      sobra.length === 0 &&
      nombre !== undefined &&
      ((carpeta === "archivo" && NOMBRE_ARCHIVO.test(nombre) && !nombre.includes("..")) ||
        ((carpeta === "base" || carpeta === "lista") && NOMBRE_BASE.test(nombre)));
    if (!valido) {
      req.resume();
      return enviar(res, carpeta === "archivo" || carpeta === "base" || carpeta === "lista" ? 400 : 404, { error: "Nombre no válido" });
    }
    if (carpeta === "lista" && req.method !== "PUT") return enviar(res, 404, { error: "No encontrado" });
    const maximo = MAXIMO[carpeta as "base" | "lista" | "archivo"];
    const ruta = `${usuario}/${carpeta}/${nombre}`;
    if (carpeta === "lista") {
      let datos: Buffer;
      try {
        datos = await leerBytes(req, maximo);
      } catch {
        return enviar(res, 413, { error: "Muy grande" });
      }
      if (!esListaDeNombres(datos)) return enviar(res, 400, { error: "La lista debe ser JSON con nombres" });
      await fuente.subir(ruta, datos);
      return enviar(res, 200, { ok: true });
    }
    await subirOBajar(req, res, fuente, ruta, maximo);
    if (carpeta === "base" && req.method === "PUT" && res.statusCode === 200) await podar(fuente, usuario);
  } catch (e) {
    console.error(`Copias: ${e instanceof Error ? e.message : "error desconocido"}`);
    if (!res.headersSent) enviar(res, 502, { error: "No se pudo guardar la copia" });
  }
}

async function subirOBajar(req: http.IncomingMessage, res: http.ServerResponse, fuente: FuenteCopias, ruta: string, maximo: number) {
  if (req.method === "GET") {
    const datos = await fuente.bajar(ruta);
    if (!datos) return enviar(res, 404, { error: "No existe" });
    res.writeHead(200, { "Content-Type": "application/octet-stream", "Content-Length": datos.length });
    res.end(datos);
    return;
  }
  if (req.method !== "PUT") {
    req.resume();
    return enviar(res, 404, { error: "No encontrado" });
  }
  let datos: Buffer;
  try {
    datos = await leerBytes(req, maximo);
  } catch {
    return enviar(res, 413, { error: "Muy grande" });
  }
  await fuente.subir(ruta, datos);
  enviar(res, 200, { ok: true });
}

async function estado(fuente: FuenteCopias, usuario: string) {
  const [bases, archivos, llaves] = await Promise.all([
    fuente.listar(`${usuario}/base`),
    fuente.listar(`${usuario}/archivo`),
    fuente.listar(`${usuario}/llave`),
  ]);
  const espacio = [...bases, ...archivos].reduce((s, g) => s + g.tamano, 0);
  return {
    bases: bases.sort((a, b) => b.nombre.localeCompare(a.nombre)),
    archivos: archivos.map((a) => a.nombre).sort(),
    llaves: llaves.map((l) => l.nombre).filter((n) => ID_LLAVE.test(n)).sort(),
    espacio,
  };
}

/** Deja las 7 bases más nuevas y borra los archivos que ninguna de ellas usa. */
async function podar(fuente: FuenteCopias, usuario: string): Promise<void> {
  const bases = (await fuente.listar(`${usuario}/base`)).map((b) => b.nombre).sort().reverse();
  const viejas = bases.slice(BASES_GUARDADAS);
  const quedan = bases.slice(0, BASES_GUARDADAS);
  if (viejas.length > 0) {
    await fuente.borrar(viejas.flatMap((n) => [`${usuario}/base/${n}`, `${usuario}/lista/${n}`]));
  }
  // Las llaves que ya no abren ninguna base que quede.
  const idsEnUso = new Set(quedan.map((n) => n.slice(-12)));
  const llaves = await fuente.listar(`${usuario}/llave`);
  await fuente.borrar(llaves.filter((l) => !idsEnUso.has(l.nombre)).map((l) => `${usuario}/llave/${l.nombre}`));
  const enUso = new Set<string>();
  for (const n of quedan) {
    const lista = await fuente.bajar(`${usuario}/lista/${n}`);
    if (!lista || !esListaDeNombres(lista)) return; // sin saber qué usa esa base, no se borra nada
    for (const a of JSON.parse(lista.toString("utf8")) as string[]) enUso.add(a);
  }
  const archivos = await fuente.listar(`${usuario}/archivo`);
  const sobran = archivos.filter((a) => !enUso.has(a.nombre)).map((a) => `${usuario}/archivo/${a.nombre}`);
  await fuente.borrar(sobran);
}

function esListaDeNombres(datos: Buffer): boolean {
  try {
    const v = JSON.parse(datos.toString("utf8")) as unknown;
    return Array.isArray(v) && v.every((n) => typeof n === "string");
  } catch {
    return false;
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
        rechazar(new Error("Cuerpo demasiado grande"));
        req.resume();
        return;
      }
      trozos.push(trozo);
    });
    req.on("end", () => {
      if (!pasado) resolver(Buffer.concat(trozos));
    });
    req.on("error", rechazar);
  });
}

function enviar(res: http.ServerResponse, codigo: number, cuerpo: unknown): void {
  const texto = JSON.stringify(cuerpo);
  res.writeHead(codigo, { "Content-Type": "application/json; charset=utf-8", "Content-Length": Buffer.byteLength(texto) });
  res.end(texto);
}
