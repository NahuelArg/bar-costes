import { useState, type FormEvent } from 'react'

import { useBorrarProveedor, useCrearProveedor, useEditarProveedor, useProveedores } from '../api/hooks'
import type { Proveedor, TipoProveedor } from '../api/types'
import { BotonBorrar, FilaEditable } from '../components/Editable'
import { Campo, Cargando, Chips, MensajeError, errorDe } from '../components/ui'
import { SeccionCatalogo } from './SeccionCatalogo'

// Texto legible de cada valor del enum del backend.
const TIPOS: { valor: TipoProveedor; texto: string }[] = [
  { valor: 'MAYORISTA', texto: 'Mayorista' },
  { valor: 'SUPERMERCADO', texto: 'Supermercado' },
]

export function ProveedoresPage() {
  const proveedores = useProveedores()
  const lista = (proveedores.data ?? []).slice().sort((a, b) => a.nombre.localeCompare(b.nombre, 'es'))

  return (
    <SeccionCatalogo textoNuevo="Nuevo proveedor" formulario={(cerrar) => <FormularioProveedor onHecho={cerrar} />}>
      {proveedores.isPending && <Cargando />}
      <MensajeError error={proveedores.error} />
      {proveedores.isSuccess && lista.length === 0 && <p className="vacio">No hay proveedores.</p>}
      <ul className="lista">
        {lista.map((p) => (
          <li key={p.id}>
            <FilaEditable etiqueta={p.nombre} editor={(cerrar) => <FormularioProveedor inicial={p} onHecho={cerrar} />}>
              <div className="tarjeta">
                <strong>{p.nombre}</strong>{' '}
                <span className="secundario">· {TIPOS.find((t) => t.valor === p.tipoProveedor)?.texto}</span>
              </div>
            </FilaEditable>
          </li>
        ))}
      </ul>
    </SeccionCatalogo>
  )
}

function FormularioProveedor({ inicial, onHecho }: { inicial?: Proveedor; onHecho: () => void }) {
  const crear = useCrearProveedor()
  const editar = useEditarProveedor()
  const borrar = useBorrarProveedor()
  const mutacion = inicial ? editar : crear
  const [nombre, setNombre] = useState(inicial?.nombre ?? '')
  const [tipo, setTipo] = useState<TipoProveedor | undefined>(inicial?.tipoProveedor)

  function enviar(e: FormEvent) {
    e.preventDefault()
    const datos = { nombre, tipo: tipo as TipoProveedor }
    if (inicial) editar.mutate({ id: inicial.id, datos }, { onSuccess: onHecho })
    else crear.mutate(datos, { onSuccess: onHecho })
  }

  return (
    <div className="contenido" style={{ padding: 0 }}>
      <form onSubmit={enviar} className="contenido" style={{ padding: 0 }} noValidate>
        <Campo etiqueta="Nombre" value={nombre} onChange={(e) => setNombre(e.target.value)}
          maxLength={100} autoFocus={!inicial} error={errorDe(mutacion.error, 'nombre')} />
        <Chips etiqueta="Tipo" opciones={TIPOS} valor={tipo} onCambio={setTipo} error={errorDe(mutacion.error, 'tipo')} />
        {mutacion.error && !errorDe(mutacion.error, 'nombre') && <MensajeError error={mutacion.error} />}
        <button className="boton" type="submit" disabled={mutacion.isPending}>
          {mutacion.isPending ? 'Guardando…' : inicial ? 'Guardar cambios' : 'Crear proveedor'}
        </button>
      </form>
      {inicial && <BotonBorrar id={inicial.id} nombre={inicial.nombre} mutacion={borrar} onBorrado={onHecho} />}
    </div>
  )
}
