import { useState } from 'react'

import { useArticulos } from '../api/hooks'
import { FormularioArticulo } from '../components/FormularioArticulo'
import { Cargando, MensajeError } from '../components/ui'
import { coincide, describirFormato } from '../lib/formato'
import { SeccionCatalogo } from './SeccionCatalogo'

export function ArticulosPage() {
  const articulos = useArticulos()
  const [busqueda, setBusqueda] = useState('')
  const lista = (articulos.data ?? [])
    .filter((a) => coincide(`${a.nombreProducto} ${a.formato}`, busqueda))
    .sort((a, b) => a.nombreProducto.localeCompare(b.nombreProducto, 'es'))

  return (
    <SeccionCatalogo textoNuevo="Nuevo artículo" formulario={(cerrar) => <FormularioArticulo onCreado={cerrar} />}>
      <input type="search" placeholder="🔍 Buscar artículo…" aria-label="Buscar artículo"
        value={busqueda} onChange={(e) => setBusqueda(e.target.value)} />
      {articulos.isPending && <Cargando />}
      <MensajeError error={articulos.error} />
      {articulos.isSuccess && lista.length === 0 && <p className="vacio">No hay artículos.</p>}
      <ul className="lista">
        {lista.map((a) => (
          <li key={a.id} className="tarjeta">
            <strong>{a.nombreProducto}</strong>
            <div className="secundario">{describirFormato(a)}</div>
          </li>
        ))}
      </ul>
    </SeccionCatalogo>
  )
}
