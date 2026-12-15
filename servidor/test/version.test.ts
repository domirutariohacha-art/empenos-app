import { test } from "node:test";
import assert from "node:assert/strict";
import type { AddressInfo } from "node:net";
import { crearServidor } from "../src/app.ts";
import { ProveedorMemoria } from "../src/proveedor.ts";
import { VersionesMemoria, leerVersion, type FuenteVersiones } from "../src/versiones.ts";

const CLAVE = "clave-de-prueba-larga";

async function arrancar(versiones: FuenteVersiones | null) {
  const servidor = crearServidor(new ProveedorMemoria(), null, undefined, { claveApp: CLAVE, limiteDia: 5 }, versiones);
  await new Promise<void>((r) => servidor.listen(0, "127.0.0.1", () => r()));
  const { port } = servidor.address() as AddressInfo;
  return { url: `http://127.0.0.1:${port}`, cerrar: () => new Promise<void>((r) => servidor.close(() => r())) };
}

const VERSION = {
  versionCode: 7,
  versionName: "1.7",
  archivo: "empenos-7.apk",
  sha256: "a".repeat(64),
  tamano: 21_000_000,
  notas: "Placas de Venezuela",
};

test("da la última versión con un enlace de descarga que vence", async () => {
  const s = await arrancar(new VersionesMemoria(VERSION, "https://almacen.example/firmado?token=x"));
  try {
    const r = await fetch(`${s.url}/app/version`, { headers: { "X-Clave-App": CLAVE } });
    assert.equal(r.status, 200);
    assert.deepEqual(await r.json(), {
      versionCode: 7,
      versionName: "1.7",
      sha256: "a".repeat(64),
      tamano: 21_000_000,
      notas: "Placas de Venezuela",
      url: "https://almacen.example/firmado?token=x",
    });
  } finally {
    await s.cerrar();
  }
});

test("sin la clave de la app no dice nada de la versión", async () => {
  const s = await arrancar(new VersionesMemoria(VERSION, "https://almacen.example/x"));
  try {
    const r = await fetch(`${s.url}/app/version`);
    assert.equal(r.status, 401);
  } finally {
    await s.cerrar();
  }
});

test("no gasta el límite diario de consultas pagadas", async () => {
  const s = await arrancar(new VersionesMemoria(VERSION, "https://almacen.example/x"));
  try {
    for (let i = 0; i < 8; i++) {
      const r = await fetch(`${s.url}/app/version`, { headers: { "X-Clave-App": CLAVE } });
      assert.equal(r.status, 200);
    }
  } finally {
    await s.cerrar();
  }
});

test("sin almacén configurado responde 503", async () => {
  const s = await arrancar(null);
  try {
    const r = await fetch(`${s.url}/app/version`, { headers: { "X-Clave-App": CLAVE } });
    assert.equal(r.status, 503);
  } finally {
    await s.cerrar();
  }
});

test("si todavía no hay ninguna versión publicada responde 404", async () => {
  const s = await arrancar(new VersionesMemoria(null, ""));
  try {
    const r = await fetch(`${s.url}/app/version`, { headers: { "X-Clave-App": CLAVE } });
    assert.equal(r.status, 404);
  } finally {
    await s.cerrar();
  }
});

test("leerVersion acepta el archivo bueno y rechaza uno dañado", () => {
  assert.deepEqual(leerVersion(JSON.stringify(VERSION)), VERSION);
  assert.equal(leerVersion("{}"), null);
  assert.equal(leerVersion("no es json"), null);
  assert.equal(leerVersion(JSON.stringify({ ...VERSION, archivo: "../otra/cosa.apk" })), null);
  assert.equal(leerVersion(JSON.stringify({ ...VERSION, sha256: "corto" })), null);
});
