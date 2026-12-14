import type { Ficha } from "./gsmarena.ts";

/** Responde una pregunta sobre un teléfono usando solo su ficha. */
export interface Respondedor {
  responder(pregunta: string, ficha: Ficha): Promise<string>;
}

type Pedir = (url: string | URL, init?: RequestInit) => Promise<Response>;

/** Respuesta fija: para desarrollo y pruebas sin gastar consultas. */
export class RespondedorMemoria implements Respondedor {
  texto: string;
  constructor(texto = "Según la ficha, trae 8 GB de RAM.") {
    this.texto = texto;
  }
  async responder(): Promise<string> {
    return this.texto;
  }
}

/** La misma IA de NVIDIA que lee las fotos, ahora con texto. */
export class RespondedorNvidia implements Respondedor {
  clave: string;
  modelo: string;
  pedir: Pedir;
  url: string;

  constructor(clave: string, modelo: string, pedir: Pedir = fetch, url = "https://integrate.api.nvidia.com/v1/chat/completions") {
    this.clave = clave;
    this.modelo = modelo;
    this.pedir = pedir;
    this.url = url;
  }

  async responder(pregunta: string, ficha: Ficha): Promise<string> {
    const instrucciones =
      `Ayudas a una casa de empeño a conocer un teléfono que le traen. ` +
      `Responde en español sencillo y corto (máximo 5 frases), usando solo los datos de la ficha de abajo. ` +
      `Si la ficha no lo dice, responde que la ficha no lo dice; no inventes. ` +
      `Si preguntan cómo saber si es original, explica qué datos de la ficha comparar en Ajustes > Acerca del teléfono (modelo, RAM, almacenamiento, versión de Android, procesador) y qué haría sospechar de una copia. ` +
      `Convierte medidas si ayuda (por ejemplo pulgadas o mAh) y explica términos técnicos en pocas palabras. ` +
      `No copies la ficha completa ni tablas largas: resume solo lo que se pregunta.`;
    const respuesta = await this.pedir(this.url, {
      method: "POST",
      headers: { Authorization: `Bearer ${this.clave}`, "Content-Type": "application/json", Accept: "application/json" },
      body: JSON.stringify({
        model: this.modelo,
        max_tokens: 500,
        temperature: 0.2,
        ...(this.modelo.includes("nemotron") ? { chat_template_kwargs: { enable_thinking: false } } : {}),
        messages: [
          { role: "system", content: instrucciones },
          { role: "user", content: `Ficha de ${ficha.titulo} (GSMArena):\n\n${ficha.texto}\n\nPregunta: ${pregunta}` },
        ],
      }),
      signal: AbortSignal.timeout(45_000),
    });
    if (!respuesta.ok) throw new Error(`NVIDIA respondió ${respuesta.status}`);
    const cuerpo = (await respuesta.json()) as { choices?: { message?: { content?: unknown } }[] };
    const texto = cuerpo.choices?.[0]?.message?.content;
    if (typeof texto !== "string") throw new Error("Respuesta de NVIDIA no reconocida");
    const limpio = texto.replace(/<think>[\s\S]*?(<\/think>|$)/g, "").trim();
    if (!limpio) throw new Error("NVIDIA respondió vacío");
    return limpio.slice(0, 2_000);
  }
}

/** IA_MODO=memoria usa la respuesta fija; con NVIDIA_CLAVE usa NVIDIA. */
export function crearRespondedorDesdeEntorno(entorno: Record<string, string | undefined>): Respondedor | null {
  if (entorno.IA_MODO === "memoria") return new RespondedorMemoria();
  if (!entorno.NVIDIA_CLAVE) return null;
  return new RespondedorNvidia(entorno.NVIDIA_CLAVE, entorno.NVIDIA_MODELO ?? "nvidia/nemotron-3.5-super-vl-120b-a12b");
}
