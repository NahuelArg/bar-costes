// Tipos TypeScript que reflejan los DTOs del backend (los records *Response y *Request).
// Mantenerlos alineados es responsabilidad nuestra: si cambia un record en Java,
// hay que cambiarlo aquí. (En proyectos grandes se generan con OpenAPI.)

export type UnidadMedida = 'KG' | 'G' | 'ML' | 'L' | 'UNID'
export type TipoProveedor = 'MAYORISTA' | 'SUPERMERCADO'

export interface TipoIva {
  id: number
  porcentaje: number
}

export interface Producto {
  id: number
  nombre: string
  ivaPorcentaje: number
}

export interface Proveedor {
  id: number
  nombre: string
  tipoProveedor: TipoProveedor
}

export interface Articulo {
  id: number
  idProducto: number
  nombreProducto: string
  formato: string
  unidadesPorFormato: number
  contenidoPorUnidad: number
  unidadMedida: UnidadMedida
}

export interface Precio {
  id: number
  idArticulo: number
  idProveedor: number
  nombreProveedor: string
  fecha: string // "AAAA-MM-DD": las fechas viajan como texto ISO-8601
  importe: number
}

export interface FilaComparador {
  idArticulo: number
  formato: string
  unidadesPorFormato: number
  contenidoPorUnidad: number
  unidadMedida: UnidadMedida
  idProveedor: number
  nombreProveedor: string
  fechaPrecio: string
  importe: number
  unidadBase: UnidadMedida
  costePorUnidadBase: number
  costePorUnidadBaseConIva: number
  masBarato: boolean
}

export interface Comparador {
  idProducto: number
  nombreProducto: string
  ivaPorcentaje: number
  fechaReferencia: string
  filas: FilaComparador[]
}

// ----- Cuerpos de las peticiones POST -----

export interface ProductoRequest {
  nombre: string
  idTipoIva: number
}

export interface ProveedorRequest {
  nombre: string
  tipo: TipoProveedor
}

export interface ArticuloRequest {
  idProducto: number
  formato: string
  unidadesPorFormato: number
  contenidoPorUnidad: number
  unidadMedida: UnidadMedida
}

export interface PrecioRequest {
  idArticulo: number
  idProveedor: number
  fecha: string
  importe: number
}
