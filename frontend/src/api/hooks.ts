// Hooks de datos con TanStack Query (antes "React Query").
//
// TanStack Query gestiona el "estado del servidor" (server state): descarga,
// caché, estados de carga/error y reintentos. Sin él, cada pantalla repetiría
// useState + useEffect + fetch + manejo de errores.
//
// Conceptos:
//  - queryKey: identifica los datos en la caché (como la clave de un Map).
//  - useQuery: LEER datos.  useMutation: ESCRIBIR (POST).
//  - invalidateQueries: tras un alta, marca como obsoletas las listas afectadas
//    para que se vuelvan a pedir y la pantalla se actualice sola.

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api } from './client'
import type {
  Articulo, ArticuloRequest, Comparador, Precio, PrecioRequest, Producto,
  ProductoRequest, Proveedor, ProveedorRequest, Racion, RacionRequest, TipoIva,
  Elaboracion, ElaboracionRequest, Escandallo, IngredienteRequest,
  ConfirmarLecturaRequest, ConfirmarLecturaResponse, Lectura,
} from './types'

// Claves centralizadas: evita erratas como ['producto'] vs ['productos'].
export const claves = {
  productos: ['productos'] as const,
  proveedores: ['proveedores'] as const,
  articulos: ['articulos'] as const,
  tiposIva: ['tipos-iva'] as const,
  comparador: (idProducto: number) => ['comparador', idProducto] as const,
  comparadores: ['comparador'] as const, // prefijo: invalida TODOS los comparadores
  raciones: (idProducto: number) => ['raciones', idProducto] as const,
  elaboraciones: ['elaboraciones'] as const,
  escandallo: (id: number) => ['escandallo', id] as const,
  escandallos: ['escandallo'] as const,
}

// ---------- Lecturas ----------

export const useProductos = () =>
  useQuery({ queryKey: claves.productos, queryFn: () => api.get<Producto[]>('/api/productos') })

export const useProveedores = () =>
  useQuery({ queryKey: claves.proveedores, queryFn: () => api.get<Proveedor[]>('/api/proveedores') })

export const useArticulos = () =>
  useQuery({ queryKey: claves.articulos, queryFn: () => api.get<Articulo[]>('/api/articulos') })

export const useTiposIva = () =>
  useQuery({
    queryKey: claves.tiposIva,
    queryFn: () => api.get<TipoIva[]>('/api/tipos-iva'),
    staleTime: Infinity, // los tipos de IVA casi nunca cambian: no se vuelven a pedir
  })

export const useComparador = (idProducto: number | undefined) =>
  useQuery({
    queryKey: claves.comparador(idProducto ?? 0),
    queryFn: () => api.get<Comparador>(`/api/productos/${idProducto}/comparador`),
    enabled: idProducto !== undefined, // no pedir nada hasta que haya producto elegido
  })

// ---------- Altas ----------

export function useCrearProducto() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: (datos: ProductoRequest) => api.post<Producto>('/api/productos', datos),
    onSuccess: () => qc.invalidateQueries({ queryKey: claves.productos }),
  })
}

export function useCrearProveedor() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: (datos: ProveedorRequest) => api.post<Proveedor>('/api/proveedores', datos),
    onSuccess: () => qc.invalidateQueries({ queryKey: claves.proveedores }),
  })
}

export function useCrearArticulo() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: (datos: ArticuloRequest) => api.post<Articulo>('/api/articulos', datos),
    onSuccess: () => qc.invalidateQueries({ queryKey: claves.articulos }),
  })
}

export function useCrearPrecio() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: (datos: PrecioRequest) => api.post<Precio>('/api/precios', datos),
    // Un precio nuevo cambia los comparadores: los invalidamos todos.
    onSuccess: () =>
      Promise.all([
        qc.invalidateQueries({ queryKey: claves.comparadores }),
        qc.invalidateQueries({ queryKey: claves.escandallos }), // los costes de las recetas también cambian
      ]),
  })
}

// ---------- Raciones y merma ----------

export const useRaciones = (idProducto: number) =>
  useQuery({
    queryKey: claves.raciones(idProducto),
    queryFn: () => api.get<Racion[]>(`/api/productos/${idProducto}/raciones`),
  })

/**
 * Raciones y merma cambian el cálculo del comparador de ESE producto, así que tras
 * cada cambio invalidamos sus raciones y su comparador para que se recalculen.
 */
function useInvalidarProducto(idProducto: number) {
  const qc = useQueryClient()
  return () =>
    Promise.all([
      qc.invalidateQueries({ queryKey: claves.raciones(idProducto) }),
      qc.invalidateQueries({ queryKey: claves.comparador(idProducto) }),
      qc.invalidateQueries({ queryKey: claves.productos }),
      qc.invalidateQueries({ queryKey: claves.escandallos }), // la merma cambia el coste de las recetas
    ])
}

export function useCrearRacion(idProducto: number) {
  const invalidar = useInvalidarProducto(idProducto)
  return useMutation({
    mutationFn: (datos: RacionRequest) => api.post<Racion>(`/api/productos/${idProducto}/raciones`, datos),
    onSuccess: invalidar,
  })
}

export function useBorrarRacion(idProducto: number) {
  const invalidar = useInvalidarProducto(idProducto)
  return useMutation({
    mutationFn: (idRacion: number) => api.delete(`/api/productos/${idProducto}/raciones/${idRacion}`),
    onSuccess: invalidar,
  })
}

export function useEditarRacion(idProducto: number) {
  const invalidar = useInvalidarProducto(idProducto)
  return useMutation({
    mutationFn: ({ id, datos }: { id: number; datos: RacionRequest }) =>
      api.put<Racion>(`/api/productos/${idProducto}/raciones/${id}`, datos),
    onSuccess: invalidar,
  })
}

export function useCambiarMerma(idProducto: number) {
  const invalidar = useInvalidarProducto(idProducto)
  return useMutation({
    mutationFn: (mermaPorcentaje: number) =>
      api.put<Producto>(`/api/productos/${idProducto}/merma`, { mermaPorcentaje }),
    onSuccess: invalidar,
  })
}

/**
 * "De 1 kg salen N unidades" (null lo quita). El producto va en los datos y no en el hook
 * porque en la receta se elige en un desplegable. Cambia el comparador y las recetas.
 */
export function useUnidadesPorKilo() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: async ({ idProducto, unidades }: { idProducto: number; unidades: number | null }): Promise<void> => {
      const url = `/api/productos/${idProducto}/unidades-por-kilo`
      if (unidades === null) await api.delete(url)
      else await api.put<Producto>(url, { unidadesPorKilo: unidades })
    },
    onSuccess: () =>
      Promise.all([
        qc.invalidateQueries({ queryKey: claves.productos }),
        qc.invalidateQueries({ queryKey: claves.comparadores }),
        qc.invalidateQueries({ queryKey: claves.escandallos }),
      ]),
  })
}

// ---------- Elaboraciones y escandallo ----------

export const useElaboraciones = () =>
  useQuery({ queryKey: claves.elaboraciones, queryFn: () => api.get<Elaboracion[]>('/api/elaboraciones') })

export const useEscandallo = (id: number) =>
  useQuery({
    queryKey: claves.escandallo(id),
    queryFn: () => api.get<Escandallo>(`/api/elaboraciones/${id}/escandallo`),
  })

export function useCrearElaboracion() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: (datos: ElaboracionRequest) => api.post<Elaboracion>('/api/elaboraciones', datos),
    onSuccess: () => qc.invalidateQueries({ queryKey: claves.elaboraciones }),
  })
}

/** Tras cualquier cambio en una receta: se recalcula su escandallo y el listado. */
function useInvalidarElaboracion(id: number) {
  const qc = useQueryClient()
  return () =>
    Promise.all([
      qc.invalidateQueries({ queryKey: claves.escandallo(id) }),
      qc.invalidateQueries({ queryKey: claves.elaboraciones }),
    ])
}

export function useActualizarElaboracion(id: number) {
  const invalidar = useInvalidarElaboracion(id)
  return useMutation({
    mutationFn: (datos: ElaboracionRequest) => api.put<Elaboracion>(`/api/elaboraciones/${id}`, datos),
    onSuccess: invalidar,
  })
}

export function useAnadirIngrediente(id: number) {
  const invalidar = useInvalidarElaboracion(id)
  return useMutation({
    mutationFn: (datos: IngredienteRequest) => api.post(`/api/elaboraciones/${id}/ingredientes`, datos),
    onSuccess: invalidar,
  })
}

export function useBorrarIngrediente(id: number) {
  const invalidar = useInvalidarElaboracion(id)
  return useMutation({
    mutationFn: (idIngrediente: number) => api.delete(`/api/elaboraciones/${id}/ingredientes/${idIngrediente}`),
    onSuccess: invalidar,
  })
}

// ---------- Editar (PUT) y borrar (DELETE) ----------
//
// Editar o borrar algo del catálogo puede cambiar MUCHAS vistas a la vez (un precio
// afecta al comparador, a las raciones y a los escandallos que usan ese producto).
// En vez de calcular qué claves invalidar en cada caso, invalidamos TODA la caché:
// invalidateQueries() sin queryKey. Con el volumen de datos de un bar es instantáneo,
// y elimina una fuente clásica de errores (pantallas con datos viejos).

function useInvalidarTodo() {
  const qc = useQueryClient()
  return () => qc.invalidateQueries()
}

/** Fábrica de mutaciones PUT: evita repetir el mismo código para cada recurso. */
function useEditar<T, B>(ruta: string) {
  const invalidar = useInvalidarTodo()
  return useMutation({
    mutationFn: ({ id, datos }: { id: number; datos: B }) => api.put<T>(`${ruta}/${id}`, datos),
    onSuccess: invalidar,
  })
}

function useBorrar(ruta: string) {
  const invalidar = useInvalidarTodo()
  return useMutation({
    mutationFn: (id: number) => api.delete(`${ruta}/${id}`),
    onSuccess: invalidar,
  })
}

export const useEditarProducto = () => useEditar<Producto, ProductoRequest>('/api/productos')
export const useBorrarProducto = () => useBorrar('/api/productos')
export const useEditarProveedor = () => useEditar<Proveedor, ProveedorRequest>('/api/proveedores')
export const useBorrarProveedor = () => useBorrar('/api/proveedores')
export const useEditarArticulo = () => useEditar<Articulo, ArticuloRequest>('/api/articulos')
export const useBorrarArticulo = () => useBorrar('/api/articulos')
export const useEditarPrecio = () => useEditar<Precio, PrecioRequest>('/api/precios')
export const useBorrarPrecio = () => useBorrar('/api/precios')
export const useBorrarElaboracion = () => useBorrar('/api/elaboraciones')

/** Historial de precios con filtros opcionales: GET /api/precios?idArticulo=&idProveedor= */
export function usePrecios(filtros: { idArticulo?: number; idProveedor?: number }) {
  const params = new URLSearchParams()
  if (filtros.idArticulo !== undefined) params.set('idArticulo', String(filtros.idArticulo))
  if (filtros.idProveedor !== undefined) params.set('idProveedor', String(filtros.idProveedor))
  return useQuery({
    queryKey: ['precios', filtros.idArticulo ?? null, filtros.idProveedor ?? null],
    queryFn: () => api.get<Precio[]>(`/api/precios?${params}`),
  })
}

// ---------- Lectura de tickets con IA ----------

/** Sube la foto o PDF y devuelve lo leído (no guarda nada todavía). */
export function useLeerDocumento() {
  return useMutation({
    mutationFn: ({ archivo, nombre }: { archivo: Blob; nombre: string }) =>
      api.subir<Lectura>('/api/lecturas', 'archivo', archivo, nombre),
  })
}

/** Guarda lo revisado: puede crear proveedor, productos, formatos y precios a la vez. */
export function useConfirmarLectura() {
  const invalidar = useInvalidarTodo()
  return useMutation({
    mutationFn: (datos: ConfirmarLecturaRequest) =>
      api.post<ConfirmarLecturaResponse>('/api/lecturas/confirmar', datos),
    onSuccess: invalidar,
  })
}
