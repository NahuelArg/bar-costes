import { useState, type FormEvent } from 'react'

import { useCrearProveedor, useProveedores } from '../api/hooks'
import type { TipoProveedor } from '../api/types'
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
    <SeccionCatalogo textoNuevo="Nuevo proveedor" formulario={(cerrar) => <FormularioProveedor onCreado={cerrar} />}>
      {proveedores.isPending && <Cargando />}
      <MensajeError error={proveedores.error} />
      {proveedores.isSuccess && lista.length === 0 && <p className="vacio">No hay proveedores.</p>}
      <ul className="lista">
        {lista.map((p) => (
          <li key={p.id} className="tarjeta">
            <strong>{p.nombre}</strong>{' '}
            <span className="secundario">· {TIPOS.find((t) => t.valor === p.tipoProveedor)?.texto}</span>
          </li>
        ))}
      </ul>
    </SeccionCatalogo>
  )
}

function FormularioProveedor({ onCreado }: { onCreado: () => void }) {
  const crear = useCrearProveedor()
  const [nombre, setNombre] = useState('')
  const [tipo, setTipo] = useState<TipoProveedor>()

  function enviar(e: FormEvent) {
    e.preventDefault()
    crear.mutate({ nombre, tipo: tipo as TipoProveedor }, { onSuccess: onCreado })
  }

  return (
    <form onSubmit={enviar} className="contenido" style={{ padding: 0 }} noValidate>
      <Campo etiqueta="Nombre" value={nombre} onChange={(e) => setNombre(e.target.value)}
        maxLength={100} autoFocus error={errorDe(crear.error, 'nombre')} />
      <Chips etiqueta="Tipo" opciones={TIPOS} valor={tipo} onCambio={setTipo} error={errorDe(crear.error, 'tipo')} />
      <MensajeError error={crear.error} />
      <button className="boton" type="submit" disabled={crear.isPending}>
        {crear.isPending ? 'Guardando…' : 'Crear proveedor'}
      </button>
    </form>
  )
}
