import { test } from "node:test";
import assert from "node:assert/strict";
import type { AddressInfo } from "node:net";
import { crearServidor } from "../src/app.ts";
import { ProveedorMemoria } from "../src/proveedor.ts";
import { LogosMemoria, type FuenteLogos } from "../src/logos.ts";

const CLAVE = "clave-de-prueba-larga";
// Un PNG empieza siempre con estos 8 bytes.
const PNG = Buffer.concat([Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]), Buffer.from("resto del logo")]);

async function arrancar(logos: FuenteLogos | null) {
  const servidor = crearServidor(new ProveedorMemoria(), null, undefined, { claveApp: CLAVE, limiteDia: 2 }, null, logos);
  await new Promise<void>((r) => servidor.listen(0, "127.0.0.1", () => r()));
  const { port } = servidor.address() as AddressInfo;
  return { url: `http://127.0.0.1:${port}`, cerrar: () => new Promise<void>((r) => servidor.close(() => r())) };
}

const conClave = { "X-Clave-App": CLAVE };

test("sube un logo y luego aparece en la lista con su enlace", async () => {
  const logos = new LogosMemoria();
  const s = await arrancar(logos);
  try {
    const subida = await fetch(`${s.url}/logos/blu.png`, { method: "PUT", headers: { ...conClave, "Content-Type": "image/png" }, body: PNG });
    assert.equal(subida.status, 200);
    assert.deepEqual(logos.archivos.get("blu.png"), PNG);
    const lista = await fetch(`${s.url}/logos`, { headers: conClave });
    assert.equal(lista.status, 200);
    const { logos: dados } = (await lista.json()) as { logos: { nombre: string; version: string; url: string }[] };
    assert.equal(dados.length, 1);
    assert.equal(dados[0].nombre, "blu.png");
    assert.equal(dados[0].url, "https://almacen.example/logos/blu.png?firmado");
    assert.ok(dados[0].version.length > 0);
  } finally {
    await s.cerrar();
  }
});

test("borra un logo", async () => {
  const logos = new LogosMemoria();
  logos.archivos.set("blu.png", PNG);
  const s = await arrancar(logos);
  try {
    const r = await fetch(`${s.url}/logos/blu.png`, { method: "DELETE", headers: conClave });
    assert.equal(r.status, 200);
    assert.equal(logos.archivos.has("blu.png"), false);
  } finally {
    await s.cerrar();
  }
});

test("solo acepta nombres sencillos y archivos PNG pequeños", async () => {
  const logos = new LogosMemoria();
  const s = await arrancar(logos);
  try {
    for (const nombre of ["..%2Fultima.json", "Blu.png", "blu.jpg", "empenos-4.apk", "a%2Fb.png"]) {
      const r = await fetch(`${s.url}/logos/${nombre}`, { method: "PUT", headers: conClave, body: PNG });
      assert.equal(r.status, 400, nombre);
    }
    const noPng = await fetch(`${s.url}/logos/blu.png`, { method: "PUT", headers: conClave, body: Buffer.from("<html>") });
    assert.equal(noPng.status, 400);
    const grande = await fetch(`${s.url}/logos/blu.png`, { method: "PUT", headers: conClave, body: Buffer.concat([PNG, Buffer.alloc(400_000)]) });
    assert.equal(grande.status, 413);
    assert.equal(logos.archivos.size, 0);
  } finally {
    await s.cerrar();
  }
});

test("sin la clave de la app no se ven ni se tocan los logos", async () => {
  const logos = new LogosMemoria();
  logos.archivos.set("blu.png", PNG);
  const s = await arrancar(logos);
  try {
    assert.equal((await fetch(`${s.url}/logos`)).status, 401);
    assert.equal((await fetch(`${s.url}/logos/blu.png`, { method: "DELETE" })).status, 401);
    assert.equal(logos.archivos.has("blu.png"), true);
  } finally {
    await s.cerrar();
  }
});

test("no gasta el límite diario de consultas pagadas", async () => {
  const s = await arrancar(new LogosMemoria());
  try {
    for (let i = 0; i < 5; i++) {
      assert.equal((await fetch(`${s.url}/logos`, { headers: conClave })).status, 200);
    }
  } finally {
    await s.cerrar();
  }
});

test("sin Supabase configurado responde 503", async () => {
  const s = await arrancar(null);
  try {
    assert.equal((await fetch(`${s.url}/logos`, { headers: conClave })).status, 503);
  } finally {
    await s.cerrar();
  }
});
