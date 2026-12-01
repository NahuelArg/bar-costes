// Vocabulario de la interfaz en español "de calle", en UN solo sitio.
//
// La API y la base de datos siguen usando los códigos técnicos (KG, UNID...): son el
// contrato entre backend y frontend y no deben cambiar. Aquí solo se decide cómo se
// MUESTRAN a las personas. Separar "dato" de "presentación" es lo que permite cambiar
// textos sin tocar la lógica (y, en el futuro, traducir la app a otro idioma: i18n).

import type { UnidadMedida } from '../api/types'

/** Opciones para los botones de elegir unidad: palabras completas, sin siglas. */
export const OPCIONES_UNIDAD: { valor: UnidadMedida; texto: string }[] = [
  { valor: 'KG', texto: 'Kilos' },
  { valor: 'G', texto: 'Gramos' },
  { valor: 'L', texto: 'Litros' },
  { valor: 'ML', texto: 'Mililitros' },
  { valor: 'UNID', texto: 'Unidades' },
]

/** Abreviatura como en las etiquetas del súper: kg, g, L, ml. */
const ABREVIATURA: Record<UnidadMedida, string> = {
  KG: 'kg',
  G: 'g',
  L: 'L', // mayúscula para no confundir la "l" con un "1"
  ML: 'ml',
  UNID: 'ud.',
}

/** "330 ml", "7 kg", "1 unidad", "24 unidades". */
export function cantidadConUnidad(cantidad: number, unidad: UnidadMedida): string {
  const n = new Intl.NumberFormat('es-ES', { maximumFractionDigits: 3 }).format(cantidad)
  if (unidad === 'UNID') return `${n} ${cantidad === 1 ? 'unidad' : 'unidades'}`
  return `${n} ${ABREVIATURA[unidad]}`
}

/** Para precios por unidad base: "2,34 € el litro", "12,00 € el kilo". */
export function porUnidad(unidadBase: UnidadMedida): string {
  switch (unidadBase) {
    case 'KG':
    case 'G':
      return 'el kilo'
    case 'L':
    case 'ML':
      return 'el litro'
    case 'UNID':
      return 'la unidad'
  }
}

/** "Por kilo", "Por litro", "Por unidad" (títulos de grupo). */
export function tituloPorUnidad(unidadBase: UnidadMedida): string {
  const t = porUnidad(unidadBase).replace(/^(el|la) /, '')
  return `Por ${t}`
}

/**
 * "2026-11-25" -> "25 nov 2026". Se construye la fecha con Date.UTC y se formatea
 * en UTC para que la zona horaria del dispositivo no la mueva al día anterior.
 */
export function formatearFecha(iso: string): string {
  const [a, m, d] = iso.split('-').map(Number)
  return new Intl.DateTimeFormat('es-ES', { day: 'numeric', month: 'short', year: 'numeric', timeZone: 'UTC' })
    .format(new Date(Date.UTC(a, m - 1, d)))
    .replace('.', '') // algunos navegadores ponen "nov." con punto
}
