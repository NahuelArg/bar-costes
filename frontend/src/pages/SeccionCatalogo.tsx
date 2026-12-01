import { useState, type ReactNode } from 'react'

/**
 * Esqueleto común de cada pestaña del catálogo: botón "Nuevo", formulario
 * desplegable y listado. Patrón de composición (composition): el padre pasa
 * el formulario y la lista como contenido (props tipo ReactNode / función).
 */
export function SeccionCatalogo({
  textoNuevo,
  formulario,
  children,
}: {
  textoNuevo: string
  // "render prop": una función que recibe cómo cerrar el formulario tras crear.
  formulario: (cerrar: () => void) => ReactNode
  children: ReactNode
}) {
  const [abierto, setAbierto] = useState(false)
  return (
    <>
      {abierto ? (
        <div className="tarjeta">
          {formulario(() => setAbierto(false))}
          <button type="button" className="boton secundario-btn" style={{ marginTop: 8 }}
            onClick={() => setAbierto(false)}>
            Cancelar
          </button>
        </div>
      ) : (
        <button type="button" className="boton" onClick={() => setAbierto(true)}>
          ＋ {textoNuevo}
        </button>
      )}
      {children}
    </>
  )
}
