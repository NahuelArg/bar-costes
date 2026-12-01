import type { ReactNode } from 'react'

import type { CategoriaProducto } from '../api/types'
import { agruparPorCategoria } from '../lib/textos'

/**
 * Lista dividida en secciones plegables por categoría ("🥃 Licores y destilados (4)").
 *
 * - Pocas cosas (o se está buscando): todas las secciones abiertas, para no esconder nada.
 * - Muchas cosas: cerradas, y se ve el índice de categorías de un vistazo.
 *
 * Es un componente genérico <T>: renderItem dice cómo pintar cada elemento.
 */
export function GruposPlegables<T>({
  items,
  categoriaDe,
  claveDe,
  renderItem,
  abiertos,
}: {
  items: T[]
  categoriaDe: (item: T) => CategoriaProducto
  claveDe: (item: T) => string | number
  renderItem: (item: T) => ReactNode
  abiertos?: boolean // forzar abiertos (p. ej. mientras se busca)
}) {
  const grupos = agruparPorCategoria(items, categoriaDe)
  const abrir = abiertos ?? items.length <= 20
  return (
    <div className="grupos">
      {grupos.map((g) => (
        // key con "abrir": si cambia (empieza una búsqueda), la sección se vuelve a
        // montar con el nuevo estado inicial de abierta/cerrada.
        <details key={`${g.valor}-${abrir}`} className="grupo" open={abrir}>
          <summary>
            <span aria-hidden="true">{g.icono}</span> {g.texto}
            <span className="grupo-cuenta">{g.items.length}</span>
          </summary>
          <ul className="lista">
            {g.items.map((i) => <li key={claveDe(i)}>{renderItem(i)}</li>)}
          </ul>
        </details>
      ))}
    </div>
  )
}

/** Opciones de un <select> agrupadas con <optgroup> (el desplegable nativo las separa). */
export function OpcionesAgrupadas<T>({
  items,
  categoriaDe,
  valorDe,
  textoDe,
}: {
  items: T[]
  categoriaDe: (item: T) => CategoriaProducto
  valorDe: (item: T) => number
  textoDe: (item: T) => string
}) {
  return (
    <>
      {agruparPorCategoria(items, categoriaDe).map((g) => (
        <optgroup key={g.valor} label={`${g.icono} ${g.texto}`}>
          {g.items.map((i) => <option key={valorDe(i)} value={valorDe(i)}>{textoDe(i)}</option>)}
        </optgroup>
      ))}
    </>
  )
}

/**
 * Bloque de una pantalla con número y título: "① Ingredientes", "② Precio de venta".
 * Ordena la pantalla en pasos que se entienden de un vistazo.
 */
export function Bloque({
  numero,
  titulo,
  ayuda,
  children,
}: {
  numero?: number
  titulo: string
  ayuda?: string
  children: ReactNode
}) {
  return (
    <section className="bloque" aria-label={titulo}>
      <h2 className="bloque-titulo">
        {numero !== undefined && <span className="bloque-numero" aria-hidden="true">{numero}</span>}
        {titulo}
      </h2>
      {ayuda && <p className="bloque-ayuda">{ayuda}</p>}
      <div className="bloque-cuerpo">{children}</div>
    </section>
  )
}
