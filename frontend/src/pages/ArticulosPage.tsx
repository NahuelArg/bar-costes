import { useState } from 'react'

import { useArticulos } from '../api/hooks'
import { FilaEditable } from '../components/Editable'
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
    <SeccionCatalogo textoNuevo="Nuevo formato de compra" formulario={(cerrar) => <FormularioArticulo onCreado={cerrar} />}>
      <input type="search" placeholder="🔍 Buscar formato…" aria-label="Buscar formato"
        value={busqueda} onChange={(e) => setBusqueda(e.target.value)} />
      {articulos.isPending && <Cargando />}
      <MensajeError error={articulos.error} />
      {articulos.isSuccess && lista.length === 0 && <p className="vacio">Aún no hay formatos de compra.</p>}
      <ul className="lista">
        {lista.map((a) => (
          <li key={a.id}>
            <FilaEditable etiqueta={`${a.nombreProducto} ${a.formato}`}
              editor={(cerrar) => <FormularioArticulo inicial={a} onCreado={cerrar} />}>
              <div className="tarjeta">
                <strong>{a.nombreProducto}</strong>
                <div className="secundario">{describirFormato(a)}</div>
              </div>
            </FilaEditable>
          </li>
        ))}
      </ul>
    </SeccionCatalogo>
  )
}
