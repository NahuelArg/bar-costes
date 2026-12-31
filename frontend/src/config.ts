// Configuración de la interfaz en un único sitio.

/** Si el precio vigente tiene más de estos días, el comparador muestra un aviso. */
export const DIAS_AVISO_PRECIO = 30

/**
 * true solo en la copia pública de demostración: demo/Dockerfile compila con VITE_DEMO=true.
 * En la app del bar es false y Vite quita este código del resultado.
 */
export const ES_DEMO = import.meta.env.VITE_DEMO === 'true'
