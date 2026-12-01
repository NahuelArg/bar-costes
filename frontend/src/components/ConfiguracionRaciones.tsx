import { useState, type FormEvent } from 'react'

import { useBorrarRacion, useCambiarMerma, useCrearRacion, useRaciones } from '../api/hooks'
import type { UnidadMedida } from '../api/types'
import { formatearNumero, parsearDecimal } from '../lib/formato'
import { Campo, Chips, MensajeError, errorDe } from './ui'

const UNIDADES: { valor: UnidadMedida; texto: string }[] = [
  { valor: 'ML', texto: 'ML' },
  { valor: 'L', texto: 'L' },
  { valor: 'G', texto: 'G' },
  { valor: 'KG', texto: 'KG' },
  { valor: 'UNID', texto: 'UNID' },
]

/**
 * Panel para configurar cómo se sirve un producto (raciones) y cuánto se pierde
 * (merma estimada). Con eso el comparador calcula cañas por barril y coste por caña.
 *
 * <details>/<summary> es un desplegable NATIVO de HTML: accesible con teclado y lector
 * de pantalla sin escribir JavaScript. Va cerrado por defecto para no estorbar.
 */
export function ConfiguracionRaciones({ idProducto, merma }: { idProducto: number; merma: number }) {
  return (
    <details className="tarjeta">
      <summary className="resumen-desplegable">⚙️ Raciones y merma</summary>
      <div className="contenido" style={{ padding: '16px 0 0' }}>
        <FormularioMerma idProducto={idProducto} merma={merma} />
        <ListaRaciones idProducto={idProducto} />
        <FormularioRacion idProducto={idProducto} />
      </div>
    </details>
  )
}

function FormularioMerma({ idProducto, merma }: { idProducto: number; merma: number }) {
  const cambiar = useCambiarMerma(idProducto)
  // El estado inicial sale de la prop; después el input es controlado por el usuario.
  const [texto, setTexto] = useState(formatearNumero(merma))
  const valor = parsearDecimal(texto, 2)

  function guardar(e: FormEvent) {
    e.preventDefault()
    if (valor !== null) cambiar.mutate(valor)
  }

  return (
    <form onSubmit={guardar} className="campo" noValidate>
      <Campo
        etiqueta="Merma estimada (%)"
        inputMode="decimal"
        value={texto}
        onChange={(e) => setTexto(e.target.value)}
        error={texto && valor === null ? 'Número no válido' : errorDe(cambiar.error, 'mermaPorcentaje')}
      />
      <span className="secundario">
        Lo que se pierde sin venderse: espuma, derrames, vasos que rebosan, limpieza de línea, resto del barril.
        En cerveza de barril suele estar entre 5 y 10 %.
      </span>
      <button className="boton secundario-btn" type="submit" disabled={valor === null || cambiar.isPending}>
        {cambiar.isPending ? 'Guardando…' : cambiar.isSuccess ? '✓ Merma guardada' : 'Guardar merma'}
      </button>
    </form>
  )
}

function ListaRaciones({ idProducto }: { idProducto: number }) {
  const raciones = useRaciones(idProducto)
  const borrar = useBorrarRacion(idProducto)

  if (raciones.isPending) return null
  if (raciones.data?.length === 0) {
    return <p className="secundario">Aún no hay raciones. Añade p. ej. «Caña» 500 ML.</p>
  }
  return (
    <>
      <ul className="lista" aria-label="Raciones del producto">
        {raciones.data?.map((r) => (
          <li key={r.id} className="fila-racion">
            <span>
              <strong>{r.nombre}</strong> · {formatearNumero(r.cantidad)} {r.unidadMedida}
            </span>
            <button
              type="button"
              className="boton-icono"
              aria-label={`Borrar ración ${r.nombre}`}
              // confirm() nativo: sencillo y suficiente para evitar borrados por un toque accidental.
              onClick={() => window.confirm(`¿Borrar la ración «${r.nombre}»?`) && borrar.mutate(r.id)}
            >
              ✕
            </button>
          </li>
        ))}
      </ul>
      <MensajeError error={raciones.error ?? borrar.error} />
    </>
  )
}

function FormularioRacion({ idProducto }: { idProducto: number }) {
  const crear = useCrearRacion(idProducto)
  const [nombre, setNombre] = useState('')
  const [cantidad, setCantidad] = useState('')
  const [unidad, setUnidad] = useState<UnidadMedida>('ML')
  const cantidadNum = parsearDecimal(cantidad, 3)

  function anadir(e: FormEvent) {
    e.preventDefault()
    crear.mutate(
      { nombre, cantidad: cantidadNum as number, unidadMedida: unidad },
      {
        onSuccess: () => {
          // Formulario limpio para añadir la siguiente (p. ej. caña y luego zurito).
          setNombre('')
          setCantidad('')
        },
      },
    )
  }

  return (
    <form onSubmit={anadir} className="contenido" style={{ padding: 0 }} noValidate>
      <div style={{ display: 'grid', gridTemplateColumns: 'minmax(0,3fr) minmax(0,2fr)', gap: 12 }}>
        <Campo etiqueta="Ración" placeholder="Caña" value={nombre} maxLength={30}
          onChange={(e) => setNombre(e.target.value)} error={errorDe(crear.error, 'nombre')} />
        <Campo etiqueta="Cantidad" placeholder="500" inputMode="decimal" value={cantidad}
          onChange={(e) => setCantidad(e.target.value)}
          error={cantidad && cantidadNum === null ? 'No válida' : errorDe(crear.error, 'cantidad')} />
      </div>
      <Chips etiqueta="Unidad" opciones={UNIDADES} valor={unidad} onCambio={setUnidad} />
      {/* El 409 (nombre repetido) no es de un campo: se muestra como mensaje general. */}
      {crear.error && !errorDe(crear.error, 'nombre') && !errorDe(crear.error, 'cantidad') && (
        <MensajeError error={crear.error} />
      )}
      <button className="boton" type="submit" disabled={crear.isPending}>
        ＋ Añadir ración
      </button>
    </form>
  )
}
