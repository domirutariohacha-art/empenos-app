import { crearServidor } from "./app.ts";
import { crearIdentificadorDesdeEntorno } from "./identificador.ts";
import { crearFuenteDesdeEntorno } from "./gsmarena.ts";
import { crearRespondedorDesdeEntorno } from "./preguntas.ts";
import { crearProveedorDesdeEntorno } from "./proveedor.ts";
import { leerSeguridad } from "./seguridad.ts";
import { crearVersionesDesdeEntorno } from "./versiones.ts";
import { crearLogosDesdeEntorno } from "./logos.ts";
import { crearCopiasDesdeEntorno } from "./copias.ts";

// El hospedaje en internet da el puerto en PORT; en el computador se usa PUERTO o el 3000.
const puerto = Number(process.env.PORT ?? process.env.PUERTO ?? 3000);
const seguridad = leerSeguridad(process.env);
const proveedor = crearProveedorDesdeEntorno(process.env);
const identificador = crearIdentificadorDesdeEntorno(process.env);
const preguntas = { fuente: crearFuenteDesdeEntorno(process.env), respondedor: crearRespondedorDesdeEntorno(process.env) };
const versiones = crearVersionesDesdeEntorno(process.env);
const logos = crearLogosDesdeEntorno(process.env);
const copias = crearCopiasDesdeEntorno(process.env);
crearServidor(proveedor, identificador, preguntas, seguridad, versiones, logos, copias).listen(puerto, () => {
  console.log(`Servidor de consultas IMEI en el puerto ${puerto}`);
  console.log(
    seguridad.claveApp
      ? `Solo atiende a la app con su clave · máximo ${seguridad.limiteDia} consultas pagadas al día`
      : "Sin APP_CLAVE: atiende a cualquiera (solo para usarlo en el computador)",
  );
  console.log(identificador ? "Lectura de fotos activada" : "Lectura de fotos apagada (falta NVIDIA_CLAVE)");
  console.log(
    preguntas.fuente && preguntas.respondedor
      ? "Preguntas sobre teléfonos activadas (GSMArena por TollBit)"
      : "Preguntas sobre teléfonos apagadas (faltan TOLLBIT_CLAVE o NVIDIA_CLAVE)",
  );
  console.log(versiones ? "Actualizaciones de la app activadas" : "Actualizaciones apagadas (faltan SUPABASE_URL o SUPABASE_CLAVE_SECRETA)");
  console.log(copias ? "Copias de seguridad activadas" : "Copias de seguridad apagadas (faltan SUPABASE_URL o SUPABASE_CLAVE_SECRETA)");
  console.log(logos ? "Logos compartidos activados" : "Logos compartidos apagados (faltan SUPABASE_URL o SUPABASE_CLAVE_SECRETA)");
});
