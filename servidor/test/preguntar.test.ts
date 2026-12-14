import { test } from "node:test";
import assert from "node:assert/strict";
import type { AddressInfo } from "node:net";
import { crearServidor } from "../src/app.ts";
import { ProveedorMemoria } from "../src/proveedor.ts";
import {
  FuenteTollbit,
  crearFuenteDesdeEntorno,
  elegirFicha,
  limpiarFicha,
  type Ficha,
  type FuenteFichas,
} from "../src/gsmarena.ts";
import {
  RespondedorMemoria,
  RespondedorNvidia,
  crearRespondedorDesdeEntorno,
  type Respondedor,
} from "../src/preguntas.ts";

const FICHA: Ficha = {
  titulo: "Tecno Camon 40 Pro",
  url: "https://www.gsmarena.com/tecno_camon_40_pro_5g-13695.php",
  texto: "Memory Internal 256GB 8GB RAM",
};

class FuenteMemoria implements FuenteFichas {
  pedidos: string[] = [];
  ficha: Ficha | null;
  constructor(ficha: Ficha | null = FICHA) {
    this.ficha = ficha;
  }
  async buscar(marca: string, modelo: string): Promise<Ficha | null> {
    this.pedidos.push(`${marca} ${modelo}`);
    return this.ficha;
  }
}

class RespondedorCaido implements Respondedor {
  async responder(): Promise<string> {
    throw new Error("nvapi-clave-secreta");
  }
}

async function arrancar(fuente: FuenteFichas | null, respondedor: Respondedor | null) {
  const servidor = crearServidor(new ProveedorMemoria(), null, { fuente, respondedor });
  await new Promise<void>((resolver) => servidor.listen(0, "127.0.0.1", () => resolver()));
  const { port } = servidor.address() as AddressInfo;
  return {
    url: `http://127.0.0.1:${port}`,
    cerrar: () => new Promise<void>((resolver) => servidor.close(() => resolver())),
  };
}

async function preguntar(url: string, cuerpo: unknown) {
  const respuesta = await fetch(`${url}/telefono/preguntar`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(cuerpo),
  });
  return { status: respuesta.status, json: (await respuesta.json()) as Record<string, unknown> };
}

test("responde la pregunta con la ficha de GSMArena y dice la fuente", async () => {
  const fuente = new FuenteMemoria();
  const servidor = await arrancar(fuente, new RespondedorMemoria("Trae 8 GB de RAM."));
  try {
    const res = await preguntar(servidor.url, { marca: "Tecno", modelo: "Camon 40 Pro", pregunta: "¿Cuánta RAM trae?" });
    assert.equal(res.status, 200);
    assert.deepEqual(res.json, {
      respuesta: "Trae 8 GB de RAM.",
      fuente: { titulo: "Tecno Camon 40 Pro", url: FICHA.url, sitio: "GSMArena" },
    });
    assert.deepEqual(fuente.pedidos, ["Tecno Camon 40 Pro"]);
  } finally {
    await servidor.cerrar();
  }
});

test("si GSMArena no tiene el modelo responde 404 con un mensaje claro", async () => {
  const servidor = await arrancar(new FuenteMemoria(null), new RespondedorMemoria("x"));
  try {
    const res = await preguntar(servidor.url, { marca: "Tecno", modelo: "Inventado 9", pregunta: "¿Tiene NFC?" });
    assert.equal(res.status, 404);
    assert.match(String(res.json.error), /GSMArena/);
  } finally {
    await servidor.cerrar();
  }
});

test("sin TollBit o sin IA responde 503", async () => {
  for (const [fuente, respondedor] of [[null, new RespondedorMemoria("x")], [new FuenteMemoria(), null]] as const) {
    const servidor = await arrancar(fuente, respondedor);
    try {
      const res = await preguntar(servidor.url, { marca: "Tecno", modelo: "Camon 40 Pro", pregunta: "¿Tiene NFC?" });
      assert.equal(res.status, 503);
    } finally {
      await servidor.cerrar();
    }
  }
});

test("pide marca y una pregunta de largo razonable", async () => {
  const servidor = await arrancar(new FuenteMemoria(), new RespondedorMemoria("x"));
  try {
    assert.equal((await preguntar(servidor.url, { marca: "", modelo: "A15", pregunta: "¿NFC?" })).status, 400);
    assert.equal((await preguntar(servidor.url, { marca: "Samsung", modelo: "A15", pregunta: "" })).status, 400);
    assert.equal((await preguntar(servidor.url, { marca: "Samsung", modelo: "A15", pregunta: "x".repeat(501) })).status, 400);
  } finally {
    await servidor.cerrar();
  }
});

test("si la IA falla no se filtra el detalle del error", async () => {
  const servidor = await arrancar(new FuenteMemoria(), new RespondedorCaido());
  try {
    const res = await preguntar(servidor.url, { marca: "Tecno", modelo: "Camon 40 Pro", pregunta: "¿NFC?" });
    assert.equal(res.status, 502);
    assert.doesNotMatch(JSON.stringify(res.json), /nvapi/);
  } finally {
    await servidor.cerrar();
  }
});

const RESULTADOS = [
  { title: "Tecno Camon 40 Pro review - GSMArena.com tests", url: "https://www.gsmarena.com/tecno_camon_40_pro-review-2830.php", availability: { readyToLicense: true } },
  { title: "Tecno Camon 40 Pro 4G - Full phone specifications", url: "https://www.gsmarena.com/tecno_camon_40_pro-13696.php", availability: { readyToLicense: true } },
  { title: "Tecno Camon 40 Pro - Full phone specifications", url: "https://www.gsmarena.com/tecno_camon_40_pro_5g-13695.php", availability: { readyToLicense: true } },
];

test("elige la ficha cuyo nombre es igual al modelo, no la reseña ni otra versión", () => {
  assert.deepEqual(elegirFicha(RESULTADOS, "Tecno", "Camon 40 Pro"), {
    titulo: "Tecno Camon 40 Pro",
    url: "https://www.gsmarena.com/tecno_camon_40_pro_5g-13695.php",
  });
  assert.equal(elegirFicha(RESULTADOS, "Tecno", "Camon 40 Pro 4G")?.url, "https://www.gsmarena.com/tecno_camon_40_pro-13696.php");
});

test("el 5G que GSMArena nombra sin el 5G se encuentra igual", () => {
  // La base de IMEI dice "Camon 40 Pro 5G"; GSMArena le dice "Camon 40 Pro" y al otro "Camon 40 Pro 4G".
  assert.equal(elegirFicha(RESULTADOS, "TECNO", "camon 40 pro 5g")?.url, "https://www.gsmarena.com/tecno_camon_40_pro_5g-13695.php");
});

test("sin nombre igual toma la primera ficha de especificaciones; sin fichas, nada", () => {
  assert.equal(elegirFicha(RESULTADOS, "Tecno", "Camon 40")?.url, "https://www.gsmarena.com/tecno_camon_40_pro-13696.php");
  assert.equal(elegirFicha([RESULTADOS[0]], "Tecno", "Camon 40 Pro"), null);
  assert.equal(elegirFicha([{ ...RESULTADOS[2], url: "https://otro.com/x.php" }], "Tecno", "Camon 40 Pro"), null);
  assert.equal(elegirFicha([{ ...RESULTADOS[2], availability: { readyToLicense: false } }], "Tecno", "Camon 40 Pro"), null);
});

test("limpia la página: deja el modelo y la tabla, quita menús y enlaces", () => {
  const pagina =
    "[![GSMArena.com](https://fdn.gsmarena.com/logo.gif) GSMArena.com](/)\n\n- [Home](/)\n- [News](news.php3)\n\nADVERTISEMENT\n\n" +
    "# Tecno Camon 40 Pro\n\n[![Tecno Camon 40 Pro MORE PICTURES](https://fdn2.gsmarena.com/vv/bigpic/x.jpg)](x-pictures.php)\n\n" +
    "Display [Type](glossary.php3?term=display-type) AMOLED, 144Hz\n\nMemory [Internal](glossary.php3?term=dynamic-memory) 256GB 8GB RAM\n\n" +
    "Disclaimer. We can not guarantee that the information on this page is 100% correct.\n\n- [Compare](compare.php3)\n- [Opinions](o.php)";
  const limpio = limpiarFicha(pagina);
  assert.ok(limpio.startsWith("# Tecno Camon 40 Pro"));
  assert.match(limpio, /Display Type AMOLED, 144Hz/);
  assert.match(limpio, /Memory Internal 256GB 8GB RAM/);
  assert.doesNotMatch(limpio, /glossary|News|bigpic|ADVERTISEMENT|Opinions/);
});

test("TollBit: busca gratis, pide la licencia de resumen y trae la página como agente empenosapp", async () => {
  const llamadas: { url: string; init?: RequestInit }[] = [];
  const falso = async (url: string | URL, init?: RequestInit): Promise<Response> => {
    const u = String(url);
    llamadas.push({ url: u, init });
    if (u.includes("/dev/v2/search")) return Response.json({ items: RESULTADOS });
    if (u.includes("/tokens/content")) return Response.json({ token: "tok-123" });
    return Response.json([{ content: { header: "", main: "menu\n\n# Tecno Camon 40 Pro\n\nMemory 8GB RAM" } }]);
  };
  const fuente = new FuenteTollbit("clave-secreta", falso);
  const ficha = await fuente.buscar("Tecno", "Camon 40 Pro");

  assert.deepEqual(ficha, { titulo: "Tecno Camon 40 Pro", url: "https://www.gsmarena.com/tecno_camon_40_pro_5g-13695.php", texto: "# Tecno Camon 40 Pro\n\nMemory 8GB RAM" });
  const [buscar, token, pagina] = llamadas;
  assert.match(buscar.url, /properties=gsmarena\.com/);
  assert.match(buscar.url, /q=Tecno\+Camon\+40\+Pro|q=Tecno%20Camon%2040%20Pro/);
  assert.equal(new Headers(buscar.init?.headers).get("TollbitKey"), "clave-secreta");
  const pedido = JSON.parse(String(token.init?.body)) as Record<string, unknown>;
  assert.equal(pedido.url, "www.gsmarena.com/tecno_camon_40_pro_5g-13695.php");
  assert.equal(pedido.userAgent, "empenosapp");
  assert.equal(pedido.licenseType, "ON_DEMAND_LICENSE");
  assert.ok(Number(pedido.maxPriceMicros) <= 10_000, "nunca más de 1 centavo de dólar por página");
  assert.equal(pagina.url, "https://tollbit.gsmarena.com/tecno_camon_40_pro_5g-13695.php");
  const cabeceras = new Headers(pagina.init?.headers);
  assert.equal(cabeceras.get("Tollbit-Token"), "tok-123");
  assert.equal(cabeceras.get("User-Agent"), "empenosapp");
  assert.equal(cabeceras.get("TollbitKey"), null, "la clave nunca va al sitio de la página");
});

test("TollBit: si la búsqueda no trae ficha no paga nada", async () => {
  const urls: string[] = [];
  const falso = async (url: string | URL): Promise<Response> => {
    urls.push(String(url));
    return Response.json({ items: [] });
  };
  assert.equal(await new FuenteTollbit("k", falso).buscar("Tecno", "Nada"), null);
  assert.equal(urls.length, 1);
});

test("TollBit y la IA se activan con sus claves", () => {
  assert.equal(crearFuenteDesdeEntorno({}), null);
  assert.ok(crearFuenteDesdeEntorno({ TOLLBIT_CLAVE: "x" }) instanceof FuenteTollbit);
  assert.equal(crearRespondedorDesdeEntorno({}), null);
  assert.ok(crearRespondedorDesdeEntorno({ NVIDIA_CLAVE: "x" }) instanceof RespondedorNvidia);
});

test("la IA recibe la ficha y la pregunta, y se le pide no copiar la página", async () => {
  let cuerpo: Record<string, unknown> = {};
  const falso = async (_url: string | URL, init?: RequestInit): Promise<Response> => {
    cuerpo = JSON.parse(String(init?.body)) as Record<string, unknown>;
    return Response.json({ choices: [{ message: { content: "<think>mmm</think>Trae 8 GB de RAM." } }] });
  };
  const respuesta = await new RespondedorNvidia("k", "modelo-x", falso).responder("¿Cuánta RAM?", FICHA);
  assert.equal(respuesta, "Trae 8 GB de RAM.");
  const mensajes = JSON.stringify(cuerpo.messages);
  assert.match(mensajes, /256GB 8GB RAM/);
  assert.match(mensajes, /Cuánta RAM/);
  assert.match(mensajes, /español/);
  assert.match(mensajes, /no copies/i);
});
