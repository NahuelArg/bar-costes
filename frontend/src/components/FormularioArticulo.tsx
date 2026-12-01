import { useState, type FormEvent } from 'react'

import { useCrearArticulo, useProductos } from '../api/hooks'
import type { Articulo, UnidadMedida } from '../api/types'
import { parsearDecimal } from '../lib/formato'
import { Campo, Chips, MensajeError, errorDe } from './ui'

const UNIDADES: { valor: UnidadMedida; texto: string }[] = [
  { valor: 'KG', texto: 'KG' },
  { valor: 'G', texto: 'G' },
  { valor: 'L', texto: 'L' },
  { valor: 'ML', texto: 'ML' },
  { valor: 'UNID', texto: 'UNID' },
]

/**
 * Formulario de alta de artículo. Se usa en dos sitios (catálogo y alta rápida
 * de precio), por eso es un componente aparte: escribir una vez, reutilizar (DRY).
 *
 * onCreado es una "prop de callback": el componente padre decide qué hacer con
 * el artículo creado (en el alta de precio, seleccionarlo automáticamente).
 *
 * Inputs "controlados" (controlled inputs): el valor de cada campo vive en el
 * estado de React (useState) y el input solo lo muestra.
 */
export function FormularioArticulo({
  onCreado,
  idProductoInicial,
}: {
  onCreado: (a: Articulo) => void
  idProductoInicial?: number // si se llega desde un producto concreto, viene ya elegido
}) {
  const productos = useProductos()
  const crear = useCrearArticulo()

  const [idProducto, setIdProducto] = useState(idProductoInicial ? String(idProductoInicial) : '')
  const [formato, setFormato] = useState('')
  const [unidades, setUnidades] = useState('1')
  const [contenido, setContenido] = useState('')
  const [unidad, setUnidad] = useState<UnidadMedida>()
  const [erroresLocales, setErroresLocales] = useState<Record<string, string>>({})

  function enviar(e: FormEvent) {
    e.preventDefault() // evita que el navegador recargue la página al enviar el form

    // Validación local SOLO de lo que el backend no puede entender (texto que no es
    // un número). El resto de reglas las valida el backend: una sola fuente de verdad.
    const contenidoNum = parsearDecimal(contenido, 3)
    const unidadesNum = parsearDecimal(unidades, 0)
    const errores: Record<string, string> = {}
    if (contenido && contenidoNum === null) errores.contenidoPorUnidad = 'número no válido (máx. 3 decimales)'
    if (unidades && unidadesNum === null) errores.unidadesPorFormato = 'número entero no válido'
    setErroresLocales(errores)
    if (Object.keys(errores).length > 0) return

    crear.mutate(
      {
        // Los campos vacíos se envían como null: el backend responde "es obligatorio".
        idProducto: idProducto ? Number(idProducto) : (null as unknown as number),
        formato,
        unidadesPorFormato: unidadesNum as number,
        contenidoPorUnidad: contenidoNum as number,
        unidadMedida: unidad as UnidadMedida,
      },
      { onSuccess: onCreado },
    )
  }

  // Error de un campo: primero el local, si no, el que devolvió el backend.
  const err = (campo: string) => erroresLocales[campo] ?? errorDe(crear.error, campo)

  return (
    <form onSubmit={enviar} className="contenido" style={{ padding: 0 }} noValidate>
      <label className="campo">
        <span>Producto</span>
        {/* <select> nativo: en el móvil abre el selector del sistema, cómodo con muchas opciones. */}
        <select
          value={idProducto}
          onChange={(e) => setIdProducto(e.target.value)}
          aria-invalid={err('idProducto') ? true : undefined}
        >
          <option value="">Elige un producto…</option>
          {productos.data
            ?.slice()
            .sort((a, b) => a.nombre.localeCompare(b.nombre, 'es'))
            .map((p) => (
              <option key={p.id} value={p.id}>
                {p.nombre}
              </option>
            ))}
        </select>
        {err('idProducto') && <span className="error-campo">{err('idProducto')}</span>}
      </label>

      <Campo
        etiqueta="Formato"
        placeholder="Pieza, Caja, Sobre, Barril…"
        value={formato}
        onChange={(e) => setFormato(e.target.value)}
        maxLength={30}
        error={err('formato')}
      />

      {/* Dos campos en la misma fila: grid con minmax(0, 1fr) para que se encojan
          en 360 px en lugar de desbordar. */}
      <div style={{ display: 'grid', gridTemplateColumns: 'minmax(0,1fr) minmax(0,1fr)', gap: 12 }}>
        <Campo
          etiqueta="Unidades"
          inputMode="numeric" // teclado numérico en el móvil
          value={unidades}
          onChange={(e) => setUnidades(e.target.value)}
          error={err('unidadesPorFormato')}
        />
        <Campo
          etiqueta="Contenido c/u"
          inputMode="decimal" // teclado numérico con coma decimal
          placeholder="330"
          value={contenido}
          onChange={(e) => setContenido(e.target.value)}
          error={err('contenidoPorUnidad')}
        />
      </div>

      <Chips etiqueta="Unidad" opciones={UNIDADES} valor={unidad} onCambio={setUnidad} error={err('unidadMedida')} />

      <MensajeError error={crear.error} />
      <button className="boton" type="submit" disabled={crear.isPending}>
        {crear.isPending ? 'Guardando…' : 'Crear artículo'}
      </button>
    </form>
  )
}
