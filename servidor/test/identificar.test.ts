import { test } from "node:test";
import assert from "node:assert/strict";
import http from "node:http";
import type { AddressInfo } from "node:net";
import { crearServidor } from "../src/app.ts";
import { ProveedorMemoria } from "../src/proveedor.ts";
import {
  IdentificadorMemoria,
  IdentificadorNvidia,
  crearIdentificadorDesdeEntorno,
  leerRespuestaModelo,
  type Articulo,
  type IdentificadorArticulo,
} from "../src/identificador.ts";

// Unos bytes cualquiera en base64: el servidor no abre la imagen, solo la reenvía.
const FOTO = Buffer.alloc(300, 7).toString("base64");

async function arrancar(identificador: IdentificadorArticulo | null) {
  const servidor = crearServidor(new ProveedorMemoria(), identificador);
  await new Promise<void>((resolver) => servidor.listen(0, "127.0.0.1", () => resolver()));
  const { port } = servidor.address() as AddressInfo;
  return {
    url: `http://127.0.0.1:${port}`,
    cerrar: () => new Promise<void>((resolver) => servidor.close(() => resolver())),
  };
}

async function identificar(url: string, cuerpo: unknown) {
  const respuesta = await fetch(`${url}/articulo/identificar`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(cuerpo),
  });
  return { status: respuesta.status, json: (await respuesta.json()) as Record<string, unknown> };
}

class IdentificadorCaido implements IdentificadorArticulo {
  async identificar(): Promise<Articulo> {
    throw new Error("nvapi-clave-secreta");
  }
}

test("devuelve la marca y el modelo que lee de la foto", async () => {
  const servidor = await arrancar(new IdentificadorMemoria({ marca: "Samsung", modelo: "Galaxy A15" }));
  try {
    const res = await identificar(servidor.url, { imagen: FOTO, tipo: "CELULAR" });
    assert.equal(res.status, 200);
    assert.deepEqual(res.json, { marca: "Samsung", modelo: "Galaxy A15" });
  } finally {
    await servidor.cerrar();
  }
});

test("sin IA configurada responde 503 y la consulta de IMEI sigue funcionando", async () => {
  const servidor = await arrancar(null);
  try {
    const res = await identificar(servidor.url, { imagen: FOTO, tipo: "CELULAR" });
    assert.equal(res.status, 503);
    const imei = await fetch(`${servidor.url}/imei/consulta`, {
      method: "POST",
      body: JSON.stringify({ imei: "490154203237518" }),
    });
    assert.equal(imei.status, 200);
  } finally {
    await servidor.cerrar();
  }
});

test("rechaza un tipo de artículo desconocido", async () => {
  const servidor = await arrancar(new IdentificadorMemoria({ marca: "X", modelo: "" }));
  try {
    const res = await identificar(servidor.url, { imagen: FOTO, tipo: "CARRO" });
    assert.equal(res.status, 400);
  } finally {
    await servidor.cerrar();
  }
});

test("rechaza una imagen que no es base64", async () => {
  const servidor = await arrancar(new IdentificadorMemoria({ marca: "X", modelo: "" }));
  try {
    const res = await identificar(servidor.url, { imagen: "esto no es una foto!!", tipo: "MOTO" });
    assert.equal(res.status, 400);
  } finally {
    await servidor.cerrar();
  }
});

test("acepta una foto de unos cientos de KB", async () => {
  const servidor = await arrancar(new IdentificadorMemoria({ marca: "Yamaha", modelo: "FZ 150" }));
  try {
    const grande = Buffer.alloc(400_000, 1).toString("base64");
    const res = await identificar(servidor.url, { imagen: grande, tipo: "MOTO" });
    assert.equal(res.status, 200);
  } finally {
    await servidor.cerrar();
  }
});

test("si la IA falla responde 502 sin filtrar el detalle", async () => {
  const servidor = await arrancar(new IdentificadorCaido());
  try {
    const res = await identificar(servidor.url, { imagen: FOTO, tipo: "CELULAR" });
    assert.equal(res.status, 502);
    assert.equal(JSON.stringify(res.json).includes("nvapi"), false);
  } finally {
    await servidor.cerrar();
  }
});

test("lee el JSON aunque el modelo lo envuelva en texto o en ```", () => {
  assert.deepEqual(leerRespuestaModelo('Claro:\n```json\n{"marca": "Xiaomi", "modelo": "Redmi Note 13"}\n```'), {
    marca: "Xiaomi",
    modelo: "Redmi Note 13",
  });
});

test("descarta el razonamiento entre <think> antes del JSON", () => {
  assert.deepEqual(leerRespuestaModelo('<think>Veo un logo {raro}...</think>{"marca":"Honda","modelo":"CB 190"}'), {
    marca: "Honda",
    modelo: "CB 190",
  });
});

test("con un modelo Nemotron apaga el razonamiento; con otros no manda ese dato", async () => {
  const cuerpos: any[] = [];
  const falso = http.createServer((req, res) => {
    let datos = "";
    req.on("data", (t) => (datos += t));
    req.on("end", () => {
      cuerpos.push(JSON.parse(datos));
      res.writeHead(200, { "Content-Type": "application/json" });
      res.end(JSON.stringify({ choices: [{ message: { content: '{"marca":"","modelo":""}' } }] }));
    });
  });
  await new Promise<void>((resolver) => falso.listen(0, "127.0.0.1", () => resolver()));
  const { port } = falso.address() as AddressInfo;
  try {
    const url = `http://127.0.0.1:${port}/v1/chat/completions`;
    await new IdentificadorNvidia("k", "nvidia/nemotron-3.5-super-vl-120b-a12b", url).identificar(FOTO, "MOTO");
    await new IdentificadorNvidia("k", "google/gemma-3-12b-it", url).identificar(FOTO, "MOTO");
    assert.deepEqual(cuerpos[0].chat_template_kwargs, { enable_thinking: false });
    assert.equal(cuerpos[1].chat_template_kwargs, undefined);
  } finally {
    await new Promise<void>((resolver) => falso.close(() => resolver()));
  }
});

test("si el modelo no reconoce nada devuelve campos vacíos", () => {
  assert.deepEqual(leerRespuestaModelo('{"marca": null, "modelo": "desconocido"}'), { marca: "", modelo: "" });
  assert.deepEqual(leerRespuestaModelo("No puedo ver la imagen"), { marca: "", modelo: "" });
});

test("recorta textos largos que devuelva el modelo", () => {
  const r = leerRespuestaModelo(JSON.stringify({ marca: "A".repeat(200), modelo: "B".repeat(200) }));
  assert.equal(r.marca.length, 40);
  assert.equal(r.modelo.length, 60);
});

test("el identificador de NVIDIA envía la clave, el modelo y la foto, y lee la respuesta", async () => {
  let recibido: { auth: string; cuerpo: any } = { auth: "", cuerpo: null };
  const falso = http.createServer((req, res) => {
    let datos = "";
    req.on("data", (t) => (datos += t));
    req.on("end", () => {
      recibido = { auth: req.headers.authorization ?? "", cuerpo: JSON.parse(datos) };
      res.writeHead(200, { "Content-Type": "application/json" });
      res.end(JSON.stringify({ choices: [{ message: { content: '{"marca":"Motorola","modelo":"Moto G54"}' } }] }));
    });
  });
  await new Promise<void>((resolver) => falso.listen(0, "127.0.0.1", () => resolver()));
  const { port } = falso.address() as AddressInfo;
  try {
    const ia = new IdentificadorNvidia("clave-prueba", "modelo-prueba", `http://127.0.0.1:${port}/v1/chat/completions`);
    const articulo = await ia.identificar(FOTO, "CELULAR");
    assert.deepEqual(articulo, { marca: "Motorola", modelo: "Moto G54" });
    assert.equal(recibido.auth, "Bearer clave-prueba");
    assert.equal(recibido.cuerpo.model, "modelo-prueba");
    const partes = recibido.cuerpo.messages[0].content;
    assert.ok(partes.some((p: any) => p.type === "image_url" && p.image_url.url === `data:image/jpeg;base64,${FOTO}`));
    assert.ok(partes.some((p: any) => p.type === "text" && p.text.includes("celular")));
    // Para un celular también sirve la foto de Ajustes > Acerca del teléfono.
    const pregunta = partes.find((p: any) => p.type === "text").text as string;
    assert.match(pregunta, /Acerca del teléfono/);
  } finally {
    await new Promise<void>((resolver) => falso.close(() => resolver()));
  }
});

test("sin NVIDIA_CLAVE no hay IA, pero el servidor puede arrancar", () => {
  assert.equal(crearIdentificadorDesdeEntorno({}), null);
  assert.ok(crearIdentificadorDesdeEntorno({ NVIDIA_CLAVE: "x" }) instanceof IdentificadorNvidia);
  assert.ok(crearIdentificadorDesdeEntorno({ IA_MODO: "memoria" }) instanceof IdentificadorMemoria);
});
