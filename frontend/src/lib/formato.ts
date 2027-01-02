// Funciones puras de formato y conversión. Sin React: se prueban con tests unitarios
// (ver formato.test.ts), igual que CalculadoraCostes en el backend.

import type { UnidadMedida } from '../api/types'
import { cantidadConUnidad } from './textos'

// Intl.NumberFormat formatea según el idioma/país (internationalization, i18n):
// en es-ES -> "2,34 €" (coma decimal y símbolo detrás).
const euros = new Intl.NumberFormat('es-ES', { style: 'currency', currency: 'EUR' })

export function formatearEuros(valor: number): string {
  return euros.format(valor)
}

const numero = new Intl.NumberFormat('es-ES', { maximumFractionDigits: 3 })

/** 330 -> "330"; 0.5 -> "0,5" */
export function formatearNumero(valor: number): string {
  return numero.format(valor)
}

/**
 * La cuenta a la vista, en una sola línea: "8,00 € ÷ 25 = 0,32 € cada una".
 * Solo es una vista previa mientras se escribe: el coste que vale lo calcula el backend.
 */
export function cuentaPorUnidad(precioKilo: number, unidades: number): string | null {
  if (unidades <= 0) return null
  return `${formatearEuros(precioKilo)} ÷ ${formatearNumero(unidades)} = ${formatearEuros(precioKilo / unidades)} cada una`
}

/** Texto del formato: "Caja 24 × 330 ml" (o "Bolsa 1 kg" si es una sola unidad). */
export function describirFormato(a: {
  formato: string
  unidadesPorFormato: number
  contenidoPorUnidad: number
  unidadMedida: UnidadMedida
}): string {
  // Casos que se leen mejor con palabras:
  // "Kilo 1 kg" (producto al peso) -> "Al peso (por kilo)"
  if (a.formato.trim().toLowerCase() === 'kilo' && a.unidadesPorFormato === 1
      && a.contenidoPorUnidad === 1 && a.unidadMedida === 'KG') {
    return 'Al peso (por kilo)'
  }
  // "Retráctil 25 × 1 unidad" -> "Retráctil 25 unidades"
  if (a.unidadMedida === 'UNID' && a.contenidoPorUnidad === 1) {
    return `${a.formato} ${cantidadConUnidad(a.unidadesPorFormato, 'UNID')}`
  }
  const contenido = cantidadConUnidad(a.contenidoPorUnidad, a.unidadMedida)
  return a.unidadesPorFormato === 1
    ? `${a.formato} ${contenido}`
    : `${a.formato} ${a.unidadesPorFormato} × ${contenido}`
}

/**
 * Convierte lo que escribe el usuario en un número decimal, aceptando coma
 * (en España se escribe "18,50"). Devuelve null si no es válido: negativo,
 * texto, o más decimales de los permitidos.
 *
 * Ojo: Number("18,50") es NaN en JavaScript; por eso cambiamos la coma por punto.
 * Y no usamos parseFloat: parseFloat("18abc") devuelve 18 sin quejarse.
 */
export function parsearDecimal(texto: string, maxDecimales: number): number | null {
  const limpio = texto.trim().replace(',', '.')
  // Con 0 decimales solo se admiten enteros. (Ojo: \d{1,0} sería una regex inválida.)
  const patron =
    maxDecimales === 0 ? /^\d+$/ : new RegExp(`^\\d+(\\.\\d{1,${maxDecimales}})?$`)
  if (!patron.test(limpio)) return null
  return Number(limpio)
}

/** Importe en euros: hasta 2 decimales (como NUMERIC(10,2) en la base de datos). */
export function parsearImporte(texto: string): number | null {
  return parsearDecimal(texto, 2)
}

/**
 * Fecha de hoy en formato "AAAA-MM-DD" según el reloj LOCAL del dispositivo.
 *
 * Trampa clásica: new Date().toISOString().slice(0, 10) devuelve la fecha en UTC.
 * En Madrid, entre las 00:00 y las 01:00 (02:00 en verano) daría el día anterior.
 * Por eso montamos la fecha con getFullYear/getMonth/getDate, que son locales.
 */
export function hoyISO(ahora: Date = new Date()): string {
  const a = ahora.getFullYear()
  const m = String(ahora.getMonth() + 1).padStart(2, '0') // getMonth() va de 0 a 11
  const d = String(ahora.getDate()).padStart(2, '0')
  return `${a}-${m}-${d}`
}

/**
 * Días completos entre dos fechas "AAAA-MM-DD" (hasta - desde).
 * Se interpretan ambas en UTC (Date.UTC) para que el cambio de hora de verano
 * no produzca días de 23 o 25 horas y descuadre la cuenta.
 */
export function diasEntre(desde: string, hasta: string): number {
  const utc = (iso: string) => {
    const [a, m, d] = iso.split('-').map(Number)
    return Date.UTC(a, m - 1, d)
  }
  return Math.round((utc(hasta) - utc(desde)) / 86_400_000) // ms en un día
}

/** "hoy", "ayer", "hace 12 días" */
export function textoAntiguedad(dias: number): string {
  if (dias <= 0) return 'hoy'
  if (dias === 1) return 'ayer'
  return `hace ${dias} días`
}

/**
 * Normaliza texto para buscar sin importar mayúsculas ni tildes:
 * "Azúcar" y "azucar" coinciden. NFD separa la letra de su tilde (á -> a + ´)
 * y la expresión regular elimina las marcas diacríticas.
 */
export function normalizar(texto: string): string {
  return texto.normalize('NFD').replace(/\p{Diacritic}/gu, '').toLowerCase().trim()
}

export function coincide(texto: string, busqueda: string): boolean {
  return normalizar(texto).includes(normalizar(busqueda))
}
