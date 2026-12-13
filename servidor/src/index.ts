import { crearServidor } from "./app.ts";
import { crearProveedorDesdeEntorno } from "./proveedor.ts";

const puerto = Number(process.env.PUERTO ?? 3000);
const proveedor = crearProveedorDesdeEntorno(process.env);
crearServidor(proveedor).listen(puerto, () => {
  console.log(`Servidor de consultas IMEI en el puerto ${puerto}`);
});
