import { test } from "node:test";
import assert from "node:assert/strict";
import type { AddressInfo } from "node:net";
import { crearServidor, type Seguridad } from "../src/app.ts";
import { leerSeguridad } from "../src/seguridad.ts";
import { ProveedorMemoria } from "../src/proveedor.ts";
import { RespondedorMemoria } from "../src/preguntas.ts";
import type { Ficha, FuenteFichas } from "../src/gsmarena.ts";

const FICHA: Ficha = { titulo: "Tecno Spark 20", url: "https://www.gsmarena.com/x.php", texto: "8GB RAM" };
class FuenteFija implements FuenteFichas {
  async buscar(): Promise<Ficha | null> {
    return FICHA;
  }
}

async function arrancar(seguridad: Seguridad) {
  const servidor = crearServidor(
    new ProveedorMemoria(),
    null,
    { fuente: new FuenteFija(), respondedor: new RespondedorMemoria("8 GB.") },
    seguridad,
  );
  await new Promise<void>((r) => servidor.listen(0, "127.0.0.1", () => r()));
  const { port } = servidor.address() as AddressInfo;
  return { url: `http://127.0.0.1:${port}`, cerrar: () => new Promise<void>((r) => servidor.close(() => r())) };
}

function preguntar(url: string, clave?: string) {
  const headers: Record<string, string> = { "Content-Type": "application/json" };
  if (clave !== undefined) headers["X-Clave-App"] = clave;
  return fetch(`${url}/telefono/preguntar`, {
    method: "POST",
    headers,
    body: JSON.stringify({ marca: "Tecno", modelo: "Spark 20", pregunta: "¿RAM?" }),
  });
}

test("con clave de la app, rechaza pedidos sin la clave o con otra", async () => {
  const s = await arrancar({ claveApp: "clave-de-prueba-larga", limiteDia: 50 });
  try {
    assert.equal((await preguntar(s.url)).status, 401);
    assert.equal((await preguntar(s.url, "otra")).status, 401);
    const imei = await fetch(`${s.url}/imei/consulta`, { method: "POST", body: JSON.stringify({ imei: "356938035643809" }) });
    assert.equal(imei.status, 401);
    assert.equal((await preguntar(s.url, "clave-de-prueba-larga")).status, 200);
  } finally {
    await s.cerrar();
  }
});

test("sin clave configurada funciona como antes (para el computador)", async () => {
  const s = await arrancar({ claveApp: null, limiteDia: 50 });
  try {
    assert.equal((await preguntar(s.url)).status, 200);
  } finally {
    await s.cerrar();
  }
});

test("al pasar el límite del día responde 429 con un mensaje claro", async () => {
  const s = await arrancar({ claveApp: "k".repeat(20), limiteDia: 2 });
  try {
    assert.equal((await preguntar(s.url, "k".repeat(20))).status, 200);
    assert.equal((await preguntar(s.url, "k".repeat(20))).status, 200);
    const tercera = await preguntar(s.url, "k".repeat(20));
    assert.equal(tercera.status, 429);
    assert.match(String(((await tercera.json()) as { error: string }).error), /límite de hoy/);
  } finally {
    await s.cerrar();
  }
});

test("GET / responde que el servidor está vivo, sin pedir clave", async () => {
  const s = await arrancar({ claveApp: "k".repeat(20), limiteDia: 2 });
  try {
    const r = await fetch(`${s.url}/`);
    assert.equal(r.status, 200);
    assert.deepEqual(await r.json(), { ok: true });
  } finally {
    await s.cerrar();
  }
});

test("leerSeguridad toma APP_CLAVE y LIMITE_DIA, y no acepta claves cortas", () => {
  assert.deepEqual(leerSeguridad({ APP_CLAVE: "a".repeat(24), LIMITE_DIA: "10" }), { claveApp: "a".repeat(24), limiteDia: 10 });
  assert.deepEqual(leerSeguridad({}), { claveApp: null, limiteDia: 60 });
  assert.throws(() => leerSeguridad({ APP_CLAVE: "corta" }), /al menos 20/);
});
