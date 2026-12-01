import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'

import { useCrearProducto, useProductos, useTiposIva } from '../api/hooks'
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
    <SeccionCatalogo textoNuevo="Nuevo producto" formulario={(cerrar) => <FormularioProducto onCreado={cerrar} />}>
      <input type="search" placeholder="🔍 Buscar producto…" aria-label="Buscar producto"
        value={busqueda} onChange={(e) => setBusqueda(e.target.value)} />
      {productos.isPending && <Cargando />}
      <MensajeError error={productos.error} />
      {productos.isSuccess && lista.length === 0 && <p className="vacio">No hay productos.</p>}
      <ul className="lista">
        {lista.map((p) => (
          <li key={p.id}>
            {/* Tocar un producto lleva a su comparador */}
            <Link className="fila-boton" to={`/comparar/${p.id}`}>
              <span className="principal">
                <strong>{p.nombre}</strong>
                <span className="secundario">IVA {p.ivaPorcentaje} %</span>
              </span>
              <span aria-hidden="true">⚖️</span>
            </Link>
          </li>
        ))}
      </ul>
    </SeccionCatalogo>
  )
}

function FormularioProducto({ onCreado }: { onCreado: () => void }) {
  const tiposIva = useTiposIva()
  const crear = useCrearProducto()
  const [nombre, setNombre] = useState('')
  const [idTipoIva, setIdTipoIva] = useState<number>()

  function enviar(e: FormEvent) {
    e.preventDefault()
    crear.mutate({ nombre, idTipoIva: idTipoIva as number }, { onSuccess: onCreado })
  }

  return (
    <form onSubmit={enviar} className="contenido" style={{ padding: 0 }} noValidate>
      <Campo etiqueta="Nombre" value={nombre} onChange={(e) => setNombre(e.target.value)}
        maxLength={100} autoFocus error={errorDe(crear.error, 'nombre')} />
      {tiposIva.data && (
        <Chips
          etiqueta="IVA"
          opciones={tiposIva.data.map((t) => ({ valor: t.id, texto: `${t.porcentaje} %` }))}
          valor={idTipoIva}
          onCambio={setIdTipoIva}
          error={errorDe(crear.error, 'idTipoIva')}
        />
      )}
      <MensajeError error={crear.error} />
      <button className="boton" type="submit" disabled={crear.isPending}>
        {crear.isPending ? 'Guardando…' : 'Crear producto'}
      </button>
    </form>
  )
}
