import { useState, type FormEvent } from 'react'

import { useBorrarRacion, useCambiarMerma, useCrearRacion, useEditarRacion, useRaciones, useUnidadesPorKilo } from '../api/hooks'
import type { Racion, UnidadMedida } from '../api/types'
import { cuentaPorUnidad, formatearNumero, parsearDecimal } from '../lib/formato'
import { BotonBorrar, FilaEditable } from './Editable'
import { Campo, Chips, MensajeError, errorDe } from './ui'
import { cantidadConUnidad, OPCIONES_UNIDAD } from '../lib/textos'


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
      <summary className="resumen-desplegable">⚙️ Raciones y merma (cañas, copas, lonchas…)</summary>
      <div className="contenido" style={{ padding: '16px 0 0' }}>
        <FormularioMerma idProducto={idProducto} merma={merma} />
        <ListaRaciones idProducto={idProducto} />
        <h3 className="titulo-grupo" style={{ margin: 0 }}>Nueva ración</h3>
        <FormularioRacion idProducto={idProducto} />
      </div>
    </details>
  )
}

/**
 * "De 1 kg salen 25": para lo que se compra al peso y se gasta contando (tiras de pollo,
 * croquetas). Es una media, así que no hay que pesar nada: se cuenta una bolsa.
 */
export function FormularioUnidadesPorKilo({ idProducto, unidades, precioKilo }: {
  idProducto: number
  unidades: number | null
  /** Precio del kilo más barato, para enseñar la cuenta mientras se escribe. null = sin precio. */
  precioKilo: number | null
}) {
  const guardarUnidades = useUnidadesPorKilo()
  const [texto, setTexto] = useState(unidades === null ? '' : formatearNumeroEditable(unidades))
  const leido = parsearDecimal(texto, 2)
  const valor = leido !== null && leido > 0 ? leido : null
  const cuenta = valor !== null && precioKilo !== null ? cuentaPorUnidad(precioKilo, valor) : null

  function guardar(e: FormEvent) {
    e.preventDefault()
    if (valor !== null) guardarUnidades.mutate({ idProducto, unidades: valor })
  }

  return (
    <form onSubmit={guardar} className="tarjeta contenido" style={{ padding: 16 }} noValidate>
      <Campo
        etiqueta="De 1 kg, ¿cuántas unidades salen?"
        inputMode="decimal"
        placeholder="25"
        value={texto}
        onChange={(e) => { setTexto(e.target.value); guardarUnidades.reset() }}
        error={texto && valor === null ? 'Número no válido' : errorDe(guardarUnidades.error, 'unidadesPorKilo')}
      />
      {cuenta && <strong>{cuenta}</strong>}
      <span className="secundario">
        Solo si lo compras por kilo y lo gastas por unidades (tiras de pollo, croquetas…). Cuenta una bolsa: no
        importa que unas sean más grandes que otras.
      </span>
      {guardarUnidades.error && !errorDe(guardarUnidades.error, 'unidadesPorKilo') && (
        <MensajeError error={guardarUnidades.error} />
      )}
      <button className="boton secundario-btn" type="submit" disabled={valor === null || guardarUnidades.isPending}>
        {guardarUnidades.isPending ? 'Guardando…' : guardarUnidades.isSuccess && valor === unidades ? '✓ Guardado' : 'Guardar'}
      </button>
      {unidades !== null && (
        <button className="boton secundario-btn" type="button" disabled={guardarUnidades.isPending}
          onClick={() => guardarUnidades.mutate({ idProducto, unidades: null }, { onSuccess: () => setTexto('') })}>
          Quitar: no lo gasto por unidades
        </button>
      )}
    </form>
  )
}

/** 1250.5 -> "1250,5": sin punto de miles, que al volver a leerlo se tomaría por decimal. */
function formatearNumeroEditable(n: number): string {
  return String(n).replace('.', ',')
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
    return <p className="secundario">Aún no hay raciones. Añade cómo lo sirves, p. ej. «Caña» de 500 mililitros.</p>
  }
  return (
    <>
      <ul className="lista" aria-label="Raciones del producto">
        {raciones.data?.map((r) => (
          <li key={r.id}>
            {/* ✎ abre el editor con la ración rellena: corregir o borrar */}
            <FilaEditable etiqueta={`ración ${r.nombre}`} editor={(cerrar) => (
              <div className="contenido" style={{ padding: 0 }}>
                <FormularioRacion idProducto={idProducto} inicial={r} onHecho={cerrar} />
                <BotonBorrar id={r.id} nombre={r.nombre} mutacion={borrar} onBorrado={cerrar} />
              </div>
            )}>
              <div className="fila-racion">
                <span>
                  <strong>{r.nombre}</strong> · {cantidadConUnidad(r.cantidad, r.unidadMedida)}
                </span>
              </div>
            </FilaEditable>
          </li>
        ))}
      </ul>
      <MensajeError error={raciones.error} />
    </>
  )
}

/** Crea una ración (sin "inicial") o edita una existente (con "inicial"). */
function FormularioRacion({ idProducto, inicial, onHecho }: { idProducto: number; inicial?: Racion; onHecho?: () => void }) {
  const crear = useCrearRacion(idProducto)
  const editar = useEditarRacion(idProducto)
  const mutacion = inicial ? editar : crear
  const [nombre, setNombre] = useState(inicial?.nombre ?? '')
  // String(0.5).replace('.', ',') -> "0,5": se edita con coma decimal, como se escribe en España.
  const [cantidad, setCantidad] = useState(inicial ? String(inicial.cantidad).replace('.', ',') : '')
  const [unidad, setUnidad] = useState<UnidadMedida>(inicial?.unidadMedida ?? 'ML')
  const cantidadNum = parsearDecimal(cantidad, 3)

  function anadir(e: FormEvent) {
    e.preventDefault()
    const datos = { nombre, cantidad: cantidadNum as number, unidadMedida: unidad }
    if (inicial) {
      editar.mutate({ id: inicial.id, datos }, { onSuccess: onHecho })
    } else {
      crear.mutate(datos, {
        onSuccess: () => {
          // Formulario limpio para añadir la siguiente (p. ej. caña y luego zurito).
          setNombre('')
          setCantidad('')
        },
      })
    }
  }

  return (
    <form onSubmit={anadir} className="contenido" style={{ padding: 0 }} noValidate>
      <div style={{ display: 'grid', gridTemplateColumns: 'minmax(0,3fr) minmax(0,2fr)', gap: 12 }}>
        <Campo etiqueta="Ración" placeholder="Caña" value={nombre} maxLength={30}
          onChange={(e) => setNombre(e.target.value)} error={errorDe(mutacion.error, 'nombre')} />
        <Campo etiqueta="Cantidad" placeholder="500" inputMode="decimal" value={cantidad}
          onChange={(e) => setCantidad(e.target.value)}
          error={cantidad && cantidadNum === null ? 'No válida' : errorDe(mutacion.error, 'cantidad')} />
      </div>
      <Chips etiqueta="Unidad" opciones={OPCIONES_UNIDAD} valor={unidad} onCambio={setUnidad} />
      {/* El 409 (nombre repetido) no es de un campo: se muestra como mensaje general. */}
      {mutacion.error && !errorDe(mutacion.error, 'nombre') && !errorDe(mutacion.error, 'cantidad') && (
        <MensajeError error={mutacion.error} />
      )}
      <button className="boton" type="submit" disabled={mutacion.isPending}>
        {inicial ? 'Guardar cambios' : '＋ Añadir ración'}
      </button>
    </form>
  )
}
