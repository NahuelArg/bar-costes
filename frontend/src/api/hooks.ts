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
  ProductoRequest, Proveedor, ProveedorRequest, TipoIva,
} from './types'

// Claves centralizadas: evita erratas como ['producto'] vs ['productos'].
export const claves = {
  productos: ['productos'] as const,
  proveedores: ['proveedores'] as const,
  articulos: ['articulos'] as const,
  tiposIva: ['tipos-iva'] as const,
  comparador: (idProducto: number) => ['comparador', idProducto] as const,
  comparadores: ['comparador'] as const, // prefijo: invalida TODOS los comparadores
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
    onSuccess: () => qc.invalidateQueries({ queryKey: claves.comparadores }),
  })
}
