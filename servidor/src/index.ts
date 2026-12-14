import { crearServidor } from "./app.ts";
import { crearIdentificadorDesdeEntorno } from "./identificador.ts";
import { crearProveedorDesdeEntorno } from "./proveedor.ts";

const puerto = Number(process.env.PUERTO ?? 3000);
const proveedor = crearProveedorDesdeEntorno(process.env);
const identificador = crearIdentificadorDesdeEntorno(process.env);
crearServidor(proveedor, identificador).listen(puerto, () => {
  console.log(`Servidor de consultas IMEI en el puerto ${puerto}`);
  console.log(identificador ? "Lectura de fotos activada" : "Lectura de fotos apagada (falta NVIDIA_CLAVE)");
});