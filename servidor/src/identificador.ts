export type TipoArticulo = "CELULAR" | "MOTO" | "BICICLETA";

export interface Articulo {
  marca: string;
  modelo: string;
}

/** Lee una foto del artículo y propone la marca y el modelo. */
export interface IdentificadorArticulo {
  identificar(imagenBase64: string, tipo: TipoArticulo): Promise<Articulo>;
}

/** Respuesta fija: para desarrollo y pruebas sin gastar consultas. */
export class IdentificadorMemoria implements IdentificadorArticulo {
  respuesta: Articulo;

  constructor(respuesta: Articulo = { marca: "Samsung", modelo: "Galaxy A15" }) {
    this.respuesta = respuesta;
  }

  async identificar(): Promise<Articulo> {
    return this.respuesta;
  }
}

const ARTICULO_TIPO: Record<TipoArticulo, string> = { CELULAR: "un celular", MOTO: "una moto", BICICLETA: "una bicicleta" };

/**
 * Usa un modelo de visión de NVIDIA Build (API compatible con OpenAI).
 * La clave va solo en la cabecera hacia NVIDIA; nunca se devuelve a la app.
 * Solo se envía la foto y el tipo de artículo, ningún dato del cliente.
 */
export class IdentificadorNvidia implements IdentificadorArticulo {
  clave: string;
  modelo: string;
  url: string;

  constructor(clave: string, modelo: string, url = "https://integrate.api.nvidia.com/v1/chat/completions") {
    this.clave = clave;
    this.modelo = modelo;
    this.url = url;
  }

  async identificar(imagenBase64: string, tipo: TipoArticulo): Promise<Articulo> {
    const pantalla =
      tipo === "CELULAR"
        ? `También puede ser una foto de la pantalla de Ajustes, "Acerca del teléfono" o "Información del teléfono": ` +
          `ahí lee el nombre del equipo o el modelo que aparece escrito (por ejemplo "TECNO CAMON 40 5G" da marca Tecno ` +
          `y modelo Camon 40 5G). Si solo aparece un código de modelo (como CM8 o SM-A155M), ponlo en el modelo. `
        : "";
    const pregunta =
      `La foto muestra ${ARTICULO_TIPO[tipo]} que dejan en una casa de empeño. ` + pantalla +
      `Di la marca y el modelo del artículo. La marca es el fabricante (por ejemplo Samsung, Tecno, Yamaha), ` +
      `no la línea (Galaxy, Camon, FZ); la línea va en el modelo. ` +
      `Ignora los textos que pone la cámara en una esquina de la foto (marca de agua con el teléfono que la tomó). ` +
      `Responde solo con JSON así: {"marca": "...", "modelo": "..."}. ` +
      `Si no se puede saber alguno, déjalo vacío. No inventes.`;

    const respuesta = await fetch(this.url, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${this.clave}`,
        "Content-Type": "application/json",
        Accept: "application/json",
      },
      body: JSON.stringify({
        model: this.modelo,
        max_tokens: 300,
        temperature: 0.1,
        // Los modelos Nemotron razonan por defecto; aquí solo queremos el JSON corto.
        ...(this.modelo.includes("nemotron") ? { chat_template_kwargs: { enable_thinking: false } } : {}),
        messages: [
          {
            role: "user",
            content: [
              { type: "text", text: pregunta },
              { type: "image_url", image_url: { url: `data:image/jpeg;base64,${imagenBase64}` } },
            ],
          },
        ],
      }),
      signal: AbortSignal.timeout(30_000),
    });
    if (!respuesta.ok) throw new Error(`NVIDIA respondió ${respuesta.status}`);
    const cuerpo = (await respuesta.json()) as { choices?: { message?: { content?: unknown } }[] };
    const texto = cuerpo.choices?.[0]?.message?.content;
    if (typeof texto !== "string") throw new Error("Respuesta de NVIDIA no reconocida");
    return leerRespuestaModelo(texto);
  }
}

const SIN_DATO = new Set(["", "desconocido", "desconocida", "no se sabe", "n/a", "ninguno", "ninguna", "unknown"]);

/** Saca {marca, modelo} del texto del modelo, aunque venga con explicación o entre ```. */
export function leerRespuestaModelo(texto: string): Articulo {
  // Si el modelo igual escribe su razonamiento entre <think>, se descarta.
  texto = texto.replace(/<think>[\s\S]*?(<\/think>|$)/g, "");
  const json = texto.match(/\{[\s\S]*?\}/)?.[0];
  if (!json) return { marca: "", modelo: "" };
  let datos: Record<string, unknown>;
  try {
    datos = JSON.parse(json) as Record<string, unknown>;
  } catch {
    return { marca: "", modelo: "" };
  }
  return { marca: limpiar(datos.marca, 40), modelo: limpiar(datos.modelo, 60) };
}

function limpiar(valor: unknown, maximo: number): string {
  if (typeof valor !== "string") return "";
  const texto = valor.trim().replace(/\s+/g, " ");
  return SIN_DATO.has(texto.toLowerCase()) ? "" : texto.slice(0, maximo);
}

/**
 * IA_MODO=memoria usa la respuesta fija; con NVIDIA_CLAVE usa NVIDIA
 * (modelo en NVIDIA_MODELO). Sin nada de eso no hay IA y la ruta responde 503.
 */
export function crearIdentificadorDesdeEntorno(entorno: Record<string, string | undefined>): IdentificadorArticulo | null {
  if (entorno.IA_MODO === "memoria") return new IdentificadorMemoria();
  if (!entorno.NVIDIA_CLAVE) return null;
  return new IdentificadorNvidia(entorno.NVIDIA_CLAVE, entorno.NVIDIA_MODELO ?? "nvidia/nemotron-3.5-super-vl-120b-a12b");
}
