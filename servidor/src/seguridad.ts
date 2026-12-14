import { timingSafeEqual } from "node:crypto";

/**
 * Candado del servidor cuando vive en internet:
 * - claveApp: la app la manda en el encabezado X-Clave-App; sin ella no se atiende nada.
 *   Si es null (servidor en el computador, por el cable) no se pide.
 * - limiteDia: cuántas consultas pagadas (fotos y preguntas) se atienden por día,
 *   para que nadie gaste todo el saldo de TollBit o NVIDIA si la clave se filtra.
 */
export interface Seguridad {
  claveApp: string | null;
  limiteDia: number;
}

export const SIN_CANDADO: Seguridad = { claveApp: null, limiteDia: 60 };

export function leerSeguridad(entorno: Record<string, string | undefined>): Seguridad {
  const clave = entorno.APP_CLAVE?.trim() || null;
  if (clave !== null && clave.length < 20) throw new Error("APP_CLAVE debe tener al menos 20 caracteres");
  const limite = Number(entorno.LIMITE_DIA ?? 60);
  return { claveApp: clave, limiteDia: Number.isFinite(limite) && limite > 0 ? Math.floor(limite) : 60 };
}

export function claveCorrecta(esperada: string | null, recibida: string | string[] | undefined): boolean {
  if (esperada === null) return true;
  if (typeof recibida !== "string") return false;
  const a = Buffer.from(esperada);
  const b = Buffer.from(recibida);
  return a.length === b.length && timingSafeEqual(a, b);
}

/** Cuenta las consultas pagadas del día (hora de Colombia) y dice si todavía se puede. */
export class ContadorDiario {
  private dia = "";
  private usadas = 0;
  private readonly limite: number;
  private readonly ahora: () => Date;
  constructor(limite: number, ahora: () => Date = () => new Date()) {
    this.limite = limite;
    this.ahora = ahora;
  }

  tomar(): boolean {
    const hoy = new Date(this.ahora().getTime() - 5 * 3_600_000).toISOString().slice(0, 10);
    if (hoy !== this.dia) {
      this.dia = hoy;
      this.usadas = 0;
    }
    if (this.usadas >= this.limite) return false;
    this.usadas++;
    return true;
  }
}
