import { test } from "node:test";
import assert from "node:assert/strict";
import http from "node:http";
import type { AddressInfo } from "node:net";
import { crearServidor } from "../src/app.ts";
import {
  ProveedorHttp,
  ProveedorMemoria,
  crearProveedorDesdeEntorno,
  type EstadoProveedor,
  type ProveedorImei,
} from "../src/proveedor.ts";

const IMEI_VALIDO = "490154203237518";

async function arrancar(proveedor: ProveedorImei): Promise<{ url: string; cerrar: () => Promise<void> }> {
  const servidor = crearServidor(proveedor);
  await new Promise<void>((resolver) => servidor.listen(0, "127.0.0.1", () => resolver()));
  const { port } = servidor.address() as AddressInfo;
  return {
    url: `http://127.0.0.1:${port}`,
    cerrar: () => new Promise<void>((resolver) => servidor.close(() => resolver())),
  };
}

async function consultar(url: string, cuerpo: unknown): Promise<{ status: number; json: Record<string, unknown> }> {
  const respuesta = await fetch(`${url}/imei/consulta`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: typeof cuerpo === "string" ? cuerpo : JSON.stringify(cuerpo),
  });
  return { status: respuesta.status, json: (await respuesta.json()) as Record<string, unknown> };
}

class ProveedorContador implements ProveedorImei {
  llamadas = 0;

  async consultar(): Promise<EstadoProveedor> {
    this.llamadas++;
    return "LIMPIO";
  }
}

class ProveedorCaido implements ProveedorImei {
  async consultar(): Promise<EstadoProveedor> {
    throw new Error("clave-secreta-que-no-debe-salir");
  }
}

test("responde LIMPIO cuando el proveedor no reporta el IMEI", async () => {
  const servidor = await arrancar(new ProveedorMemoria());
  try {
    const res = await consultar(servidor.url, { imei: IMEI_VALIDO });
    assert.equal(res.status, 200);
    assert.deepEqual(res.json, { estado: "LIMPIO" });
  } finally {
    await servidor.cerrar();
  }
});

test("responde ROBADO cuando el proveedor lo reporta", async () => {
  const servidor = await arrancar(new ProveedorMemoria(new Map([[IMEI_VALIDO, "ROBADO"]])));
  try {
    const res = await consultar(servidor.url, { imei: IMEI_VALIDO });
    assert.deepEqual(res.json, { estado: "ROBADO" });
  } finally {
    await servidor.cerrar();
  }
});

test("responde BLOQUEADO_MORA cuando el proveedor lo reporta", async () => {
  const servidor = await arrancar(new ProveedorMemoria(new Map([[IMEI_VALIDO, "BLOQUEADO_MORA"]])));
  try {
    const res = await consultar(servidor.url, { imei: IMEI_VALIDO });
    assert.deepEqual(res.json, { estado: "BLOQUEADO_MORA" });
  } finally {
    await servidor.cerrar();
  }
});

test("acepta espacios y guiones en el IMEI", async () => {
  const servidor = await arrancar(new ProveedorMemoria());
  try {
    const res = await consultar(servidor.url, { imei: "490154-203237 518" });
    assert.equal(res.status, 200);
  } finally {
    await servidor.cerrar();
  }
});

test("rechaza un IMEI con dígito de control incorrecto sin llamar al proveedor", async () => {
  const contador = new ProveedorContador();
  const servidor = await arrancar(contador);
  try {
    const res = await consultar(servidor.url, { imei: "490154203237519" });
    assert.equal(res.status, 400);
    assert.equal(contador.llamadas, 0);
  } finally {
    await servidor.cerrar();
  }
});

test("rechaza un IMEI con letras", async () => {
  const servidor = await arrancar(new ProveedorMemoria());
  try {
    const res = await consultar(servidor.url, { imei: "49015420323751A" });
    assert.equal(res.status, 400);
  } finally {
    await servidor.cerrar();
  }
});

test("rechaza un cuerpo sin el campo imei", async () => {
  const servidor = await arrancar(new ProveedorMemoria());
  try {
    const res = await consultar(servidor.url, { otro: 1 });
    assert.equal(res.status, 400);
  } finally {
    await servidor.cerrar();
  }
});

test("rechaza un cuerpo que no es JSON", async () => {
  const servidor = await arrancar(new ProveedorMemoria());
  try {
    const res = await consultar(servidor.url, "no es json");
    assert.equal(res.status, 400);
  } finally {
    await servidor.cerrar();
  }
});

test("si el proveedor falla responde 502 sin filtrar el detalle del error", async () => {
  const servidor = await arrancar(new ProveedorCaido());
  try {
    const res = await consultar(servidor.url, { imei: IMEI_VALIDO });
    assert.equal(res.status, 502);
    assert.equal(JSON.stringify(res.json).includes("clave-secreta"), false);
  } finally {
    await servidor.cerrar();
  }
});

test("una ruta que no existe responde 404", async () => {
  const servidor = await arrancar(new ProveedorMemoria());
  try {
    const res = await fetch(`${servidor.url}/otra-ruta`);
    assert.equal(res.status, 404);
  } finally {
    await servidor.cerrar();
  }
});

test("el proveedor HTTP envía la clave en la cabecera y mapea la respuesta", async () => {
  let cabeceraRecibida = "";
  const proveedorExterno = http.createServer((req, res) => {
    cabeceraRecibida = req.headers.authorization ?? "";
    res.writeHead(200, { "Content-Type": "application/json" });
    res.end(JSON.stringify({ estado: "ROBADO" }));
  });
  await new Promise<void>((resolver) => proveedorExterno.listen(0, "127.0.0.1", () => resolver()));
  const { port } = proveedorExterno.address() as AddressInfo;
  try {
    const proveedor = new ProveedorHttp(`http://127.0.0.1:${port}/consulta`, "clave-prueba");
    const estado = await proveedor.consultar(IMEI_VALIDO);
    assert.equal(estado, "ROBADO");
    assert.equal(cabeceraRecibida, "Bearer clave-prueba");
  } finally {
    await new Promise<void>((resolver) => proveedorExterno.close(() => resolver()));
  }
});

test("sin variables de entorno del proveedor, el servidor no arranca", () => {
  assert.throws(() => crearProveedorDesdeEntorno({}), /PROVEEDOR_URL/);
});

test("con PROVEEDOR_MODO=memoria usa el proveedor de prueba", () => {
  assert.ok(crearProveedorDesdeEntorno({ PROVEEDOR_MODO: "memoria" }) instanceof ProveedorMemoria);
});
