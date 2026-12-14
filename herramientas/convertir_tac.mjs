// Convierte la base TAC de Osmocom (CSV) al archivo que usa la app:
//   node herramientas/convertir_tac.mjs <tacdb.csv> app/src/main/assets/tac_osmocom.tsv
// La base se descarga de http://tacdb.osmocom.org/export/tacdb.csv (licencia CC-BY-SA 3.0).
// Solo se guarda TAC, marca y modelo; el resto de columnas no se usa.
import { readFileSync, writeFileSync } from "node:fs";

const [entrada, salida] = process.argv.slice(2);
if (!entrada || !salida) {
  console.error("Uso: node herramientas/convertir_tac.mjs <tacdb.csv> <salida.tsv>");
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

const limpio = (t) => (t ?? "").replace(/[\t\r\n]/g, " ").replace(/\s+/g, " ").trim();

const lineas = readFileSync(entrada, "utf8").split(/\r?\n/);
const filas = new Map();
for (const linea of lineas.slice(2)) {
  if (!linea.trim()) continue;
  const [tac, marca, modelo] = campos(linea).map(limpio);
  if (!/^\d{8}$/.test(tac) || !marca) continue;
  filas.set(tac, `${tac}\t${marca}\t${modelo}`);
}

const cabecera = [
  "# Osmocom TAC database, (c) Harald Welte 2016 y colaboradores.",
  "# Licencia CC-BY-SA 3.0 unported: http://creativecommons.org/licenses/by-sa/3.0/",
  "# Fuente: http://tacdb.osmocom.org/ - convertido a: tac<TAB>marca<TAB>modelo",
];
const cuerpo = [...filas.keys()].sort().map((t) => filas.get(t));
writeFileSync(salida, [...cabecera, ...cuerpo].join("\n") + "\n", "utf8");
console.log(`${cuerpo.length} TAC escritos en ${salida}`);
