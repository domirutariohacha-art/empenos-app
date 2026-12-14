// Convierte la base TAC moderna (github.com/MoazEb/tac-database, licencia MIT) al archivo de la app:
//   node herramientas/convertir_tac_moderna.mjs <tac_full.csv> app/src/main/assets/tac_moderna.tsv
// Formato de salida (compacto, cada modelo se escribe una sola vez):
//   @marca<TAB>modelo     define el modelo número 0, 1, 2... en orden
//   tac<TAB>número        el TAC apunta a uno de esos modelos
import { readFileSync, writeFileSync } from "node:fs";

const [entrada, salida] = process.argv.slice(2);
if (!entrada || !salida) {
  console.error("Uso: node herramientas/convertir_tac_moderna.mjs <tac_full.csv> <salida.tsv>");
  process.exit(1);
}

/** Separa una línea de CSV respetando los campos entre comillas. */
function campos(linea) {
  const res = [];
  let actual = "";
  let entreComillas = false;
  for (let i = 0; i < linea.length; i++) {
    const c = linea[i];
    if (entreComillas) {
      if (c === '"' && linea[i + 1] === '"') { actual += '"'; i++; }
      else if (c === '"') entreComillas = false;
      else actual += c;
    } else if (c === '"') entreComillas = true;
    else if (c === ",") { res.push(actual); actual = ""; }
    else actual += c;
  }
  res.push(actual);
  return res;
}

// Submarcas que la gente conoce por la marca dueña.
const MARCA_DUENA = { REDMI: "XIAOMI", POCO: "XIAOMI" };
const ESPECIALES = { IPHONE: "iPhone", IPAD: "iPad", IOS: "iOS", LG: "LG", HTC: "HTC", ZTE: "ZTE", TCL: "TCL", BLU: "BLU", HMD: "HMD", "5G": "5G", "4G": "4G", LTE: "LTE", FE: "FE", SE: "SE", XL: "XL" };

/** "CAMON 40 PRO 5G" → "Camon 40 Pro 5G". Las palabras con números quedan en mayúscula (A15, 13R). */
function bonito(texto) {
  return texto
    .split(" ")
    .filter(Boolean)
    .map((p) => ESPECIALES[p] ?? (/\d/.test(p) ? p : p.charAt(0) + p.slice(1).toLowerCase()))
    .join(" ");
}

const limpio = (t) => (t ?? "").replace(/[\t\r\n]/g, " ").replace(/\s+/g, " ").trim();

const modelos = new Map(); // "marca\tmodelo" -> número
const tacs = new Map(); // tac -> número
for (const linea of readFileSync(entrada, "utf8").split(/\r?\n/).slice(1)) {
  if (!linea.trim()) continue;
  const [marcaCruda, tacCrudo, specs] = campos(linea).map(limpio);
  if (!/^\d{1,8}$/.test(tacCrudo) || !marcaCruda || !specs) continue; // salta separadores como OLD_PHONES,,
  const tac = tacCrudo.padStart(8, "0");
  if (tacs.has(tac)) continue;

  const marcaMayus = marcaCruda.toUpperCase();
  const duena = MARCA_DUENA[marcaMayus] ?? marcaMayus;
  const partes = specs.split(",").map(limpio);
  // El nombre comercial es la primera parte; se le quita la marca del comienzo.
  const quitarMarca = (t) => t.toUpperCase().startsWith(duena + " ") ? t.slice(duena.length + 1) : t.toUpperCase() === duena ? "" : t;
  let modelo = quitarMarca(partes[0] ?? "");
  if (!modelo && partes[1]) modelo = quitarMarca(partes[1].toUpperCase().replace(/^\S+\s+/, (m) => (m.trim() === duena ? "" : m)));
  const marca = bonito(duena);
  modelo = bonito(modelo.toUpperCase()).slice(0, 60);

  const clave = `${marca}\t${modelo}`;
  if (!modelos.has(clave)) modelos.set(clave, modelos.size);
  tacs.set(tac, modelos.get(clave));
}

const lineas = [
  "# TAC database (c) 2026 Moaz Ebrahem - https://github.com/MoazEb/tac-database",
  "# Licencia MIT: se permite usar, copiar y modificar siempre que se incluya este aviso.",
  "# THE SOFTWARE IS PROVIDED \"AS IS\", WITHOUT WARRANTY OF ANY KIND.",
  ...[...modelos.keys()].map((m) => `@${m}`),
  ...[...tacs.keys()].sort().map((t) => `${t}\t${tacs.get(t)}`),
];
writeFileSync(salida, lineas.join("\n") + "\n", "utf8");
console.log(`${tacs.size} TAC y ${modelos.size} modelos escritos en ${salida}`);
