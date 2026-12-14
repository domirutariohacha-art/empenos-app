/** Ficha de un teléfono en GSMArena, ya limpia para dársela a la IA. */
export interface Ficha {
  titulo: string;
  url: string;
  texto: string;
}

/** Busca la ficha de un modelo. null si no la encuentra. */
export interface FuenteFichas {
  buscar(marca: string, modelo: string): Promise<Ficha | null>;
}

type Pedir = (url: string | URL, init?: RequestInit) => Promise<Response>;

interface Resultado {
  title?: unknown;
  url?: unknown;
  availability?: { readyToLicense?: unknown };
}

const SUFIJO = " - Full phone specifications";
const PRECIO_MAXIMO = 10_000; // en millonésimas de dólar: nunca más de 1 centavo por página
const GATEWAY = "https://gateway.tollbit.com";

const normalizar = (texto: string) => texto.toLowerCase().replace(/\s+/g, " ").trim();

/**
 * De los resultados de la búsqueda, la ficha de especificaciones del modelo.
 * Prefiere la de nombre igual (también sin el "5G" final, que GSMArena no siempre pone);
 * si no hay, la primera ficha. Solo páginas de gsmarena.com que se puedan licenciar.
 */
export function elegirFicha(resultados: Resultado[], marca: string, modelo: string): { titulo: string; url: string } | null {
  const fichas = resultados.flatMap((r) => {
    if (typeof r.title !== "string" || typeof r.url !== "string") return [];
    if (!r.title.endsWith(SUFIJO) || r.availability?.readyToLicense !== true) return [];
    let host: string;
    try {
      host = new URL(r.url).hostname;
    } catch {
      return [];
    }
    if (host !== "gsmarena.com" && host !== "www.gsmarena.com") return [];
    return [{ titulo: r.title.slice(0, -SUFIJO.length), url: r.url }];
  });
  const buscado = normalizar(`${marca} ${modelo}`);
  const sin5g = buscado.replace(/ 5g$/, "");
  return (
    fichas.find((f) => normalizar(f.titulo) === buscado) ??
    fichas.find((f) => normalizar(f.titulo) === sin5g) ??
    fichas[0] ??
    null
  );
}

/** Deja el nombre del modelo y la tabla de especificaciones; quita menús, imágenes y enlaces. */
export function limpiarFicha(pagina: string): string {
  let texto = pagina;
  const inicio = texto.search(/^# /m);
  if (inicio >= 0) texto = texto.slice(inicio);
  const fin = texto.search(/^Disclaimer\./m);
  if (fin >= 0) texto = texto.slice(0, fin);
  texto = texto
    .replace(/<!--[\s\S]*?-->/g, "")
    .replace(/!\[[^\]]*\]\([^)]*\)/g, "") // imágenes
    .replace(/\[\s*\]\([^)]*\)/g, "") // enlaces que quedaron vacíos
    .replace(/\[([^\]]*)\]\([^)]*\)/g, "$1") // enlaces: solo el texto
    .split("\n")
    .map((linea) => linea.trimEnd())
    .filter((linea) => !/^-?\s*$/.test(linea) || linea === "")
    .join("\n")
    .replace(/\n{3,}/g, "\n\n")
    .trim();
  return texto.slice(0, 12_000);
}

/**
 * GSMArena a través de TollBit: la búsqueda es gratis y cada página se paga
 * con la licencia de resumen (la IA resume y cita; no se muestra la página completa).
 * La clave solo va al gateway de TollBit, nunca al sitio de la página.
 */
export class FuenteTollbit implements FuenteFichas {
  clave: string;
  pedir: Pedir;
  agente: string;

  constructor(clave: string, pedir: Pedir = fetch, agente = "empenosapp") {
    this.clave = clave;
    this.pedir = pedir;
    this.agente = agente;
  }

  async buscar(marca: string, modelo: string): Promise<Ficha | null> {
    const parametros = new URLSearchParams({ q: `${marca} ${modelo}`, properties: "gsmarena.com", readyToLicense: "true", size: "10" });
    const busqueda = await this.pedir(`${GATEWAY}/dev/v2/search?${parametros}`, {
      headers: { TollbitKey: this.clave },
      signal: AbortSignal.timeout(20_000),
    });
    if (!busqueda.ok) throw new Error(`Búsqueda de TollBit respondió ${busqueda.status}`);
    const { items } = (await busqueda.json()) as { items?: Resultado[] };
    const elegida = elegirFicha(items ?? [], marca, modelo);
    if (!elegida) return null;

    const direccion = elegida.url.replace(/^https?:\/\//, "");
    const permiso = await this.pedir(`${GATEWAY}/tollbit/dev/v2/tokens/content`, {
      method: "POST",
      headers: { TollbitKey: this.clave, "Content-Type": "application/json" },
      body: JSON.stringify({
        url: direccion,
        userAgent: this.agente,
        maxPriceMicros: PRECIO_MAXIMO,
        currency: "USD",
        licenseType: "ON_DEMAND_LICENSE",
      }),
      signal: AbortSignal.timeout(20_000),
    });
    if (!permiso.ok) throw new Error(`Permiso de TollBit respondió ${permiso.status}`);
    const { token } = (await permiso.json()) as { token?: unknown };
    if (typeof token !== "string") throw new Error("TollBit no dio permiso");

    const pagina = await this.pedir(`https://tollbit.${direccion.replace(/^www\./, "")}`, {
      headers: { "Tollbit-Token": token, "User-Agent": this.agente, "Tollbit-Accept-Content": "text/markdown" },
      signal: AbortSignal.timeout(30_000),
    });
    if (!pagina.ok) throw new Error(`GSMArena respondió ${pagina.status}`);
    const cuerpo = await pagina.text();
    let markdown = cuerpo;
    try {
      const datos = JSON.parse(cuerpo) as { content?: { main?: unknown } }[];
      if (typeof datos?.[0]?.content?.main === "string") markdown = datos[0].content.main;
    } catch {
      // Ya venía como texto.
    }
    return { titulo: elegida.titulo, url: elegida.url, texto: limpiarFicha(markdown) };
  }
}

/** Con TOLLBIT_CLAVE se consulta GSMArena; sin ella, no hay preguntas sobre teléfonos. */
export function crearFuenteDesdeEntorno(entorno: Record<string, string | undefined>): FuenteFichas | null {
  const clave = entorno.TOLLBIT_CLAVE?.trim();
  return clave ? new FuenteTollbit(clave) : null;
}
