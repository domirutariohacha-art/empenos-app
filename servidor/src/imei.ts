export type ResultadoImei =
  | { valido: true; imei: string }
  | { valido: false; motivo: string };

/** Acepta espacios y guiones, pero solo 15 dígitos con dígito de control Luhn válido. */
export function validarImei(texto: string): ResultadoImei {
  const limpio = texto.replace(/[\s-]/g, "");
  if (!/^\d+$/.test(limpio)) return { valido: false, motivo: "El IMEI solo puede tener dígitos" };
  if (limpio.length !== 15) return { valido: false, motivo: "El IMEI debe tener 15 dígitos" };
  if (!luhnValido(limpio)) return { valido: false, motivo: "El IMEI no es válido (dígito de control)" };
  return { valido: true, imei: limpio };
}

export function luhnValido(numero: string): boolean {
  let suma = 0;
  for (let i = 0; i < numero.length; i++) {
    let digito = numero.charCodeAt(numero.length - 1 - i) - 48;
    if (i % 2 === 1) {
      digito *= 2;
      if (digito > 9) digito -= 9;
    }
    suma += digito;
  }
  return suma % 10 === 0;
}
