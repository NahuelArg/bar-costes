// Cliente HTTP mínimo sobre fetch().
//
// Centraliza dos cosas que, si no, se repetirían en cada llamada:
//  1. Cabeceras y serialización JSON.
//  2. Traducir las respuestas de error del backend (formato ProblemDetail, RFC 9457)
//     a una excepción tipada (ApiError) que los componentes saben mostrar.

import { ES_DEMO } from '../config'

/** Un error de un campo concreto, tal y como lo envía GlobalExceptionHandler. */
export interface ErrorCampo {
  campo: string
  mensaje: string
}

/** Forma del JSON de error del backend (ProblemDetail + nuestra propiedad "errores"). */
interface ProblemDetail {
  title?: string
  status?: number
  detail?: string
  errores?: ErrorCampo[]
}

/**
 * Excepción con la información útil del error HTTP.
 * Extiende Error para que funcione con try/catch y con TanStack Query.
 */
export class ApiError extends Error {
  readonly status: number
  readonly errores: ErrorCampo[]

  constructor(status: number, mensaje: string, errores: ErrorCampo[] = []) {
    super(mensaje)
    this.name = 'ApiError'
    this.status = status
    this.errores = errores
  }

  /** Mensaje del error de un campo, para pintarlo debajo de su input. */
  errorDe(campo: string): string | undefined {
    return this.errores.find((e) => e.campo === campo)?.mensaje
  }
}

/**
 * Token CSRF que el backend deja en la cookie XSRF-TOKEN (solo en producción).
 * Hay que devolverlo en la cabecera X-XSRF-TOKEN en cada POST/PUT/DELETE: otra web
 * no puede leer nuestras cookies, así que no puede falsificar esa cabecera.
 */
function tokenCsrf(): string | undefined {
  const cookie = document.cookie.split('; ').find((c) => c.startsWith('XSRF-TOKEN='))
  return cookie ? decodeURIComponent(cookie.substring('XSRF-TOKEN='.length)) : undefined
}

function cabeceras(init?: RequestInit): HeadersInit {
  const resultado = new Headers(init?.headers)
  // Con FormData (subida de archivos) NO se pone Content-Type: el navegador lo pone
  // solo con el "boundary" que separa las partes (multipart/form-data; boundary=...).
  if (!(init?.body instanceof FormData)) resultado.set('Content-Type', 'application/json')
  const metodo = init?.method ?? 'GET'
  const token = tokenCsrf()
  if (metodo !== 'GET' && token) resultado.set('X-XSRF-TOKEN', token)
  return resultado
}

async function peticion<T>(url: string, init?: RequestInit): Promise<T> {
  let respuesta: Response
  try {
    respuesta = await fetch(url, { ...init, headers: cabeceras(init) })
  } catch {
    // fetch solo lanza si no hubo respuesta: sin red o backend apagado.
    throw new ApiError(0, 'No se puede conectar con el servidor. ¿Está arrancado el backend?')
  }

  // 401 = la sesión ha caducado (solo pasa en producción): a la página de login.
  if (respuesta.status === 401) {
    window.location.assign(ES_DEMO ? '/demo' : '/login')
    throw new ApiError(401, 'Tienes que iniciar sesión de nuevo.')
  }

  // fetch NO lanza excepción con 400/404/500: hay que comprobar response.ok a mano.
  if (!respuesta.ok) {
    const problema: ProblemDetail = await respuesta.json().catch(() => ({}))
    throw new ApiError(
      respuesta.status,
      problema.detail ?? problema.title ?? `Error ${respuesta.status}`,
      problema.errores ?? [],
    )
  }
  // 204 No Content (p. ej. tras un DELETE) no trae cuerpo: respuesta.json() fallaría.
  if (respuesta.status === 204) return undefined as T
  return respuesta.json() as Promise<T>
}

export const api = {
  get: <T>(url: string) => peticion<T>(url),
  post: <T>(url: string, cuerpo: unknown) =>
    peticion<T>(url, { method: 'POST', body: JSON.stringify(cuerpo) }),
  put: <T>(url: string, cuerpo: unknown) =>
    peticion<T>(url, { method: 'PUT', body: JSON.stringify(cuerpo) }),
  delete: (url: string) => peticion<void>(url, { method: 'DELETE' }),
  /** Sube un archivo como multipart/form-data en el campo indicado. */
  subir: <T>(url: string, campo: string, archivo: Blob, nombre: string) => {
    const datos = new FormData()
    datos.append(campo, archivo, nombre)
    return peticion<T>(url, { method: 'POST', body: datos })
  },
}
