/** Lo que dice el archivo ultima.json que deja el script de publicar. */
export interface Version {
  versionCode: number;
  versionName: string;
  archivo: string;
  sha256: string;
  tamano: number;
  notas: string;
}

/** De dónde sale la última versión de la app y su enlace de descarga. */
export interface FuenteVersiones {
  ultima(): Promise<Version | null>;
  enlace(archivo: string): Promise<string>;
}

const BALDE = "versiones";
const VENCE_SEGUNDOS = 15 * 60; // tiempo de sobra para bajar unos 20 MB

/** Revisa el JSON publicado. Si algo no cuadra devuelve null y la app no se actualiza. */
export function leerVersion(texto: string): Version | null {
  let v: Partial<Version>;
  try {
    v = JSON.parse(texto) as Partial<Version>;
  } catch {
    return null;
  }
  const bien =
    Number.isInteger(v.versionCode) &&
    (v.versionCode as number) > 0 &&
    typeof v.versionName === "string" &&
    typeof v.archivo === "string" &&
    /^empenos-\d+\.apk$/.test(v.archivo) &&
    typeof v.sha256 === "string" &&
    /^[0-9a-f]{64}$/.test(v.sha256) &&
    Number.isInteger(v.tamano) &&
    (v.tamano as number) > 0 &&
    typeof v.notas === "string";
  if (!bien) return null;
  return {
    versionCode: v.versionCode!,
    versionName: v.versionName!,
    archivo: v.archivo!,
    sha256: v.sha256!,
    tamano: v.tamano!,
    notas: v.notas!,
  };
}

/** Para las pruebas. */
export class VersionesMemoria implements FuenteVersiones {
  version: Version | null;
  url: string;
  constructor(version: Version | null, url: string) {
    this.version = version;
    this.url = url;
  }
  async ultima(): Promise<Version | null> {
    return this.version;
  }
  async enlace(): Promise<string> {
    return this.url;
  }
}

/** El balde privado "versiones" de Supabase. La clave secreta solo vive en el servidor. */
export class VersionesSupabase implements FuenteVersiones {
  base: string;
  clave: string;
  constructor(url: string, clave: string) {
    this.base = url.replace(/\/+$/, "") + "/storage/v1";
    this.clave = clave;
  }

  private cabeceras(): Record<string, string> {
    // Las claves nuevas (sb_secret_) van solo en "apikey": no son JWT y Supabase arma el permiso con ella.
    return { apikey: this.clave };
  }

  async ultima(): Promise<Version | null> {
    const r = await fetch(`${this.base}/object/${BALDE}/ultima.json`, {
      headers: this.cabeceras(),
      signal: AbortSignal.timeout(15_000),
    });
    if (r.status === 400 || r.status === 404) return null; // todavía no se ha publicado nada
    if (!r.ok) throw new Error(`Supabase respondió ${r.status}`);
    return leerVersion(await r.text());
  }

  async enlace(archivo: string): Promise<string> {
    const r = await fetch(`${this.base}/object/sign/${BALDE}/${archivo}`, {
      method: "POST",
      headers: { ...this.cabeceras(), "Content-Type": "application/json" },
      body: JSON.stringify({ expiresIn: VENCE_SEGUNDOS }),
      signal: AbortSignal.timeout(15_000),
    });
    if (!r.ok) throw new Error(`Supabase respondió ${r.status} al firmar`);
    const { signedURL } = (await r.json()) as { signedURL?: string };
    if (typeof signedURL !== "string") throw new Error("Supabase no dio el enlace");
    return this.base + signedURL;
  }
}

export function crearVersionesDesdeEntorno(entorno: Record<string, string | undefined>): FuenteVersiones | null {
  const url = entorno.SUPABASE_URL?.trim();
  const clave = entorno.SUPABASE_CLAVE_SECRETA?.trim();
  return url && clave ? new VersionesSupabase(url, clave) : null;
}
