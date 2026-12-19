import { useState, type ReactNode } from 'react'
import type { UseMutationResult } from '@tanstack/react-query'

import { MensajeError } from './ui'

/**
 * Fila de listado con un botón ✎ que despliega su editor debajo.
 * Patrón "render prop": el editor es una función que recibe cómo cerrarse, así cada
 * listado decide QUÉ formulario mostrar y este componente solo gestiona abrir/cerrar.
 */
export function FilaEditable({
  etiqueta,
  children,
  editor,
}: {
  etiqueta: string // para el aria-label: "Editar Makro"
  children: ReactNode
  editor: (cerrar: () => void) => ReactNode
}) {
  const [abierto, setAbierto] = useState(false)
  return (
    <div className="fila-editable">
      <div className="fila-editable-cabecera">
        <div className="fila-editable-contenido">{children}</div>
        <button
          type="button"
          className="boton-icono editar"
          aria-label={abierto ? `Cerrar edición de ${etiqueta}` : `Editar ${etiqueta}`}
          aria-expanded={abierto} // informa al lector de pantalla de si el editor está abierto
          onClick={() => setAbierto(!abierto)}
        >
          {abierto ? '✕' : '✎'}
        </button>
      </div>
      {abierto && <div className="tarjeta">{editor(() => setAbierto(false))}</div>}
    </div>
  )
}

/**
 * Botón de borrar con confirmación. Si el backend responde 409 (p. ej. "tiene 3
 * precios, bórralos antes"), muestra ese mensaje: el usuario sabe qué hacer.
 *
 * Recibe la mutación entera (UseMutationResult) para leer su estado (isPending, error).
 */
export function BotonBorrar({
  id,
  nombre,
  mutacion,
  onBorrado,
  aviso,
}: {
  id: number
  nombre: string
  mutacion: UseMutationResult<void, Error, number>
  onBorrado?: () => void
  /** Qué más se borra con él, para que la confirmación no sorprenda. */
  aviso?: string
}) {
  return (
    <>
      <MensajeError error={mutacion.error} />
      <button
        type="button"
        className="boton peligro"
        disabled={mutacion.isPending}
        onClick={() => {
          if (window.confirm(`¿Borrar «${nombre}»?${aviso ? ` ${aviso}` : ''} No se puede deshacer.`)) {
            mutacion.mutate(id, { onSuccess: onBorrado })
          }
        }}
      >
        {mutacion.isPending ? 'Borrando…' : `🗑 Borrar «${nombre}»`}
      </button>
    </>
  )
}
