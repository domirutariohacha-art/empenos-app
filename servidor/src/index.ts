import { crearServidor } from "./app.ts";
import { crearIdentificadorDesdeEntorno } from "./identificador.ts";
import { crearFuenteDesdeEntorno } from "./gsmarena.ts";
import { crearRespondedorDesdeEntorno } from "./preguntas.ts";
import { crearProveedorDesdeEntorno } from "./proveedor.ts";

const puerto = Number(process.env.PUERTO ?? 3000);
const proveedor = crearProveedorDesdeEntorno(process.env);
const identificador = crearIdentificadorDesdeEntorno(process.env);
const preguntas = { fuente: crearFuenteDesdeEntorno(process.env), respondedor: crearRespondedorDesdeEntorno(process.env) };
crearServidor(proveedor, identificador, preguntas).listen(puerto, () => {
  console.log(`Servidor de consultas IMEI en el puerto ${puerto}`);
  console.log(identificador ? "Lectura de fotos activada" : "Lectura de fotos apagada (falta NVIDIA_CLAVE)");
  console.log(
    preguntas.fuente && preguntas.respondedor
      ? "Preguntas sobre teléfonos activadas (GSMArena por TollBit)"
      : "Preguntas sobre teléfonos apagadas (faltan TOLLBIT_CLAVE o NVIDIA_CLAVE)",
  );
});
