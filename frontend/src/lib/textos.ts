// Vocabulario de la interfaz en español "de calle", en UN solo sitio.
//
// La API y la base de datos siguen usando los códigos técnicos (KG, UNID...): son el
// contrato entre backend y frontend y no deben cambiar. Aquí solo se decide cómo se
// MUESTRAN a las personas. Separar "dato" de "presentación" es lo que permite cambiar
// textos sin tocar la lógica (y, en el futuro, traducir la app a otro idioma: i18n).

import type { CategoriaProducto, UnidadMedida } from '../api/types'

/** Opciones para los botones de elegir unidad: palabras completas, sin siglas. */
export const OPCIONES_UNIDAD: { valor: UnidadMedida; texto: string }[] = [
  { valor: 'KG', texto: 'Kilos' },
  { valor: 'G', texto: 'Gramos' },
  { valor: 'L', texto: 'Litros' },
  { valor: 'ML', texto: 'Mililitros' },
  { valor: 'UNID', texto: 'Unidades' },
  { valor: 'M', texto: 'Metros' },
]

/** Abreviatura como en las etiquetas del súper: kg, g, L, ml. */
const ABREVIATURA: Record<UnidadMedida, string> = {
  KG: 'kg',
  G: 'g',
  L: 'L', // mayúscula para no confundir la "l" con un "1"
  ML: 'ml',
  UNID: 'ud.',
  M: 'm',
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
    case 'M':
      return 'el metro'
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

// ---------------------------------------------------------------------------
// Categorías de producto
// ---------------------------------------------------------------------------

/**
 * Categorías en el ORDEN en que se muestran (de lo más usado en un bar a lo menos).
 * El icono ayuda a encontrar la sección de un vistazo, sin leer.
 */
export const CATEGORIAS: { valor: CategoriaProducto; texto: string; icono: string }[] = [
  { valor: 'CERVEZAS', texto: 'Cervezas', icono: '🍺' },
  { valor: 'VINOS', texto: 'Vinos', icono: '🍷' },
  { valor: 'LICORES', texto: 'Licores y destilados', icono: '🥃' },
  { valor: 'REFRESCOS', texto: 'Refrescos y aguas', icono: '🥤' },
  { valor: 'CAFES', texto: 'Café e infusiones', icono: '☕' },
  { valor: 'LACTEOS', texto: 'Lácteos y quesos', icono: '🧀' },
  { valor: 'CARNES', texto: 'Carnes y embutidos', icono: '🥩' },
  { valor: 'PESCADOS', texto: 'Pescados y mariscos', icono: '🐟' },
  { valor: 'FRUTAS_VERDURAS', texto: 'Frutas y verduras', icono: '🥬' },
  { valor: 'PANADERIA', texto: 'Pan y bollería', icono: '🥖' },
  { valor: 'DESPENSA', texto: 'Despensa (conservas, salsas, aceites)', icono: '🥫' },
  { valor: 'PREPARADOS', texto: 'Pintxos y preparados', icono: '🍢' },
  { valor: 'DESECHABLES', texto: 'Desechables y limpieza', icono: '🧻' },
  { valor: 'OTROS', texto: 'Sin categoría', icono: '📦' },
]

export function categoria(valor: CategoriaProducto) {
  return CATEGORIAS.find((c) => c.valor === valor) ?? CATEGORIAS[CATEGORIAS.length - 1]
}

/**
 * Agrupa una lista por categoría, en el orden de CATEGORIAS, sin grupos vacíos.
 * Función genérica: sirve para productos, formatos o lo que tenga categoría.
 */
export function agruparPorCategoria<T>(items: T[], categoriaDe: (item: T) => CategoriaProducto) {
  return CATEGORIAS
    .map((c) => ({ ...c, items: items.filter((i) => categoriaDe(i) === c.valor) }))
    .filter((g) => g.items.length > 0)
}
