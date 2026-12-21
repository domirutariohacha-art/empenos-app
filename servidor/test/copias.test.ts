import { test } from "node:test";
import assert from "node:assert/strict";
import type { AddressInfo } from "node:net";
import { crearServidor } from "../src/app.ts";
import { ProveedorMemoria } from "../src/proveedor.ts";
import { CopiasMemoria, type Copias } from "../src/copias.ts";

const CLAVE = "clave-de-prueba-larga";
const conClave = { "X-Clave-App": CLAVE };
const deAna = { ...conClave, Authorization: "Bearer token-ana" };
const deBeto = { ...conClave, Authorization: "Bearer token-beto" };

function copiasDePrueba(): Copias & { fuente: CopiasMemoria } {
  const fuente = new CopiasMemoria();
  const sesion = { usuario: async (t: string) => ({ "token-ana": "ana", "token-beto": "beto" })[t] ?? null };
  return { fuente, sesion };
}

async function arrancar(copias: Copias | null) {
  const servidor = crearServidor(new ProveedorMemoria(), null, undefined, { claveApp: CLAVE, limiteDia: 2 }, null, null, copias);
  await new Promise<void>((r) => servidor.listen(0, "127.0.0.1", () => r()));
  const { port } = servidor.address() as AddressInfo;
  return { url: `http://127.0.0.1:${port}`, cerrar: () => new Promise<void>((r) => servidor.close(() => r())) };
}

const subir = (url: string, ruta: string, datos: Buffer | string, cabeceras = deAna) =>
  fetch(`${url}${ruta}`, { method: "PUT", headers: { ...cabeceras, "Content-Type": "application/octet-stream" }, body: datos });

test("sin token responde 401 y pide volver a vincular", async () => {
  const s = await arrancar(copiasDePrueba());
  try {
    const r = await fetch(`${s.url}/copias`, { headers: conClave });
    assert.equal(r.status, 401);
    assert.deepEqual(await r.json(), { error: "Vuelve a vincular Google" });
    const otro = await fetch(`${s.url}/copias`, { headers: { ...conClave, Authorization: "Bearer falso" } });
    assert.equal(otro.status, 401);
  } finally {
    await s.cerrar();
  }
});

test("sin supabase responde 503", async () => {
  const s = await arrancar(null);
  try {
    const r = await fetch(`${s.url}/copias`, { headers: deAna });
    assert.equal(r.status, 503);
  } finally {
    await s.cerrar();
  }
});

test("subir y bajar un archivo devuelve los mismos bytes", async () => {
  const s = await arrancar(copiasDePrueba());
  try {
    const datos = Buffer.from([0, 1, 2, 250, 255, 7]);
    assert.equal((await subir(s.url, "/copias/archivo/foto-1.jpg", datos)).status, 200);
    const r = await fetch(`${s.url}/copias/archivo/foto-1.jpg`, { headers: deAna });
    assert.equal(r.status, 200);
    assert.deepEqual(Buffer.from(await r.arrayBuffer()), datos);
    const falta = await fetch(`${s.url}/copias/archivo/otra.jpg`, { headers: deAna });
    assert.equal(falta.status, 404);
  } finally {
    await s.cerrar();
  }
});

test("token de otro no ve las copias de ana", async () => {
  const c = copiasDePrueba();
  const s = await arrancar(c);
  try {
    await subir(s.url, "/copias/archivo/foto-1.jpg", "x");
    await subir(s.url, "/copias/llave/aaaaaaaaaaaa", "{}");
    const r = await fetch(`${s.url}/copias`, { headers: deBeto });
    assert.deepEqual(await r.json(), { bases: [], archivos: [], llaves: [], espacio: 0 });
    const bajar = await fetch(`${s.url}/copias/archivo/foto-1.jpg`, { headers: deBeto });
    assert.equal(bajar.status, 404);
  } finally {
    await s.cerrar();
  }
});

test("nombre con barra o puntos dobles responde 400", async () => {
  const s = await arrancar(copiasDePrueba());
  try {
    assert.equal((await subir(s.url, "/copias/archivo/..%2Fx", "x")).status, 400);
    assert.equal((await subir(s.url, "/copias/archivo/a/b", "x")).status, 400);
    assert.equal((await subir(s.url, "/copias/base/hoy", "x")).status, 400);
    assert.equal((await subir(s.url, "/copias/base/20261201-000001", "x")).status, 400);
    assert.equal((await subir(s.url, "/copias/llave/ABC", "x")).status, 400);
  } finally {
    await s.cerrar();
  }
});

test("archivo de mas de 3 MB responde 413", async () => {
  const s = await arrancar(copiasDePrueba());
  try {
    const r = await subir(s.url, "/copias/archivo/grande.jpg", Buffer.alloc(3_000_001));
    assert.equal(r.status, 413);
  } finally {
    await s.cerrar();
  }
});

test("cada llave se guarda por su id y una nueva no pisa la vieja", async () => {
  const s = await arrancar(copiasDePrueba());
  try {
    assert.equal((await fetch(`${s.url}/copias/llave/aaaaaaaaaaaa`, { headers: deAna })).status, 404);
    assert.equal((await subir(s.url, "/copias/llave/aaaaaaaaaaaa", "vieja")).status, 200);
    assert.equal((await subir(s.url, "/copias/llave/bbbbbbbbbbbb", "nueva")).status, 200);
    const r = await fetch(`${s.url}/copias/llave/aaaaaaaaaaaa`, { headers: deAna });
    assert.equal(await r.text(), "vieja");
    const estado = (await (await fetch(`${s.url}/copias`, { headers: deAna })).json()) as { llaves: string[] };
    assert.deepEqual(estado.llaves, ["aaaaaaaaaaaa", "bbbbbbbbbbbb"]);
  } finally {
    await s.cerrar();
  }
});

test("la octava base borra la mas vieja y los archivos que ya nadie usa", async () => {
  const c = copiasDePrueba();
  const s = await arrancar(c);
  try {
    await subir(s.url, "/copias/archivo/vieja.jpg", "v");
    for (let i = 1; i <= 8; i++) {
      await subir(s.url, `/copias/archivo/f${i}.jpg`, `f${i}`);
      const usa = i === 1 ? ["vieja.jpg", "f1.jpg"] : [`f${i}.jpg`, "f1.jpg"];
      const id = i === 1 ? "aaaaaaaaaaaa" : "bbbbbbbbbbbb";
      if (i <= 2) await subir(s.url, `/copias/llave/${id}`, id);
      assert.equal((await subir(s.url, `/copias/lista/20261201-00000${i}-${id}`, JSON.stringify(usa))).status, 200);
      assert.equal((await subir(s.url, `/copias/base/20261201-00000${i}-${id}`, `base${i}`)).status, 200);
    }
    const estado = (await (await fetch(`${s.url}/copias`, { headers: deAna })).json()) as {
      bases: { nombre: string; tamano: number }[];
      archivos: string[];
      llaves: string[];
      espacio: number;
    };
    assert.deepEqual(
      estado.bases.map((b) => b.nombre),
      [8, 7, 6, 5, 4, 3, 2].map((i) => `20261201-00000${i}-bbbbbbbbbbbb`),
    );
    // La llave que ya no usa ninguna base se borra; la que se usa queda.
    assert.deepEqual(estado.llaves, ["bbbbbbbbbbbb"]);
    assert.ok(!estado.archivos.includes("vieja.jpg"));
    assert.ok(estado.archivos.includes("f1.jpg"));
    assert.ok(estado.archivos.includes("f8.jpg"));
    assert.ok(estado.espacio > 0);
    assert.equal((await fetch(`${s.url}/copias/base/20261201-000001-aaaaaaaaaaaa`, { headers: deAna })).status, 404);
    const ultima = await fetch(`${s.url}/copias/base/20261201-000008-bbbbbbbbbbbb`, { headers: deAna });
    assert.equal(await ultima.text(), "base8");
  } finally {
    await s.cerrar();
  }
});

test("si una base que queda no tiene lista no se borra ningun archivo", async () => {
  const s = await arrancar(copiasDePrueba());
  try {
    await subir(s.url, "/copias/archivo/suelta.jpg", "s");
    await subir(s.url, "/copias/base/20261201-000001-aaaaaaaaaaaa", "b");
    const estado = (await (await fetch(`${s.url}/copias`, { headers: deAna })).json()) as { archivos: string[] };
    assert.deepEqual(estado.archivos, ["suelta.jpg"]);
  } finally {
    await s.cerrar();
  }
});
