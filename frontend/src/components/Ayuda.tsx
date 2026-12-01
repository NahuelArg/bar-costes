import type { ReactNode } from 'react'

/**
 * Ayuda desplegable "¿Cómo funciona?" para cada pantalla. Cerrada por defecto para
 * no estorbar a quien ya sabe usarla; a un toque para quien no.
 * <details> es nativo de HTML: accesible y sin JavaScript.
 */
export function Ayuda({ children }: { children: ReactNode }) {
  return (
    <details className="ayuda">
      <summary>❓ ¿Cómo funciona esta pantalla?</summary>
      <div className="ayuda-texto">{children}</div>
    </details>
  )
}
