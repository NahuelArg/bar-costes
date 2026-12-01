import { useState, type FormEvent } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'

import { useArticulos, useBorrarPrecio, useEditarPrecio, usePrecios } from '../api/hooks'
import type { Precio } from '../api/types'
import { BotonBorrar, FilaEditable } from '../components/Editable'
import { Cabecera, Campo, Cargando, MensajeError, errorDe } from '../components/ui'
import { describirFormato, formatearEuros, parsearImporte } from '../lib/formato'
import { formatearFecha } from '../lib/textos'

/**
 * Historial de precios de un artículo en un proveedor: /precios?articulo=17&proveedor=19
 * Lista (GET), corrige (PUT) y borra (DELETE) precios. Útil para arreglar una errata
 * o vaciar los precios de un proveedor duplicado antes de borrarlo.
 */
export function HistorialPreciosPage() {
  const [params] = useSearchParams()
  const navigate = useNavigate()
  const idArticulo = numero(params.get('articulo'))
  const idProveedor = numero(params.get('proveedor'))
  const precios = usePrecios({ idArticulo, idProveedor })
  const articulo = useArticulos().data?.find((a) => a.id === idArticulo)
  const lista = precios.data ?? []

  return (
    <>
      <Cabecera
        titulo="Historial de precios"
        // navigate(-1) = botón "atrás" del navegador: vuelve a donde estaba el usuario.
        accion={<button className="boton-cabecera" onClick={() => navigate(-1)}>Volver</button>}
      />
      <main className="contenido">
        {articulo && (
          <p style={{ margin: 0 }}>
            <strong>{articulo.nombreProducto}</strong> · {describirFormato(articulo)}
            {lista[0] && <> · {lista[0].nombreProveedor}</>}
          </p>
        )}
        {precios.isPending && <Cargando />}
        <MensajeError error={precios.error} />
        {precios.isSuccess && lista.length === 0 && <p className="vacio">No hay precios.</p>}

        <ul className="lista">
          {lista.map((p, i) => (
            <li key={p.id}>
              <FilaEditable etiqueta={`precio del ${formatearFecha(p.fecha)}`} editor={(cerrar) => <EditorPrecio precio={p} onHecho={cerrar} />}>
                <div className="tarjeta oferta">
                  <div className="principal">
                    <span className="proveedor">{formatearFecha(p.fecha)}</span>
                    <span className="secundario">{p.nombreProveedor}{i === 0 && ' · el más reciente'}</span>
                  </div>
                  <div className="coste"><strong>{formatearEuros(p.importe)}</strong></div>
                </div>
              </FilaEditable>
            </li>
          ))}
        </ul>

        {idArticulo !== undefined && (
          <Link className="boton" to={`/precio?articulo=${idArticulo}${idProveedor ? `&proveedor=${idProveedor}` : ''}`}>
            ＋ Nuevo precio
          </Link>
        )}
      </main>
    </>
  )
}

/** Corrige fecha e importe de un precio (PUT) o lo borra (DELETE). */
function EditorPrecio({ precio, onHecho }: { precio: Precio; onHecho: () => void }) {
  const editar = useEditarPrecio()
  const borrar = useBorrarPrecio()
  const [fecha, setFecha] = useState(precio.fecha)
  // String(18.5).replace('.', ',') -> "18,5". NO usamos formatearNumero (pondría "1.234,5"
  // con punto de miles) ni quitamos puntos al leer: "18.50" debe seguir siendo 18,50 y no 1850.
  const [importe, setImporte] = useState(String(precio.importe).replace('.', ','))
  const importeNum = parsearImporte(importe)

  function guardar(e: FormEvent) {
    e.preventDefault()
    if (importeNum === null) return
    editar.mutate(
      { id: precio.id, datos: { idArticulo: precio.idArticulo, idProveedor: precio.idProveedor, fecha, importe: importeNum } },
      { onSuccess: onHecho },
    )
  }

  return (
    <div className="contenido" style={{ padding: 0 }}>
      <form onSubmit={guardar} className="contenido" style={{ padding: 0 }} noValidate>
        <div style={{ display: 'grid', gridTemplateColumns: 'minmax(0,1fr) minmax(0,1fr)', gap: 12 }}>
          <Campo etiqueta="Pagado (€, con IVA)" inputMode="decimal" value={importe}
            onChange={(e) => setImporte(e.target.value)}
            error={importeNum === null ? 'No válido' : errorDe(editar.error, 'importe')} />
          <Campo etiqueta="Fecha" type="date" value={fecha}
            onChange={(e) => setFecha(e.target.value)} error={errorDe(editar.error, 'fecha')} />
        </div>
        {editar.error && !errorDe(editar.error, 'importe') && <MensajeError error={editar.error} />}
        <button className="boton" type="submit" disabled={importeNum === null || editar.isPending}>
          {editar.isPending ? 'Guardando…' : 'Guardar cambios'}
        </button>
      </form>
      <BotonBorrar id={precio.id} nombre={`precio del ${formatearFecha(precio.fecha)}`} mutacion={borrar} onBorrado={onHecho} />
    </div>
  )
}

function numero(texto: string | null): number | undefined {
  const n = Number(texto)
  return texto && Number.isInteger(n) ? n : undefined
}
