// Componentes pequeños y reutilizables (building blocks) de la interfaz.
// Cada uno resuelve un detalle de accesibilidad o de móvil una sola vez.

import { useId, type InputHTMLAttributes, type ReactNode } from 'react'
import { ApiError } from '../api/client'

/**
 * Input con etiqueta y mensaje de error.
 *
 * <label> envolviendo el input: tocar el texto de la etiqueta también enfoca el
 * campo (zona táctil más grande) y los lectores de pantalla leen la etiqueta.
 * useId() genera un id único para enlazar el error con aria-describedby.
 */
export function Campo({
  etiqueta,
  error,
  ...props
}: { etiqueta: string; error?: string } & InputHTMLAttributes<HTMLInputElement>) {
  const idError = useId()
  return (
    <label className="campo">
      <span>{etiqueta}</span>
      <input
        aria-invalid={error ? true : undefined}
        aria-describedby={error ? idError : undefined}
        {...props}
      />
      {error && (
        <span id={idError} className="error-campo">
          {error}
        </span>
      )}
    </label>
  )
}

/**
 * Grupo de opciones como botones grandes ("chips"). Para pocas opciones es más
 * rápido que un <select>: todas visibles y se elige con un toque.
 *
 * Es un componente genérico (generic component): <T extends string | number>
 * permite usarlo con ids numéricos o con valores de un enum ('KG', 'L'...).
 * aria-pressed indica al lector de pantalla cuál está seleccionado.
 */
export function Chips<T extends string | number>({
  etiqueta,
  opciones,
  valor,
  onCambio,
  error,
}: {
  etiqueta: string
  opciones: { valor: T; texto: string }[]
  valor: T | undefined
  onCambio: (valor: T) => void
  error?: string
}) {
  return (
    <fieldset className="campo">
      <legend>{etiqueta}</legend>
      <div className="chips">
        {opciones.map((o) => (
          <button
            key={o.valor}
            type="button" // dentro de un <form>, sin type="button" enviaría el formulario
            className="chip"
            aria-pressed={o.valor === valor}
            onClick={() => onCambio(o.valor)}
          >
            {o.texto}
          </button>
        ))}
      </div>
      {error && <span className="error-campo">{error}</span>}
    </fieldset>
  )
}

/** Muestra el mensaje general de un error de la API (o de red). */
export function MensajeError({ error }: { error: unknown }) {
  if (!error) return null
  const texto = error instanceof Error ? error.message : 'Ha ocurrido un error inesperado'
  // role="alert": el lector de pantalla lo anuncia en cuanto aparece.
  return (
    <div className="mensaje error" role="alert">
      {texto}
    </div>
  )
}

/** Devuelve el error de un campo si el error es un ApiError con errores por campo. */
export function errorDe(error: unknown, campo: string): string | undefined {
  return error instanceof ApiError ? error.errorDe(campo) : undefined
}

export function Cargando() {
  return <p className="vacio" aria-live="polite">Cargando…</p>
}

export function Cabecera({ titulo, accion }: { titulo: string; accion?: ReactNode }) {
  return (
    <header className="cabecera">
      <h1>{titulo}</h1>
      {accion}
    </header>
  )
}
