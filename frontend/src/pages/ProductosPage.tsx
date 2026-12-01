import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'

import { useBorrarProducto, useCrearProducto, useEditarProducto, useProductos, useTiposIva } from '../api/hooks'
import type { Producto } from '../api/types'
import { BotonBorrar, FilaEditable } from '../components/Editable'
import { Campo, Cargando, Chips, MensajeError, errorDe } from '../components/ui'
import { coincide } from '../lib/formato'
import { SeccionCatalogo } from './SeccionCatalogo'

export function ProductosPage() {
  const productos = useProductos()
  const [busqueda, setBusqueda] = useState('')
  const lista = (productos.data ?? [])
    .filter((p) => coincide(p.nombre, busqueda))
    .sort((a, b) => a.nombre.localeCompare(b.nombre, 'es'))

  return (
    <SeccionCatalogo textoNuevo="Nuevo producto" formulario={(cerrar) => <FormularioProducto onHecho={cerrar} />}>
      <input type="search" placeholder="🔍 Buscar producto…" aria-label="Buscar producto"
        value={busqueda} onChange={(e) => setBusqueda(e.target.value)} />
      {productos.isPending && <Cargando />}
      <MensajeError error={productos.error} />
      {productos.isSuccess && lista.length === 0 && <p className="vacio">No hay productos.</p>}
      <ul className="lista">
        {lista.map((p) => (
          <li key={p.id}>
            <FilaEditable etiqueta={p.nombre} editor={(cerrar) => <FormularioProducto inicial={p} onHecho={cerrar} />}>
              {/* Tocar el producto lleva a su comparador; el ✎ de la derecha lo edita. */}
              <Link className="fila-boton" to={`/comparar/${p.id}`}>
                <span className="principal">
                  <strong>{p.nombre}</strong>
                  <span className="secundario">
                    IVA {p.ivaPorcentaje} %{p.mermaPorcentaje > 0 && ` · merma ${p.mermaPorcentaje} %`}
                  </span>
                </span>
                <span aria-hidden="true">⚖️</span>
              </Link>
            </FilaEditable>
          </li>
        ))}
      </ul>
    </SeccionCatalogo>
  )
}

/**
 * Un mismo formulario para CREAR (sin "inicial") y EDITAR (con "inicial").
 * Evita mantener dos formularios casi idénticos.
 */
function FormularioProducto({ inicial, onHecho }: { inicial?: Producto; onHecho: () => void }) {
  const tiposIva = useTiposIva()
  const crear = useCrearProducto()
  const editar = useEditarProducto()
  const borrar = useBorrarProducto()
  const mutacion = inicial ? editar : crear // la que está en uso, para leer su error/estado

  const [nombre, setNombre] = useState(inicial?.nombre ?? '')
  const [idTipoIva, setIdTipoIva] = useState<number>()
  // El producto trae el porcentaje, no el id del tipo de IVA: lo buscamos en la lista.
  const ivaElegido = idTipoIva ?? tiposIva.data?.find((t) => t.porcentaje === inicial?.ivaPorcentaje)?.id

  function enviar(e: FormEvent) {
    e.preventDefault()
    const datos = { nombre, idTipoIva: ivaElegido as number }
    if (inicial) editar.mutate({ id: inicial.id, datos }, { onSuccess: onHecho })
    else crear.mutate(datos, { onSuccess: onHecho })
  }

  return (
    <div className="contenido" style={{ padding: 0 }}>
      <form onSubmit={enviar} className="contenido" style={{ padding: 0 }} noValidate>
        <Campo etiqueta="Nombre" value={nombre} onChange={(e) => setNombre(e.target.value)}
          maxLength={100} autoFocus={!inicial} error={errorDe(mutacion.error, 'nombre')} />
        {tiposIva.data && (
          <Chips etiqueta="IVA de compra" valor={ivaElegido} onCambio={setIdTipoIva}
            opciones={tiposIva.data.map((t) => ({ valor: t.id, texto: `${t.porcentaje} %` }))}
            error={errorDe(mutacion.error, 'idTipoIva')} />
        )}
        {mutacion.error && !errorDe(mutacion.error, 'nombre') && <MensajeError error={mutacion.error} />}
        <button className="boton" type="submit" disabled={mutacion.isPending}>
          {mutacion.isPending ? 'Guardando…' : inicial ? 'Guardar cambios' : 'Crear producto'}
        </button>
      </form>
      {/* El borrado va FUERA del <form>: es otra acción, no un envío del formulario. */}
      {inicial && <BotonBorrar id={inicial.id} nombre={inicial.nombre} mutacion={borrar} onBorrado={onHecho} />}
    </div>
  )
}
